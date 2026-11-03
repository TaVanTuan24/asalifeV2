package io.github.tavantuan24.asalife.art

import kotlin.time.Instant

enum class AsaReactionPhase {
    REST,
    TAP_HAPPY,
    TALKING,
    CELEBRATING,
    PURCHASE,
    EATING,
}

data class AsaAnimationState(
    val expression: AsaExpression,
    val phase: AsaReactionPhase,
    val phaseStartedAt: Instant,
    val phaseDeadline: Instant?,
    val reactionAnchor: Instant?,
    val lastInteractionAt: Instant,
    val sampledAt: Instant,
    val eatingAssetKey: String?,
    val nextWakeAt: Instant?,
)

sealed interface AsaEvent {
    data object Tap : AsaEvent
    data object QuestCompleted : AsaEvent
    data object Purchased : AsaEvent
    data class FoodConsumed(val assetKey: String) : AsaEvent
    data object Tick : AsaEvent
    data object Resumed : AsaEvent
    data object ClockChanged : AsaEvent
}
