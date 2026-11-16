package io.github.tavantuan24.asalife.asahome.economy

import io.github.tavantuan24.asalife.asahome.projects.ProgressionCalculator
import io.github.tavantuan24.asalife.asahome.projects.ProgressionSnapshot
import io.github.tavantuan24.asalife.domain.model.WalletTransaction

/** Schema `asahome_purchases.kind`. */
enum class HomePurchaseKind(val walletSourceType: String) {
    HOUSE("ASAHOME_HOUSE"),
    FURNITURE("ASAHOME_FURNITURE"),
    PROJECT("ASAHOME_PROJECT"),
    APPEARANCE("ASAHOME_APPEARANCE"),
}

/** Ledger constants from `ASAHOME_DATA_SCHEMA.md` §2.3 / ADR-002. One currency: `wallet_transactions`. */
object AsaHomeLedger {
    const val PURCHASE_TYPE = "PURCHASE"

    fun idempotencyKey(userId: String, operationId: String): String = "asahome:purchase:$userId:$operationId"

    val sourceTypes: Set<String> = HomePurchaseKind.entries.map { it.walletSourceType }.toSet()
}

/** Schema `asahome_projects.status`. */
enum class ProjectStatus { ACTIVE, COMPLETED, CANCELLED }

data class HomeProjectRecord(
    val id: String,
    val userId: String,
    val houseId: String,
    val projectDefId: String,
    val status: ProjectStatus,
    val startedAt: Long,
    val completedAt: Long?,
    val purchaseTransactionId: String?,
)

data class OwnedHouse(val houseId: String, val acquiredAt: Long, val purchaseTransactionId: String?)

/** Schema `asahome_purchases` row (purchase history). */
data class HomePurchaseRecord(
    val operationId: String,
    val userId: String,
    val kind: HomePurchaseKind,
    val itemId: String,
    val quantity: Long,
    val unitPrice: Long,
    val transactionId: String,
    val createdAt: Long,
) {
    val total: Long get() = unitPrice * quantity
}

/**
 * Fresh economy state read inside the purchase transaction (so rules see the committed truth).
 * [walletHistory] is the user's existing ledger; progression is derived from it.
 */
data class HomeEconomyState(
    val userId: String,
    val balance: Long,
    val ownedHouses: Map<String, OwnedHouse>,
    val activeHouseId: String?,
    val activeRoomId: String?,
    /** furnitureId -> owned copies (placed + stored). */
    val inventory: Map<String, Long>,
    /** furnitureId -> placed copies across all houses. */
    val placedCounts: Map<String, Long>,
    val projects: List<HomeProjectRecord>,
    val walletHistory: List<WalletTransaction>,
) {
    val completedProjectIds: Set<String>
        get() = projects.filter { it.status == ProjectStatus.COMPLETED }.map { it.projectDefId }.toSet()

    fun progression(): ProgressionSnapshot = ProgressionCalculator.fromLedger(walletHistory, completedProjectIds)

    fun owned(furnitureId: String): Long = inventory[furnitureId] ?: 0L

    fun placed(furnitureId: String): Long = placedCounts[furnitureId] ?: 0L
}
