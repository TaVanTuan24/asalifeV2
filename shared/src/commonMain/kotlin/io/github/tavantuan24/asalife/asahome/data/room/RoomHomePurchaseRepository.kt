package io.github.tavantuan24.asalife.asahome.data.room

import io.github.tavantuan24.asalife.asahome.data.HomeProjectStatus
import io.github.tavantuan24.asalife.asahome.data.HomePurchaseKind
import io.github.tavantuan24.asalife.asahome.data.HomePurchaseRecord
import io.github.tavantuan24.asalife.asahome.data.HomePurchaseRepository
import io.github.tavantuan24.asalife.asahome.data.HomePurchaseRequest
import io.github.tavantuan24.asalife.data.local.AsaLifeDatabase
import io.github.tavantuan24.asalife.data.local.entity.WalletTransactionEntity
import io.github.tavantuan24.asalife.data.local.entity.asahome.FurnitureInventoryEntity
import io.github.tavantuan24.asalife.data.local.entity.asahome.HomeProjectEntity
import io.github.tavantuan24.asalife.data.local.entity.asahome.HomePurchaseEntity
import io.github.tavantuan24.asalife.data.local.entity.asahome.OwnedHouseEntity
import io.github.tavantuan24.asalife.data.local.inImmediate
import io.github.tavantuan24.asalife.data.local.isCanonicalUuid
import io.github.tavantuan24.asalife.data.local.isUniqueConstraint
import io.github.tavantuan24.asalife.domain.model.PurchaseResult
import io.github.tavantuan24.asalife.domain.time.TimeEnvironment
import kotlin.coroutines.CoroutineContext
import kotlin.coroutines.cancellation.CancellationException
import kotlin.uuid.ExperimentalUuidApi
import kotlin.uuid.Uuid
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/**
 * ADR-002 purchase primitive. Same structure as `RoomShopRepository.purchase`: BEGIN IMMEDIATE,
 * idempotency key on `wallet_transactions`, unique-conflict reconciliation, cancellation checks
 * between writes so a cancelled caller rolls everything back.
 */
class RoomHomePurchaseRepository(
    private val database: AsaLifeDatabase,
    private val time: TimeEnvironment,
) : HomePurchaseRepository {
    private val catalog get() = database.asaHomeCatalogDao()
    private val stateDao get() = database.asaHomeStateDao()
    private val furnitureDao get() = database.asaHomeFurnitureDao()
    private val purchaseDao get() = database.asaHomePurchaseDao()

    override suspend fun purchase(request: HomePurchaseRequest): PurchaseResult {
        if (request.operationId.isBlank() || !request.operationId.isCanonicalUuid()) {
            return PurchaseResult.InvalidOperation
        }
        val key = HomePurchaseRepository.idempotencyKey(request.userId, request.operationId)
        val caller = currentCoroutineContext()
        return try {
            database.inImmediate {
                caller.ensureActive()
                val result = purchaseLocked(request, key, caller)
                caller.ensureActive()
                result
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            if (!error.isUniqueConstraint()) throw error
            val existing = database.walletDao().findByIdempotencyKey(key)
            if (existing == null) {
                // A concurrent different operation won a non-stackable grant (house/project/appearance):
                // retry once so the caller gets the proper AlreadyOwned/InsufficientFunds answer.
                return database.inImmediate {
                    caller.ensureActive()
                    val result = purchaseLocked(request, key, caller)
                    caller.ensureActive()
                    result
                }
            }
            replayResult(existing, request)
        }
    }

    @OptIn(ExperimentalUuidApi::class)
    private suspend fun purchaseLocked(
        request: HomePurchaseRequest,
        key: String,
        caller: CoroutineContext,
    ): PurchaseResult {
        val userId = request.userId
        val profile = database.profileDao().findProfile()
        if (profile == null || profile.id != userId) return PurchaseResult.InvalidOperation
        database.walletDao().findByIdempotencyKey(key)?.let { return replayResult(it, request) }
        if (purchaseDao.purchase(request.operationId) != null) return PurchaseResult.InvalidOperation
        if (request.itemId.isBlank()) return PurchaseResult.InvalidItem

        val unitPrice: Long = when (request.kind) {
            HomePurchaseKind.HOUSE -> {
                if (request.quantity != 1L) return PurchaseResult.InvalidItem
                val house = catalog.house(request.itemId) ?: return PurchaseResult.InvalidItem
                if (!house.enabled || house.price <= 0L) return PurchaseResult.InvalidItem
                if (request.unitPrice != null && request.unitPrice != house.price) return PurchaseResult.InvalidItem
                if (stateDao.ownedHouse(userId, house.id) != null) return PurchaseResult.AlreadyOwned
                house.price
            }
            HomePurchaseKind.FURNITURE -> {
                if (request.quantity < 1L || request.maxStack < 1L) return PurchaseResult.InvalidItem
                val item = catalog.furnitureItem(request.itemId) ?: return PurchaseResult.InvalidItem
                if (!item.enabled || item.price <= 0L) return PurchaseResult.InvalidItem
                if (request.unitPrice != null && request.unitPrice != item.price) return PurchaseResult.InvalidItem
                val maxTier = stateDao.maxOwnedTier(userId) ?: -1
                if (item.minHouseTier > maxTier) return PurchaseResult.InvalidItem
                val owned = furnitureDao.quantity(userId, item.id) ?: 0L
                if (owned < 0L) return PurchaseResult.InvalidItem
                if (owned >= request.maxStack || request.quantity > request.maxStack - owned) return PurchaseResult.AlreadyOwned
                item.price
            }
            HomePurchaseKind.PROJECT, HomePurchaseKind.APPEARANCE -> {
                if (request.quantity != 1L) return PurchaseResult.InvalidItem
                val price = request.unitPrice ?: return PurchaseResult.InvalidItem
                if (price <= 0L) return PurchaseResult.InvalidItem
                val houseId = request.targetHouseId ?: return PurchaseResult.InvalidItem
                if (stateDao.ownedHouse(userId, houseId) == null) return PurchaseResult.InvalidItem
                val alreadyOwned = if (request.kind == HomePurchaseKind.PROJECT) {
                    purchaseDao.projectByDef(userId, request.itemId) != null
                } else {
                    purchaseDao.countFor(userId, HomePurchaseKind.APPEARANCE.name, request.itemId) > 0
                }
                if (alreadyOwned) return PurchaseResult.AlreadyOwned
                price
            }
        }
        if (request.quantity > Long.MAX_VALUE / unitPrice) return PurchaseResult.InvalidItem
        val total = unitPrice * request.quantity
        val balance = database.walletDao().balance(userId)
        if (balance < total) return PurchaseResult.InsufficientFunds(required = total, available = balance)

        val transactionId = Uuid.random().toString()
        val now = time.snapshot().instant.toEpochMilliseconds()
        database.walletDao().insert(
            WalletTransactionEntity(
                id = transactionId,
                userId = userId,
                type = PURCHASE_TYPE,
                amountSigned = -total,
                sourceType = request.kind.sourceType,
                sourceId = request.itemId,
                createdAt = now,
                idempotencyKey = key,
            ),
        )
        caller.ensureActive()
        purchaseDao.insertPurchase(
            HomePurchaseEntity(
                operationId = request.operationId,
                userId = userId,
                kind = request.kind.name,
                itemId = request.itemId,
                quantity = request.quantity,
                unitPrice = unitPrice,
                transactionId = transactionId,
                createdAt = now,
            ),
        )
        caller.ensureActive()
        grant(request, transactionId, now)
        caller.ensureActive()
        return PurchaseResult.Purchased(transactionId, request.itemId)
    }

    private suspend fun grant(request: HomePurchaseRequest, transactionId: String, now: Long) {
        val userId = request.userId
        when (request.kind) {
            HomePurchaseKind.HOUSE -> stateDao.insertOwnedHouse(
                OwnedHouseEntity(userId = userId, houseId = request.itemId, acquiredAt = now, purchaseTransactionId = transactionId),
            )
            HomePurchaseKind.FURNITURE -> {
                val stored = furnitureDao.quantity(userId, request.itemId)
                if (stored == null) {
                    furnitureDao.insertInventory(FurnitureInventoryEntity(userId, request.itemId, request.quantity))
                } else {
                    val updated = furnitureDao.updateQuantity(userId, request.itemId, stored, stored + request.quantity)
                    check(updated == 1) { "Furniture quantity was not updated" }
                }
            }
            HomePurchaseKind.PROJECT -> purchaseDao.insertProject(
                HomeProjectEntity(
                    id = request.operationId,
                    userId = userId,
                    houseId = checkNotNull(request.targetHouseId),
                    projectDefId = request.itemId,
                    status = HomeProjectStatus.ACTIVE.name,
                    startedAt = now,
                    completedAt = null,
                    purchaseTransactionId = transactionId,
                ),
            )
            HomePurchaseKind.APPEARANCE -> Unit // ownership is the asahome_purchases row itself
        }
    }

    private suspend fun replayResult(existing: WalletTransactionEntity, request: HomePurchaseRequest): PurchaseResult {
        val audit = purchaseDao.purchase(request.operationId)
        val matches = existing.userId == request.userId &&
            existing.type == PURCHASE_TYPE &&
            existing.sourceType == request.kind.sourceType &&
            existing.sourceId == request.itemId &&
            existing.amountSigned < 0L &&
            existing.questId == null &&
            audit != null &&
            audit.userId == request.userId &&
            audit.transactionId == existing.id &&
            audit.kind == request.kind.name &&
            audit.itemId == request.itemId &&
            audit.quantity == request.quantity
        return if (matches) PurchaseResult.AlreadyPurchased(existing.id, request.itemId) else PurchaseResult.InvalidOperation
    }

    override suspend fun purchases(userId: String): List<HomePurchaseRecord> =
        purchaseDao.purchases(userId).mapNotNull { it.toRecordOrNull() }

    override fun observePurchases(userId: String): Flow<List<HomePurchaseRecord>> =
        purchaseDao.observePurchases(userId).map { rows -> rows.mapNotNull { it.toRecordOrNull() } }

    override suspend fun ownedAppearanceIds(userId: String): Set<String> =
        purchaseDao.purchases(userId).filter { it.kind == HomePurchaseKind.APPEARANCE.name }.map { it.itemId }.toSet()

    private companion object {
        const val PURCHASE_TYPE = "PURCHASE"
    }
}
