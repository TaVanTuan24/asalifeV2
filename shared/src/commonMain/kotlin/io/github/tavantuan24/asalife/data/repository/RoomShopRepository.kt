package io.github.tavantuan24.asalife.data.repository

import io.github.tavantuan24.asalife.data.local.AsaLifeDatabase
import io.github.tavantuan24.asalife.data.local.dao.DecorationSlotRow
import io.github.tavantuan24.asalife.data.local.dao.ShopSnapshotRow
import io.github.tavantuan24.asalife.data.local.entity.InventoryEntryEntity
import io.github.tavantuan24.asalife.data.local.entity.ItemConsumptionEntity
import io.github.tavantuan24.asalife.data.local.entity.WalletTransactionEntity
import io.github.tavantuan24.asalife.data.local.inImmediate
import io.github.tavantuan24.asalife.data.local.isCanonicalUuid
import io.github.tavantuan24.asalife.data.local.isUniqueConstraint
import io.github.tavantuan24.asalife.domain.model.ConsumeResult
import io.github.tavantuan24.asalife.domain.model.CompanionEquipment
import io.github.tavantuan24.asalife.domain.model.EquippedDecoration
import io.github.tavantuan24.asalife.domain.model.InventoryItem
import io.github.tavantuan24.asalife.domain.model.ItemType
import io.github.tavantuan24.asalife.domain.model.PurchaseResult
import io.github.tavantuan24.asalife.domain.model.ShopItem
import io.github.tavantuan24.asalife.domain.model.ShopSnapshot
import io.github.tavantuan24.asalife.domain.repository.ShopRepository
import io.github.tavantuan24.asalife.domain.time.TimeEnvironment
import io.github.tavantuan24.asalife.domain.usecase.DailyQuestPolicy
import kotlin.coroutines.CoroutineContext
import kotlin.coroutines.cancellation.CancellationException
import kotlin.uuid.ExperimentalUuidApi
import kotlin.uuid.Uuid
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine

class RoomShopRepository(
    private val database: AsaLifeDatabase,
    private val time: TimeEnvironment,
) : ShopRepository {
    override fun observeShop(userId: String): Flow<ShopSnapshot> =
        combine(
            database.shopDao().observeShopRows(userId),
            database.decorationSlotDao().observeAll(),
        ) { rows, slots -> rows.toSnapshot(slots.decorationsFor(userId)) }

    override suspend fun purchase(userId: String, itemId: String, operationId: String): PurchaseResult {
        if (operationId.isBlank() || !operationId.isCanonicalUuid()) {
            return PurchaseResult.InvalidOperation
        }
        val key = DailyQuestPolicy.purchaseKey(userId, operationId)
        val caller = currentCoroutineContext()
        return try {
            database.inImmediate {
                caller.ensureActive()
                val result = purchaseLocked(userId, itemId, operationId, key, caller)
                caller.ensureActive()
                result
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            if (!error.isUniqueConstraint()) throw error
            val existing = database.walletDao().findByIdempotencyKey(key)
            if (existing == null) {
                return database.inImmediate {
                    caller.ensureActive()
                    val result = purchaseLocked(userId, itemId, operationId, key, caller)
                    caller.ensureActive()
                    result
                }
            }
            reconcilePurchase(key, userId, itemId)
        }
    }

    override suspend fun consume(userId: String, itemId: String, operationId: String): ConsumeResult {
        if (operationId.isBlank() || !operationId.isCanonicalUuid()) {
            return ConsumeResult.InvalidOperation
        }
        val caller = currentCoroutineContext()
        return try {
            database.inImmediate {
                caller.ensureActive()
                val result = consumeLocked(userId, itemId, operationId, caller)
                caller.ensureActive()
                result
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            if (!error.isUniqueConstraint()) throw error
            val existing = database.itemConsumptionDao().find(userId, operationId)
                ?: throw error
            if (existing.itemId == itemId) {
                ConsumeResult.AlreadyConsumed(operationId, itemId)
            } else {
                ConsumeResult.InvalidOperation
            }
        }
    }

    @OptIn(ExperimentalUuidApi::class)
    private suspend fun purchaseLocked(
        userId: String,
        itemId: String,
        operationId: String,
        key: String,
        caller: CoroutineContext,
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
        val storedQuantity = database.inventoryDao().quantity(userId, itemId)
        val owned = storedQuantity ?: 0L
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
        caller.ensureActive()
        if (storedQuantity == null) {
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
        caller.ensureActive()
        return PurchaseResult.Purchased(transactionId, itemId)
    }

    private suspend fun consumeLocked(
        userId: String,
        itemId: String,
        operationId: String,
        caller: CoroutineContext,
    ): ConsumeResult {
        val profile = database.profileDao().findProfile()
        if (profile == null || profile.id != userId) {
            return ConsumeResult.InvalidOperation
        }
        val existing = database.itemConsumptionDao().find(userId, operationId)
        if (existing != null) {
            return if (existing.itemId == itemId) {
                ConsumeResult.AlreadyConsumed(operationId, itemId)
            } else {
                ConsumeResult.InvalidOperation
            }
        }
        val item = database.shopDao().findItem(itemId) ?: return ConsumeResult.InvalidItem
        if (item.type != ItemType.FOOD || !item.isConsumable) {
            return ConsumeResult.NotConsumable
        }
        val decremented = database.inventoryDao().decrementOne(userId, itemId)
        if (decremented == 0) {
            return ConsumeResult.OutOfStock
        }
        caller.ensureActive()
        val now = time.snapshot().instant.toEpochMilliseconds()
        database.itemConsumptionDao().insert(
            ItemConsumptionEntity(
                userId = userId,
                operationId = operationId,
                itemId = itemId,
                createdAt = now,
            ),
        )
        caller.ensureActive()
        return ConsumeResult.Consumed(operationId, itemId)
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

    private fun List<ShopSnapshotRow>.toSnapshot(decorations: List<EquippedDecoration>): ShopSnapshot {
        if (isEmpty()) {
            return ShopSnapshot(
                balance = 0L,
                items = emptyList(),
                inventory = emptyList(),
                equipment = CompanionEquipment(decorations = decorations),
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
            eyewearId = first.equippedEyewearId,
            eyewearName = first.equippedEyewearName,
            eyewearAssetKey = first.equippedEyewearAssetKey,
            decorations = decorations,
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
                    ItemType.ACCESSORY -> row.itemId == equipment.accessoryId || row.itemId == equipment.eyewearId
                    ItemType.DECORATION -> decorations.any { it.itemId == row.itemId }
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
