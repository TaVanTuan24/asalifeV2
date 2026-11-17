package io.github.tavantuan24.asalife.asahome.economy

import io.github.tavantuan24.asalife.asahome.projects.RequirementProgress
import io.github.tavantuan24.asalife.domain.model.PurchaseResult

/**
 * AsaHome purchase outcome. Richer than the existing [PurchaseResult] (locks, tier and quantity caps)
 * so the shop UI can explain a refusal; [toPurchaseResult] maps back to the existing type that the
 * schema reuses and that the persistence primitive returns.
 */
sealed interface HomePurchaseResult {
    data class Purchased(val transactionId: String, val itemId: String) : HomePurchaseResult

    /** Same operationId replayed with the same request: the original result, nothing charged again. */
    data class AlreadyPurchased(val transactionId: String, val itemId: String) : HomePurchaseResult

    data class InsufficientFunds(val required: Long, val available: Long) : HomePurchaseResult {
        val missing: Long get() = (required - available).coerceAtLeast(0L)
    }

    data object AlreadyOwned : HomePurchaseResult

    data object HouseNotOwned : HomePurchaseResult

    data class Locked(val unmet: List<RequirementProgress>) : HomePurchaseResult

    data class TierTooLow(val requiredTier: Int, val currentTier: Int) : HomePurchaseResult

    /** Upgraded furniture whose FURNITURE_UPGRADE project is not completed yet. */
    data class NeedsProject(val projectId: String) : HomePurchaseResult

    data class QuantityCapReached(val max: Long, val owned: Long) : HomePurchaseResult

    data object InvalidItem : HomePurchaseResult

    /** Bad operationId / quantity, or an operationId reused for a different request. */
    data object InvalidOperation : HomePurchaseResult
}

fun HomePurchaseResult.toPurchaseResult(): PurchaseResult = when (this) {
    is HomePurchaseResult.Purchased -> PurchaseResult.Purchased(transactionId, itemId)
    is HomePurchaseResult.AlreadyPurchased -> PurchaseResult.AlreadyPurchased(transactionId, itemId)
    is HomePurchaseResult.InsufficientFunds -> PurchaseResult.InsufficientFunds(required, available)
    HomePurchaseResult.AlreadyOwned, is HomePurchaseResult.QuantityCapReached -> PurchaseResult.AlreadyOwned
    HomePurchaseResult.InvalidOperation -> PurchaseResult.InvalidOperation
    HomePurchaseResult.HouseNotOwned, is HomePurchaseResult.Locked, is HomePurchaseResult.TierTooLow,
    is HomePurchaseResult.NeedsProject, HomePurchaseResult.InvalidItem,
    -> PurchaseResult.InvalidItem
}

/** Maps the persistence primitive's answer (after the domain rules passed). */
fun PurchaseResult.toHomePurchaseResult(): HomePurchaseResult = when (this) {
    is PurchaseResult.Purchased -> HomePurchaseResult.Purchased(transactionId, itemId)
    is PurchaseResult.AlreadyPurchased -> HomePurchaseResult.AlreadyPurchased(transactionId, itemId)
    is PurchaseResult.InsufficientFunds -> HomePurchaseResult.InsufficientFunds(required, available)
    PurchaseResult.AlreadyOwned -> HomePurchaseResult.AlreadyOwned
    PurchaseResult.InvalidItem -> HomePurchaseResult.InvalidItem
    PurchaseResult.InvalidOperation -> HomePurchaseResult.InvalidOperation
}
