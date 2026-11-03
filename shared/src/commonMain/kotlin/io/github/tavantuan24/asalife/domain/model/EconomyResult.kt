package io.github.tavantuan24.asalife.domain.model

sealed interface CompleteQuestResult {
    data class Awarded(val transactionId: String, val amount: Long) : CompleteQuestResult
    data class AlreadyClaimed(val transactionId: String) : CompleteQuestResult
    data object DailyLimitReached : CompleteQuestResult
    data object DayChanged : CompleteQuestResult
    data object InvalidQuest : CompleteQuestResult
    data object InvalidAttempt : CompleteQuestResult
}

sealed interface PurchaseResult {
    data class Purchased(val transactionId: String, val itemId: String) : PurchaseResult
    data class AlreadyPurchased(val transactionId: String, val itemId: String) : PurchaseResult
    data object AlreadyOwned : PurchaseResult
    data class InsufficientFunds(val required: Long, val available: Long) : PurchaseResult
    data object InvalidItem : PurchaseResult
    data object InvalidOperation : PurchaseResult
}

sealed interface EquipResult {
    data object Equipped : EquipResult
    data object AlreadyEquipped : EquipResult
    data object NotOwned : EquipResult
    data object UnsupportedSlot : EquipResult
    data object InvalidItem : EquipResult
}
