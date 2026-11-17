package io.github.tavantuan24.asalife.asahome

import io.github.tavantuan24.asalife.asahome.catalog.AsaHomeCatalog
import io.github.tavantuan24.asalife.asahome.catalog.HomeCatalog
import io.github.tavantuan24.asalife.asahome.data.FurnitureInventoryRecord
import io.github.tavantuan24.asalife.asahome.data.FurnitureRepository
import io.github.tavantuan24.asalife.asahome.data.HomeProjectRecord
import io.github.tavantuan24.asalife.asahome.data.HomeProjectStatus
import io.github.tavantuan24.asalife.asahome.data.HomePurchaseKind
import io.github.tavantuan24.asalife.asahome.data.HomePurchaseRecord
import io.github.tavantuan24.asalife.asahome.data.HomePurchaseRepository
import io.github.tavantuan24.asalife.asahome.data.HomePurchaseRequest
import io.github.tavantuan24.asalife.asahome.data.HomeRepository
import io.github.tavantuan24.asalife.asahome.data.HomeSceneRecord
import io.github.tavantuan24.asalife.asahome.data.HomeStateRecord
import io.github.tavantuan24.asalife.asahome.data.LayoutChange
import io.github.tavantuan24.asalife.asahome.data.LayoutResult
import io.github.tavantuan24.asalife.asahome.data.LayoutRuleChecker
import io.github.tavantuan24.asalife.asahome.data.OwnedHouseRecord
import io.github.tavantuan24.asalife.asahome.data.PlacementRecord
import io.github.tavantuan24.asalife.asahome.data.RoomAppearanceRecord
import io.github.tavantuan24.asalife.asahome.data.RoomGeometryProvider
import io.github.tavantuan24.asalife.asahome.economy.HomeEconomyStateLoader
import io.github.tavantuan24.asalife.asahome.economy.OperationIds
import io.github.tavantuan24.asalife.domain.model.PurchaseResult
import io.github.tavantuan24.asalife.domain.model.WalletTransaction
import io.github.tavantuan24.asalife.domain.repository.WalletRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * In-memory stand-in for Agent 07's persistence (HomeRepository, FurnitureRepository,
 * HomePurchaseRepository) and the existing WalletRepository. The purchase primitive mirrors the
 * semantics documented on `HomePurchaseRequest` / `RoomHomePurchaseRepository` (one lock = one
 * BEGIN IMMEDIATE transaction) so the domain is tested against the real contract.
 */
class FakeAsaHomeBackend(
    val userId: String = USER,
    private val catalog: HomeCatalog = AsaHomeCatalog.default,
    var now: Long = 1_000_000L,
) {
    private val lock = Mutex()
    val ledger = mutableListOf<WalletTransaction>()
    val owned = linkedMapOf<String, OwnedHouseRecord>()
    var state: HomeStateRecord? = null
    val inventoryMap = mutableMapOf<String, Long>()
    val placed = mutableMapOf<String, Long>()
    val projectRows = mutableListOf<HomeProjectRecord>()
    private val purchaseRowsFlow = MutableStateFlow<List<HomePurchaseRecord>>(emptyList())
    var primitiveCalls = 0
    private var seq = 0

    val purchaseRows: List<HomePurchaseRecord> get() = purchaseRowsFlow.value
    val balance: Long get() = ledger.filter { it.userId == userId }.sumOf { it.amountSigned }

    fun credit(amount: Long, questId: String? = null, localDate: String? = null, type: String = "REWARD", source: String = "QUEST") {
        seq++
        ledger += WalletTransaction(
            id = "tx-$seq", userId = userId, type = type, amountSigned = amount, sourceType = source,
            sourceId = "src-$seq", createdAt = seq.toLong(), idempotencyKey = "k-$seq", questId = questId,
            localDate = localDate, attempt = 1, zoneAtAward = "UTC",
        )
    }

    val wallet = object : WalletRepository {
        override fun observeBalance(userId: String): Flow<Long> = flowOf(balance)
        override fun observeHistory(userId: String): Flow<List<WalletTransaction>> = flowOf(ledger.toList())
    }

    val home = object : HomeRepository {
        override suspend fun ensureStarterHome(userId: String, starterHouseId: String): HomeStateRecord? = lock.withLock {
            val house = catalog.house(starterHouseId) ?: return@withLock null
            if (house.id !in owned) owned[house.id] = OwnedHouseRecord(userId, house.id, now, null)
            state ?: HomeStateRecord(userId, house.id, catalog.rooms(house.id).first { it.unlockedByDefault }.roomId, 0L, null, null, null, null, now)
                .also { state = it }
        }

        override suspend fun state(userId: String): HomeStateRecord? = state
        override fun observeState(userId: String): Flow<HomeStateRecord?> = flowOf(state)
        override suspend fun ownedHouses(userId: String): List<OwnedHouseRecord> = owned.values.toList()
        override fun observeOwnedHouses(userId: String): Flow<List<OwnedHouseRecord>> = flowOf(owned.values.toList())
        override suspend fun loadScene(userId: String, geometry: RoomGeometryProvider): HomeSceneRecord? = null

        override suspend fun setActive(userId: String, houseId: String, roomId: String?): HomeStateRecord? = lock.withLock {
            if (houseId !in owned) return@withLock null
            val room = roomId ?: return@withLock null
            val def = catalog.room(houseId, room) ?: return@withLock null
            // Same rule as RoomHomeRepository: unlockedByDefault or COMPLETED "unlock_room:<roomId>".
            val unlocked = def.unlockedByDefault || projectRows.any {
                it.projectDefId == "unlock_room:$room" && it.houseId == houseId && it.status == HomeProjectStatus.COMPLETED
            }
            if (!unlocked) return@withLock null
            val current = state ?: return@withLock null
            current.copy(activeHouseId = houseId, activeRoomId = room, layoutRevision = current.layoutRevision + 1, updatedAt = now)
                .also { state = it }
        }

        override suspend fun saveAsaPosition(userId: String, roomId: String?, x: Int?, y: Int?, facing: String?): Boolean = true
        override suspend fun appearances(userId: String, houseId: String): List<RoomAppearanceRecord> = emptyList()
        override suspend fun setRoomAppearance(userId: String, houseId: String, roomId: String, wallStyleId: String, floorStyleId: String) = true
        override suspend fun projects(userId: String): List<HomeProjectRecord> = projectRows.toList()
        override fun observeProjects(userId: String): Flow<List<HomeProjectRecord>> = flowOf(projectRows.toList())

        override suspend fun completeProject(userId: String, projectId: String): Boolean = lock.withLock {
            val i = projectRows.indexOfFirst { it.id == projectId && it.userId == userId && it.status == HomeProjectStatus.ACTIVE }
            if (i < 0) return@withLock false
            projectRows[i] = projectRows[i].copy(status = HomeProjectStatus.COMPLETED, completedAt = now)
            true
        }

        override suspend fun isRoomUnlocked(userId: String, houseId: String, roomId: String): Boolean = false
    }

    val furniture = object : FurnitureRepository {
        override suspend fun inventory(userId: String) =
            inventoryMap.map { (id, q) -> FurnitureInventoryRecord(userId, id, q, placed[id] ?: 0L) }
        override fun observeInventory(userId: String): Flow<List<FurnitureInventoryRecord>> = flowOf(emptyList())
        override suspend fun placements(userId: String, houseId: String): List<PlacementRecord> = emptyList()
        override fun observePlacements(userId: String, houseId: String): Flow<List<PlacementRecord>> = flowOf(emptyList())
        override suspend fun applyLayout(
            userId: String,
            change: LayoutChange,
            checker: LayoutRuleChecker,
            geometry: RoomGeometryProvider,
        ): LayoutResult =
            error("not used by economy tests")
        override suspend fun returnToInventory(userId: String, placementIds: List<String>): List<String> = emptyList()
        override suspend fun grantFree(userId: String, grantId: String, items: Map<String, Long>, maxStack: Long) = false
    }

    val purchases = object : HomePurchaseRepository {
        override suspend fun purchase(request: HomePurchaseRequest): PurchaseResult = lock.withLock {
            primitiveCalls++
            if (!OperationIds.isValid(request.operationId) || request.userId != userId) return@withLock PurchaseResult.InvalidOperation
            purchaseRows.firstOrNull { it.operationId == request.operationId }?.let { r ->
                val same = r.kind == request.kind && r.itemId == request.itemId && r.quantity == request.quantity
                return@withLock if (same) PurchaseResult.AlreadyPurchased(r.transactionId, r.itemId) else PurchaseResult.InvalidOperation
            }
            val unitPrice = when (request.kind) {
                HomePurchaseKind.HOUSE -> {
                    val h = catalog.house(request.itemId)?.takeIf { it.enabled && it.price > 0 } ?: return@withLock PurchaseResult.InvalidItem
                    if (h.id in owned) return@withLock PurchaseResult.AlreadyOwned
                    h.price
                }
                HomePurchaseKind.FURNITURE -> {
                    val f = catalog.furniture(request.itemId)?.takeIf { it.enabled && it.price > 0 } ?: return@withLock PurchaseResult.InvalidItem
                    val maxTier = owned.keys.mapNotNull { catalog.house(it)?.tier }.maxOrNull() ?: -1
                    if (f.minHouseTier > maxTier) return@withLock PurchaseResult.InvalidItem
                    val have = inventoryMap[f.id] ?: 0L
                    if (have >= request.maxStack || request.quantity > request.maxStack - have) return@withLock PurchaseResult.AlreadyOwned
                    f.price
                }
                HomePurchaseKind.PROJECT, HomePurchaseKind.APPEARANCE -> {
                    val price = request.unitPrice?.takeIf { it > 0 } ?: return@withLock PurchaseResult.InvalidItem
                    val house = request.targetHouseId ?: return@withLock PurchaseResult.InvalidItem
                    if (house !in owned) return@withLock PurchaseResult.InvalidItem
                    if (projectRows.any { it.projectDefId == request.itemId }) return@withLock PurchaseResult.AlreadyOwned
                    price
                }
            }
            val total = unitPrice * request.quantity
            if (balance < total) return@withLock PurchaseResult.InsufficientFunds(total, balance)
            seq++
            val txId = "tx-$seq"
            ledger += WalletTransaction(
                id = txId, userId = userId, type = "PURCHASE", amountSigned = -total, sourceType = request.kind.sourceType,
                sourceId = request.itemId, createdAt = now, idempotencyKey = HomePurchaseRepository.idempotencyKey(userId, request.operationId),
                questId = null, localDate = null, attempt = null, zoneAtAward = null,
            )
            purchaseRowsFlow.value = purchaseRows +
                HomePurchaseRecord(request.operationId, userId, request.kind, request.itemId, request.quantity, unitPrice, txId, now)
            when (request.kind) {
                HomePurchaseKind.HOUSE -> owned[request.itemId] = OwnedHouseRecord(userId, request.itemId, now, txId)
                HomePurchaseKind.FURNITURE -> inventoryMap[request.itemId] = (inventoryMap[request.itemId] ?: 0L) + request.quantity
                HomePurchaseKind.PROJECT -> projectRows += HomeProjectRecord(
                    request.operationId, userId, request.targetHouseId!!, request.itemId, HomeProjectStatus.ACTIVE, now, null, txId,
                )
                HomePurchaseKind.APPEARANCE -> Unit
            }
            PurchaseResult.Purchased(txId, request.itemId)
        }

        override suspend fun purchases(userId: String): List<HomePurchaseRecord> = purchaseRows
        override fun observePurchases(userId: String): Flow<List<HomePurchaseRecord>> = purchaseRowsFlow.map { it.sortedBy { r -> r.createdAt } }
        override suspend fun ownedAppearanceIds(userId: String): Set<String> = emptySet()
    }

    val loader = HomeEconomyStateLoader(home, furniture, purchases, wallet)

    companion object {
        const val USER = "user-1"
    }
}
