package io.github.tavantuan24.asalife.asahome.economy

import io.github.tavantuan24.asalife.asahome.data.FurnitureRepository
import io.github.tavantuan24.asalife.asahome.data.HomeProjectRecord
import io.github.tavantuan24.asalife.asahome.data.HomeProjectStatus
import io.github.tavantuan24.asalife.asahome.data.HomePurchaseKind
import io.github.tavantuan24.asalife.asahome.data.HomePurchaseRepository
import io.github.tavantuan24.asalife.asahome.data.HomePurchaseRequest
import io.github.tavantuan24.asalife.asahome.data.HomeRepository
import io.github.tavantuan24.asalife.asahome.data.OwnedHouseRecord
import io.github.tavantuan24.asalife.asahome.projects.ProgressionCalculator
import io.github.tavantuan24.asalife.asahome.projects.ProgressionSnapshot
import io.github.tavantuan24.asalife.domain.model.WalletTransaction
import io.github.tavantuan24.asalife.domain.repository.WalletRepository
import kotlinx.coroutines.flow.first

/** Ledger constants from `ASAHOME_DATA_SCHEMA.md` §2.3 / ADR-002. One currency: `wallet_transactions`. */
object AsaHomeLedger {
    const val PURCHASE_TYPE = "PURCHASE"

    fun idempotencyKey(userId: String, operationId: String): String = HomePurchaseRepository.idempotencyKey(userId, operationId)

    val sourceTypes: Set<String> = HomePurchaseKind.entries.map { it.sourceType }.toSet()
}

/**
 * Everything the economy rules need, read from the persistence repositories (Agent 07) and the
 * existing wallet. Progression is derived from the wallet history (quest/alarm rewards).
 */
data class HomeEconomyState(
    val userId: String,
    val balance: Long,
    val ownedHouses: Map<String, OwnedHouseRecord>,
    val activeHouseId: String?,
    val activeRoomId: String?,
    /** furnitureId -> owned copies (placed + stored). */
    val inventory: Map<String, Long>,
    /** furnitureId -> placed copies. */
    val placedCounts: Map<String, Long>,
    val projects: List<HomeProjectRecord>,
    val walletHistory: List<WalletTransaction>,
    /** `asahome_purchases.operationId`s already used by this user (replays skip the rules). */
    val purchaseOperationIds: Set<String> = emptySet(),
) {
    val completedProjectIds: Set<String>
        get() = projects.filter { it.status == HomeProjectStatus.COMPLETED }.map { it.projectDefId }.toSet()

    fun progression(): ProgressionSnapshot = ProgressionCalculator.fromLedger(walletHistory, completedProjectIds)

    fun owned(furnitureId: String): Long = inventory[furnitureId] ?: 0L

    fun placed(furnitureId: String): Long = placedCounts[furnitureId] ?: 0L
}

/** Reads [HomeEconomyState] through the persistence interfaces; no Room code here. */
class HomeEconomyStateLoader(
    private val home: HomeRepository,
    private val furniture: FurnitureRepository,
    private val purchases: HomePurchaseRepository,
    private val wallet: WalletRepository,
) {
    suspend fun load(userId: String): HomeEconomyState {
        val state = home.state(userId)
        val inventory = furniture.inventory(userId)
        return HomeEconomyState(
            userId = userId,
            balance = wallet.observeBalance(userId).first(),
            ownedHouses = home.ownedHouses(userId).associateBy { it.houseId },
            activeHouseId = state?.activeHouseId,
            activeRoomId = state?.activeRoomId,
            inventory = inventory.associate { it.furnitureId to it.quantity },
            placedCounts = inventory.associate { it.furnitureId to it.placed },
            projects = home.projects(userId),
            walletHistory = wallet.observeHistory(userId).first(),
            purchaseOperationIds = purchases.purchases(userId).map { it.operationId }.toSet(),
        )
    }
}

/** A validated purchase, handed to the atomic primitive [HomePurchaseRepository.purchase]. */
data class PurchasePlan(
    val kind: HomePurchaseKind,
    val itemId: String,
    val quantity: Long,
    val unitPrice: Long,
    /** Required by persistence for PROJECT / APPEARANCE. */
    val targetHouseId: String? = null,
    val maxStack: Long = FurnitureRepository.DEFAULT_MAX_STACK,
) {
    fun toRequest(userId: String, operationId: String) = HomePurchaseRequest(
        userId = userId,
        operationId = operationId,
        kind = kind,
        itemId = itemId,
        quantity = quantity,
        unitPrice = unitPrice,
        targetHouseId = targetHouseId,
        maxStack = maxStack,
    )
}

sealed interface PurchaseDecision {
    data class Commit(val plan: PurchasePlan) : PurchaseDecision

    data class Reject(val result: HomePurchaseResult) : PurchaseDecision
}
