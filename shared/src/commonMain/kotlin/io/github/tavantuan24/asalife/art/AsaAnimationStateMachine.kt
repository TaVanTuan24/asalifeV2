package io.github.tavantuan24.asalife.art

import io.github.tavantuan24.asalife.domain.time.TimeEnvironment
import io.github.tavantuan24.asalife.domain.time.TimeSnapshot
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Instant
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.LocalTime
import kotlinx.datetime.plus
import kotlinx.datetime.toInstant
import kotlinx.datetime.toLocalDateTime

class AsaAnimationStateMachine(
    private val time: TimeEnvironment,
) {
    fun initial(): AsaAnimationState = restNow(time.snapshot())

    fun accepts(state: AsaAnimationState, event: AsaEvent): Boolean = when (event) {
        AsaEvent.Tap -> rank(state.phase) <= RANK_TAP
        AsaEvent.Purchased -> rank(state.phase) <= RANK_PURCHASE
        AsaEvent.QuestCompleted -> rank(state.phase) <= RANK_QUEST
        is AsaEvent.FoodConsumed -> true
        AsaEvent.Tick, AsaEvent.Resumed, AsaEvent.ClockChanged -> false
    }

    fun reduce(state: AsaAnimationState, event: AsaEvent): AsaAnimationState {
        val snapshot = time.snapshot()
        if (event is AsaEvent.Resumed) {
            return restNow(snapshot)
        }
        val base = if (snapshot.instant < state.sampledAt) restNow(snapshot) else state
        if (isReaction(event) && !accepts(base, event)) {
            return if (base === state) state else base
        }
        return when (event) {
            AsaEvent.Tap -> begin(snapshot, AsaExpression.HAPPY, AsaReactionPhase.TAP_HAPPY, TAP_HAPPY_MS, null)
            AsaEvent.QuestCompleted -> begin(snapshot, AsaExpression.CELEBRATING, AsaReactionPhase.CELEBRATING, QUEST_MS, null)
            AsaEvent.Purchased -> begin(snapshot, AsaExpression.HAPPY, AsaReactionPhase.PURCHASE, PURCHASE_MS, null)
            is AsaEvent.FoodConsumed -> begin(snapshot, AsaExpression.HAPPY, AsaReactionPhase.EATING, EAT_MS, event.assetKey)
            AsaEvent.Tick, AsaEvent.ClockChanged -> settle(base, snapshot)
            AsaEvent.Resumed -> restNow(snapshot)
        }
    }

    private fun begin(
        snapshot: TimeSnapshot,
        expression: AsaExpression,
        phase: AsaReactionPhase,
        durationMs: Long,
        eatingAssetKey: String?,
    ): AsaAnimationState {
        val start = snapshot.instant
        val deadline = start + durationMs.milliseconds
        return AsaAnimationState(
            expression = expression,
            phase = phase,
            phaseStartedAt = start,
            phaseDeadline = deadline,
            reactionAnchor = start,
            lastInteractionAt = start,
            sampledAt = start,
            eatingAssetKey = eatingAssetKey,
            nextWakeAt = deadline,
        )
    }

    private fun settle(state: AsaAnimationState, snapshot: TimeSnapshot): AsaAnimationState {
        if (state.phase == AsaReactionPhase.REST) {
            return recomputeRest(state, snapshot)
        }
        var current = state
        while (current.phase != AsaReactionPhase.REST) {
            val deadline = current.phaseDeadline ?: return current.copy(sampledAt = snapshot.instant)
            if (snapshot.instant < deadline) {
                return current.copy(sampledAt = snapshot.instant, nextWakeAt = deadline)
            }
            current = advanceOne(current, snapshot)
        }
        return current
    }

    private fun advanceOne(state: AsaAnimationState, snapshot: TimeSnapshot): AsaAnimationState {
        val anchor = state.reactionAnchor ?: state.phaseStartedAt
        return when (state.phase) {
            AsaReactionPhase.TAP_HAPPY -> {
                val end = anchor + TAP_TOTAL_MS.milliseconds
                if (snapshot.instant >= end) {
                    enterRest(state, snapshot, end)
                } else {
                    state.copy(
                        expression = AsaExpression.TALKING,
                        phase = AsaReactionPhase.TALKING,
                        phaseStartedAt = anchor + TAP_HAPPY_MS.milliseconds,
                        phaseDeadline = end,
                        sampledAt = snapshot.instant,
                        nextWakeAt = end,
                        eatingAssetKey = null,
                    )
                }
            }
            AsaReactionPhase.TALKING,
            AsaReactionPhase.CELEBRATING,
            AsaReactionPhase.PURCHASE,
            AsaReactionPhase.EATING,
            -> enterRest(state, snapshot, state.phaseDeadline ?: snapshot.instant)
            AsaReactionPhase.REST -> recomputeRest(state, snapshot)
        }
    }

    private fun enterRest(
        previous: AsaAnimationState,
        snapshot: TimeSnapshot,
        restEnteredAt: Instant,
    ): AsaAnimationState {
        val interim = previous.copy(
            phase = AsaReactionPhase.REST,
            reactionAnchor = null,
            eatingAssetKey = null,
            lastInteractionAt = restEnteredAt,
            sampledAt = snapshot.instant,
        )
        return recomputeRest(interim, snapshot)
    }

    private fun restNow(snapshot: TimeSnapshot): AsaAnimationState {
        val blank = AsaAnimationState(
            expression = AsaExpression.IDLE,
            phase = AsaReactionPhase.REST,
            phaseStartedAt = snapshot.instant,
            phaseDeadline = null,
            reactionAnchor = null,
            lastInteractionAt = snapshot.instant,
            sampledAt = snapshot.instant,
            eatingAssetKey = null,
            nextWakeAt = null,
        )
        return recomputeRest(blank, snapshot)
    }

    private fun recomputeRest(state: AsaAnimationState, snapshot: TimeSnapshot): AsaAnimationState {
        val local = snapshot.instant.toLocalDateTime(snapshot.zone)
        val daytime = local.hour in DAY_START until NIGHT_START
        val idleAt = state.lastInteractionAt + IDLE_MS.milliseconds
        val idleDue = daytime && snapshot.instant >= idleAt
        val expression = when {
            !daytime -> AsaExpression.SLEEPY
            idleDue -> AsaExpression.SLEEPY
            else -> AsaExpression.IDLE
        }
        val boundary = nextRestBoundary(snapshot)
        val nextWake = if (expression == AsaExpression.IDLE) minInstant(idleAt, boundary) else boundary
        return state.copy(
            expression = expression,
            phase = AsaReactionPhase.REST,
            phaseStartedAt = if (state.expression == expression && state.phase == AsaReactionPhase.REST) {
                state.phaseStartedAt
            } else {
                snapshot.instant
            },
            phaseDeadline = nextWake,
            reactionAnchor = null,
            sampledAt = snapshot.instant,
            eatingAssetKey = null,
            nextWakeAt = nextWake,
        )
    }

    private fun nextRestBoundary(snapshot: TimeSnapshot): Instant {
        val local = snapshot.instant.toLocalDateTime(snapshot.zone)
        val six = LocalTime(DAY_START, 0)
        val twentyTwo = LocalTime(NIGHT_START, 0)
        val target = when {
            local.hour < DAY_START -> LocalDateTime(local.date, six)
            local.hour < NIGHT_START -> LocalDateTime(local.date, twentyTwo)
            else -> LocalDateTime(local.date.plus(1, DateTimeUnit.DAY), six)
        }
        return target.toInstant(snapshot.zone)
    }

    private fun minInstant(first: Instant, second: Instant): Instant = if (first <= second) first else second

    private fun isReaction(event: AsaEvent): Boolean = when (event) {
        AsaEvent.Tap, AsaEvent.QuestCompleted, AsaEvent.Purchased, is AsaEvent.FoodConsumed -> true
        else -> false
    }

    private fun rank(phase: AsaReactionPhase): Int = when (phase) {
        AsaReactionPhase.REST -> RANK_REST
        AsaReactionPhase.TAP_HAPPY, AsaReactionPhase.TALKING -> RANK_TAP
        AsaReactionPhase.PURCHASE -> RANK_PURCHASE
        AsaReactionPhase.CELEBRATING -> RANK_QUEST
        AsaReactionPhase.EATING -> RANK_EAT
    }

    companion object {
        const val TAP_HAPPY_MS = 180L
        const val TAP_TOTAL_MS = 3_180L
        const val QUEST_MS = 2_000L
        const val PURCHASE_MS = 1_500L
        const val EAT_MS = 1_800L
        const val IDLE_MS = 60_000L
        const val DAY_START = 6
        const val NIGHT_START = 22
        private const val RANK_REST = 0
        private const val RANK_TAP = 1
        private const val RANK_PURCHASE = 2
        private const val RANK_QUEST = 3
        private const val RANK_EAT = 4
    }
}
