package io.github.tavantuan24.asalife.asahome

import io.github.tavantuan24.asalife.asahome.economy.AsaHomeEconomyRepository
import io.github.tavantuan24.asalife.asahome.economy.AsaHomeLedger
import io.github.tavantuan24.asalife.asahome.economy.CommitOutcome
import io.github.tavantuan24.asalife.asahome.economy.HomeEconomyState
import io.github.tavantuan24.asalife.asahome.economy.HomeProjectRecord
import io.github.tavantuan24.asalife.asahome.economy.HomePurchaseRecord
import io.github.tavantuan24.asalife.asahome.economy.HomePurchaseResult
import io.github.tavantuan24.asalife.asahome.economy.OwnedHouse
import io.github.tavantuan24.asalife.asahome.economy.ProjectStatus
import io.github.tavantuan24.asalife.asahome.economy.PurchaseDecision
import io.github.tavantuan24.asalife.asahome.economy.PurchaseGrant
import io.github.tavantuan24.asalife.domain.model.WalletTransaction
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * In-memory implementation of the persistence port with the same atomic semantics the Room
 * implementation must provide (one lock = one BEGIN IMMEDIATE transaction).
 */
class FakeAsaHomeEconomyRepository(val userId: String = USER) : AsaHomeEconomyRepository {
    private val lock = Mutex()
    val ledger = mutableListOf<WalletTransaction>()
    val owned = linkedMapOf<String, OwnedHouse>()
    var activeHouseId: String? = null
    var activeRoomId: String? = null
    val inventory = mutableMapOf<String, Long>()
    val placed = mutableMapOf<String, Long>()
    val projects = mutableListOf<HomeProjectRecord>()
    private val purchases = MutableStateFlow<List<HomePurchaseRecord>>(emptyList())
    var commitCalls = 0
    var decideCalls = 0
    private var seq = 0

    val purchaseRows: List<HomePurchaseRecord> get() = purchases.value
    val balance: Long get() = ledger.filter { it.userId == userId }.sumOf { it.amountSigned }

    fun credit(amount: Long, questId: String? = null, localDate: String? = null, type: String = "REWARD", source: String = "QUEST") {
        ledger += WalletTransaction(
            id = "tx-${seq++}", userId = userId, type = type, amountSigned = amount, sourceType = source,
            sourceId = "src-$seq", createdAt = seq.toLong(), idempotencyKey = "k-$seq", questId = questId,
            localDate = localDate, attempt = 1, zoneAtAward = "UTC",
        )
    }

    override suspend fun ensureStarterHome(userId: String, houseId: String, roomId: String, now: Long) = lock.withLock {
        if (houseId !in owned) owned[houseId] = OwnedHouse(houseId, now, null)
        if (activeHouseId == null) {
            activeHouseId = houseId
            activeRoomId = roomId
        }
    }

    override suspend fun loadState(userId: String): HomeEconomyState = lock.withLock { snapshot() }

    private fun snapshot() = HomeEconomyState(
        userId = userId,
        balance = balance,
        ownedHouses = owned.toMap(),
        activeHouseId = activeHouseId,
        activeRoomId = activeRoomId,
        inventory = inventory.toMap(),
        placedCounts = placed.toMap(),
        projects = projects.toList(),
        walletHistory = ledger.toList(),
    )

    override suspend fun commitPurchase(
        userId: String,
        operationId: String,
        now: Long,
        decide: (HomeEconomyState) -> PurchaseDecision,
    ): CommitOutcome = lock.withLock {
        commitCalls++
        purchases.value.firstOrNull { it.operationId == operationId && it.userId == userId }
            ?.let { return@withLock CommitOutcome.Replayed(it) }
        decideCalls++
        when (val decision = decide(snapshot())) {
            is PurchaseDecision.Reject -> CommitOutcome.Rejected(decision.result)
            is PurchaseDecision.Commit -> {
                val plan = decision.plan
                if (balance < plan.total) return@withLock CommitOutcome.Rejected(HomePurchaseResult.InsufficientFunds(plan.total, balance))
                val key = AsaHomeLedger.idempotencyKey(userId, operationId)
                check(ledger.none { it.idempotencyKey == key }) { "duplicate idempotency key" }
                val txId = "tx-${seq++}"
                ledger += WalletTransaction(
                    id = txId, userId = userId, type = AsaHomeLedger.PURCHASE_TYPE, amountSigned = -plan.total,
                    sourceType = plan.kind.walletSourceType, sourceId = plan.itemId, createdAt = now,
                    idempotencyKey = key, questId = null, localDate = null, attempt = null, zoneAtAward = null,
                )
                when (val g = plan.grant) {
                    is PurchaseGrant.House -> owned[g.houseId] = OwnedHouse(g.houseId, now, txId)
                    is PurchaseGrant.Furniture -> inventory[g.furnitureId] = (inventory[g.furnitureId] ?: 0L) + g.quantity
                    is PurchaseGrant.ProjectStart -> projects += HomeProjectRecord(
                        g.projectRecordId, userId, g.houseId, g.projectDefId, ProjectStatus.ACTIVE, now, null, txId,
                    )
                }
                val record = HomePurchaseRecord(operationId, userId, plan.kind, plan.itemId, plan.quantity, plan.unitPrice, txId, now)
                purchases.value = purchases.value + record
                CommitOutcome.Committed(record)
            }
        }
    }

    override suspend fun setActiveHouse(userId: String, houseId: String, roomId: String, now: Long) = lock.withLock {
        activeHouseId = houseId
        activeRoomId = roomId
    }

    override suspend fun completeProject(userId: String, projectRecordId: String, completedAt: Long): Boolean = lock.withLock {
        val i = projects.indexOfFirst { it.id == projectRecordId && it.userId == userId && it.status == ProjectStatus.ACTIVE }
        if (i < 0) return@withLock false
        projects[i] = projects[i].copy(status = ProjectStatus.COMPLETED, completedAt = completedAt)
        true
    }

    override fun observePurchaseHistory(userId: String): Flow<List<HomePurchaseRecord>> =
        purchases.map { list -> list.filter { it.userId == userId }.sortedByDescending { it.createdAt } }

    companion object {
        const val USER = "user-1"
    }
}
