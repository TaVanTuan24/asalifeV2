package io.github.tavantuan24.asalife.data.repository

import io.github.tavantuan24.asalife.data.local.AsaLifeDatabase
import io.github.tavantuan24.asalife.data.local.dao.ShopSnapshotRow
import io.github.tavantuan24.asalife.data.local.entity.InventoryEntryEntity
import io.github.tavantuan24.asalife.data.local.entity.WalletTransactionEntity
import io.github.tavantuan24.asalife.data.local.inImmediate
import io.github.tavantuan24.asalife.data.local.isCanonicalUuid
import io.github.tavantuan24.asalife.data.local.isUniqueConstraint
import io.github.tavantuan24.asalife.domain.model.CompanionEquipment
import io.github.tavantuan24.asalife.domain.model.InventoryItem
import io.github.tavantuan24.asalife.domain.model.ItemType
import io.github.tavantuan24.asalife.domain.model.PurchaseResult
import io.github.tavantuan24.asalife.domain.model.ShopItem
import io.github.tavantuan24.asalife.domain.model.ShopSnapshot
import io.github.tavantuan24.asalife.domain.repository.ShopRepository
import io.github.tavantuan24.asalife.domain.time.TimeEnvironment
import io.github.tavantuan24.asalife.domain.usecase.DailyQuestPolicy
import kotlin.coroutines.cancellation.CancellationException
import kotlin.uuid.ExperimentalUuidApi
import kotlin.uuid.Uuid
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class RoomShopRepository(
    private val database: AsaLifeDatabase,
    private val time: TimeEnvironment,
) : ShopRepository {
    /**
     * Runs inside the open writer transaction, after the debit statement and before inventory
     * changes. Production leaves this empty. Cancelling here must roll the debit back.
     */
    internal var afterDebit: (suspend () -> Unit)? = null

    override fun observeShop(userId: String): Flow<ShopSnapshot> =
        database.shopDao().observeShopRows(userId).map { rows -> rows.toSnapshot() }

    override suspend fun purchase(userId: String, itemId: String, operationId: String): PurchaseResult {
        if (operationId.isBlank() || !operationId.isCanonicalUuid()) {
            return PurchaseResult.InvalidOperation
        }
        val key = DailyQuestPolicy.purchaseKey(userId, operationId)
        return try {
            database.inImmediate {
                purchaseLocked(userId, itemId, operationId, key)
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            if (!error.isUniqueConstraint()) throw error
            reconcilePurchase(key, userId, itemId)
        }
    }

    @OptIn(ExperimentalUuidApi::class)
    private suspend fun purchaseLocked(
        userId: String,
        itemId: String,
        operationId: String,
        key: String,
    ): PurchaseResult {
        val profile = database.profileDao().findProfile()
        if (profile == null || profile.id != userId) {
            return PurchaseResult.InvalidOperation
        }
        val existing = database.walletDao().findByIdempotencyKey(key)
        if (existing != null) {
            return if (purchaseMatches(existing, userId, itemId)) {
                PurchaseResult.AlreadyPurchased(existing.id, itemId)
            } else {
                PurchaseResult.InvalidOperation
            }
        }
        val item = database.shopDao().findItem(itemId) ?: return PurchaseResult.InvalidItem
        if (!item.enabled || item.price <= 0L || item.type !in ItemType.KNOWN) {
            return PurchaseResult.InvalidItem
        }
        val owned = database.inventoryDao().quantity(userId, itemId) ?: 0L
        if (owned < 0L) {
            return PurchaseResult.InvalidItem
        }
        if (!item.isConsumable && owned >= 1L) {
            return PurchaseResult.AlreadyOwned
        }
        if (item.isConsumable && owned == Long.MAX_VALUE) {
            return PurchaseResult.InvalidItem
        }
        val balance = database.walletDao().balance(userId)
        if (balance < item.price) {
            return PurchaseResult.InsufficientFunds(required = item.price, available = balance)
        }
        val transactionId = Uuid.random().toString()
        val now = time.snapshot().instant.toEpochMilliseconds()
        database.walletDao().insert(
            WalletTransactionEntity(
                id = transactionId,
                userId = userId,
                type = PURCHASE_TYPE,
                amountSigned = -item.price,
                sourceType = SHOP_SOURCE,
                sourceId = itemId,
                createdAt = now,
                idempotencyKey = key,
            ),
        )
        val hook = afterDebit
        if (hook != null) {
            hook()
        }
        if (owned == 0L) {
            database.inventoryDao().insert(
                InventoryEntryEntity(
                    userId = userId,
                    itemId = itemId,
                    quantity = 1L,
                ),
            )
        } else {
            val updated = database.inventoryDao().updateQuantity(
                userId = userId,
                itemId = itemId,
                expected = owned,
                quantity = owned + 1L,
            )
            check(updated == 1) { "Inventory quantity was not updated" }
        }
        return PurchaseResult.Purchased(transactionId, itemId)
    }

    private suspend fun reconcilePurchase(key: String, userId: String, itemId: String): PurchaseResult {
        val existing = database.walletDao().findByIdempotencyKey(key)
            ?: error("Unique purchase conflict could not be reconciled")
        return if (purchaseMatches(existing, userId, itemId)) {
            PurchaseResult.AlreadyPurchased(existing.id, itemId)
        } else {
            PurchaseResult.InvalidOperation
        }
    }

    private fun purchaseMatches(existing: WalletTransactionEntity, userId: String, itemId: String): Boolean =
        existing.userId == userId &&
            existing.type == PURCHASE_TYPE &&
            existing.sourceType == SHOP_SOURCE &&
            existing.sourceId == itemId &&
            existing.amountSigned < 0L &&
            existing.questId == null &&
            existing.localDate == null &&
            existing.attempt == null

    private fun List<ShopSnapshotRow>.toSnapshot(): ShopSnapshot {
        if (isEmpty()) {
            return ShopSnapshot(
                balance = 0L,
                items = emptyList(),
                inventory = emptyList(),
                equipment = CompanionEquipment(),
            )
        }
        val first = first()
        val equipment = CompanionEquipment(
            outfitId = first.equippedOutfitId,
            outfitName = first.equippedOutfitName,
            outfitAssetKey = first.equippedOutfitAssetKey,
            accessoryId = first.equippedAccessoryId,
            accessoryName = first.equippedAccessoryName,
            accessoryAssetKey = first.equippedAccessoryAssetKey,
            decorationId = first.equippedDecorationId,
        )
        val items = filter { it.enabled }.map { row ->
            ShopItem(
                id = row.itemId,
                type = row.type,
                name = row.name,
                price = row.price,
                assetKey = row.assetKey,
                isConsumable = row.isConsumable,
                enabled = row.enabled,
                ownedQuantity = row.quantity,
            )
        }
        val inventory = filter { it.quantity > 0L }.map { row ->
            InventoryItem(
                itemId = row.itemId,
                name = row.name,
                type = row.type,
                assetKey = row.assetKey,
                quantity = row.quantity,
                equipped = when (row.type) {
                    ItemType.OUTFIT -> row.itemId == equipment.outfitId
                    ItemType.ACCESSORY -> row.itemId == equipment.accessoryId
                    ItemType.DECORATION -> row.itemId == equipment.decorationId
                    else -> false
                },
            )
        }
        return ShopSnapshot(
            balance = first.balance,
            items = items,
            inventory = inventory,
            equipment = equipment,
        )
    }

    private companion object {
        const val PURCHASE_TYPE = "PURCHASE"
        const val SHOP_SOURCE = "SHOP_ITEM"
    }
}
