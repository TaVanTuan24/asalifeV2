package io.github.tavantuan24.asalife.asahome.economy

import kotlinx.coroutines.flow.Flow

/**
 * Persistence port for the AsaHome economy, implemented by Agent 07 on Room v16
 * (`ASAHOME_DATA_SCHEMA.md` §2.2–2.3). Defined here because no persistence interface had been pushed
 * on `agent/07-persistence` when the economy domain was written; 07 may move/rename it as long as the
 * semantics below hold.
 */
interface AsaHomeEconomyRepository {
    /**
     * Idempotently grants the free Starter Room (no wallet row, `purchaseTransactionId = null`) and
     * creates `asahome_state` pointing at it when missing (invariant I5). Never touches the ledger.
     */
    suspend fun ensureStarterHome(userId: String, houseId: String, roomId: String, now: Long)

    /** Current committed state (outside a transaction; for UI and non-money checks). */
    suspend fun loadState(userId: String): HomeEconomyState

    /**
     * Atomic purchase primitive. Implementations must run all of this in ONE `inImmediate` transaction:
     * 1. If an `asahome_purchases` row with [operationId] exists for [userId], return
     *    [CommitOutcome.Replayed] with it and write nothing.
     * 2. Read a fresh [HomeEconomyState] and call [decide] exactly once with it.
     * 3. [PurchaseDecision.Reject] → return [CommitOutcome.Rejected] and write nothing.
     * 4. [PurchaseDecision.Commit] → re-check `balance >= plan.total` (else Rejected with
     *    [HomePurchaseResult.InsufficientFunds]); insert the `wallet_transactions` debit
     *    (`type = PURCHASE`, `sourceType = plan.kind.walletSourceType`, `sourceId = plan.itemId`,
     *    `amountSigned = -plan.total`, `idempotencyKey = AsaHomeLedger.idempotencyKey(userId, operationId)`),
     *    the `asahome_purchases` row and the grant ([PurchaseGrant]); return [CommitOutcome.Committed].
     */
    suspend fun commitPurchase(
        userId: String,
        operationId: String,
        now: Long,
        decide: (HomeEconomyState) -> PurchaseDecision,
    ): CommitOutcome

    /** Writes `asahome_state.activeHouseId/activeRoomId`. Validation is done by the caller. */
    suspend fun setActiveHouse(userId: String, houseId: String, roomId: String, now: Long)

    /**
     * Conditional `UPDATE asahome_projects SET status = 'COMPLETED', completedAt = :now
     * WHERE id = :projectRecordId AND userId = :userId AND status = 'ACTIVE'`. Returns true if a row changed.
     */
    suspend fun completeProject(userId: String, projectRecordId: String, completedAt: Long): Boolean

    /** Purchase history, newest first (`asahome_purchases` ordered by `createdAt DESC`). */
    fun observePurchaseHistory(userId: String): Flow<List<HomePurchaseRecord>>
}

/** What a committed purchase grants, written in the same transaction as the debit. */
sealed interface PurchaseGrant {
    /** Insert `asahome_owned_houses(userId, houseId, acquiredAt = now, purchaseTransactionId)`. */
    data class House(val houseId: String) : PurchaseGrant

    /** Upsert `asahome_furniture_inventory.quantity += quantity`. */
    data class Furniture(val furnitureId: String, val quantity: Long) : PurchaseGrant

    /** Insert `asahome_projects(id = projectRecordId, status = ACTIVE, startedAt = now, purchaseTransactionId)`. */
    data class ProjectStart(val projectRecordId: String, val projectDefId: String, val houseId: String) : PurchaseGrant
}

data class PurchasePlan(
    val kind: HomePurchaseKind,
    val itemId: String,
    val quantity: Long,
    val unitPrice: Long,
    val grant: PurchaseGrant,
) {
    init {
        require(quantity > 0 && unitPrice > 0) { "Plans must debit a positive amount" }
    }

    val total: Long get() = unitPrice * quantity
}

sealed interface PurchaseDecision {
    data class Commit(val plan: PurchasePlan) : PurchaseDecision

    data class Reject(val result: HomePurchaseResult) : PurchaseDecision
}

sealed interface CommitOutcome {
    data class Committed(val record: HomePurchaseRecord) : CommitOutcome

    data class Replayed(val record: HomePurchaseRecord) : CommitOutcome

    data class Rejected(val result: HomePurchaseResult) : CommitOutcome
}
