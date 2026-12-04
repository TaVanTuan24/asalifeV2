package io.github.tavantuan24.asalife.domain.overlay

enum class BubbleQuickAction {
    OPEN_APP,
    QUESTS,
    ALARMS,
    HIDE,
    STOP,
}

sealed interface BubbleActionResult {
    data class Open(val route: String) : BubbleActionResult

    data object Hide : BubbleActionResult

    data object Stop : BubbleActionResult
}

/**
 * Tap and quick actions never touch the coin ledger. A greeting is local copy only.
 */
object BubbleQuickActions {
    val order: List<BubbleQuickAction> = BubbleQuickAction.entries

    fun perform(action: BubbleQuickAction): BubbleActionResult = when (action) {
        BubbleQuickAction.OPEN_APP -> BubbleActionResult.Open(BubbleRoutes.HOME)
        BubbleQuickAction.QUESTS -> BubbleActionResult.Open(BubbleRoutes.QUESTS)
        BubbleQuickAction.ALARMS -> BubbleActionResult.Open(BubbleRoutes.ALARMS)
        BubbleQuickAction.HIDE -> BubbleActionResult.Hide
        BubbleQuickAction.STOP -> BubbleActionResult.Stop
    }
}
