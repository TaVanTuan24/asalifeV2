package io.github.tavantuan24.asalife.feature.home

import io.github.tavantuan24.asalife.art.AsaAnimationState
import io.github.tavantuan24.asalife.art.AsaAnimationStateMachine
import io.github.tavantuan24.asalife.art.AsaEvent
import io.github.tavantuan24.asalife.art.AsaReactionPhase
import io.github.tavantuan24.asalife.domain.time.TimeEnvironment
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.isActive
import kotlinx.coroutines.yield
import kotlinx.coroutines.selects.select

enum class AsaSurface {
    HOME,
    INVENTORY,
}

data class AsaPresentationState(
    val animation: AsaAnimationState,
    val bubbleLine: DialogueLineId?,
)

class AsaInteractionController(
    private val time: TimeEnvironment,
) {
    private val machine = AsaAnimationStateMachine(time)
    private val dialogue = LocalAsaDialogue()
    private val _state = MutableStateFlow(AsaPresentationState(machine.initial(), null))
    val state: StateFlow<AsaPresentationState> = _state.asStateFlow()

    private val nudges = MutableStateFlow(0)
    private val sessions = mutableMapOf<AsaSurface, Long>()
    private var nextSession = 0L
    private var pending: PendingReaction? = null
    private var lastQuestId: String? = null
    private var lastPurchaseId: String? = null
    private var lastConsumeId: String? = null

    /** [withLine] false: Asa reacts without a bubble (Live2D on Home plays a motion instead). */
    fun onTap(withLine: Boolean = true) {
        if (!machine.accepts(_state.value.animation, AsaEvent.Tap)) return
        val line = if (withLine) dialogue.next(DialogueKind.TAP) else null
        publish(machine.reduce(_state.value.animation, AsaEvent.Tap), line)
        poke()
    }

    fun onQuestAwarded(transactionId: String) {
        if (transactionId == lastQuestId) return
        lastQuestId = transactionId
        offer(AsaEvent.QuestCompleted, DialogueKind.QUEST)
    }

    fun onPurchased(transactionId: String) {
        if (transactionId == lastPurchaseId) return
        lastPurchaseId = transactionId
        offer(AsaEvent.Purchased, DialogueKind.PURCHASE)
    }

    fun onConsumed(operationId: String, assetKey: String) {
        if (operationId == lastConsumeId) return
        lastConsumeId = operationId
        offer(AsaEvent.FoodConsumed(assetKey), DialogueKind.EAT)
    }

    suspend fun runVisible(owner: AsaSurface, timeChanges: Flow<Unit>) {
        val token = ++nextSession
        val wasEmpty = sessions.isEmpty()
        sessions[owner] = token
        if (wasEmpty) {
            val queued = pending
            pending = null
            if (queued == null) {
                publish(machine.reduce(_state.value.animation, AsaEvent.Resumed), null)
            } else {
                apply(queued.event, queued.kind)
            }
        }
        try {
            while (currentCoroutineContext().isActive && sessions[owner] == token) {
                awaitDeadline(timeChanges)
                yield()
            }
        } finally {
            if (sessions[owner] == token) {
                sessions.remove(owner)
                if (sessions.isEmpty()) {
                    publish(machine.reduce(_state.value.animation, AsaEvent.Resumed), null)
                }
            }
        }
    }

    private fun offer(event: AsaEvent, kind: DialogueKind) {
        if (!machine.accepts(_state.value.animation, event) && sessions.isNotEmpty()) return
        if (sessions.isEmpty()) {
            pending = PendingReaction(event, kind)
            return
        }
        apply(event, kind)
    }

    private fun apply(event: AsaEvent, kind: DialogueKind) {
        val current = _state.value.animation
        if (!machine.accepts(current, event)) return
        val line = dialogue.next(kind)
        publish(machine.reduce(current, event), line)
        poke()
    }

    private suspend fun awaitDeadline(timeChanges: Flow<Unit>) {
        val before = _state.value.animation
        val deadline = before.nextWakeAt
        val now = time.snapshot().instant
        val waitMs = deadline?.let { (it - now).inWholeMilliseconds }
        if (waitMs != null && waitMs <= 0L) {
            val next = machine.reduce(before, AsaEvent.Tick)
            publish(next, _state.value.bubbleLine)
            val wake = next.nextWakeAt
            if (sameSchedule(before, next) || wake == null || wake <= time.snapshot().instant) {
                delay(1_000)
            }
            return
        }
        val wake = awaitSignal(waitMs, timeChanges)
        val latest = _state.value.animation
        val due = latest.nextWakeAt
        val clockNow = time.snapshot().instant
        when (wake) {
            Wake.TIME -> publish(machine.reduce(latest, AsaEvent.ClockChanged), _state.value.bubbleLine)
            Wake.DEADLINE -> {
                if (due != null && clockNow >= due) {
                    publish(machine.reduce(latest, AsaEvent.Tick), _state.value.bubbleLine)
                }
            }
            Wake.NUDGE -> Unit
        }
    }

    private suspend fun awaitSignal(waitMs: Long?, timeChanges: Flow<Unit>): Wake = coroutineScope {
        val seenNudge = nudges.value
        val timeDeferred = async {
            val event = kotlinx.coroutines.CompletableDeferred<Unit>()
            val job = launch {
                timeChanges.collect { event.complete(Unit) }
            }
            event.await()
            job.cancel()
            Wake.TIME
        }
        val nudgeDeferred = async { nudges.first { it != seenNudge }; Wake.NUDGE }
        val delayDeferred = if (waitMs != null && waitMs > 0L) {
            async {
                delay(waitMs)
                Wake.DEADLINE
            }
        } else {
            null
        }
        try {
            select {
                timeDeferred.onAwait { it }
                nudgeDeferred.onAwait { it }
                if (delayDeferred != null) {
                    delayDeferred.onAwait { it }
                }
            }
        } finally {
            timeDeferred.cancel()
            nudgeDeferred.cancel()
            delayDeferred?.cancel()
        }
    }

    private fun publish(animation: AsaAnimationState, line: DialogueLineId?) {
        val bubble = if (animation.phase == AsaReactionPhase.REST) null else line
        _state.value = AsaPresentationState(animation, bubble)
    }

    private fun poke() {
        nudges.value = nudges.value + 1
    }

    private fun sameSchedule(before: AsaAnimationState, next: AsaAnimationState): Boolean =
        before.phase == next.phase &&
            before.expression == next.expression &&
            before.nextWakeAt == next.nextWakeAt &&
            before.eatingAssetKey == next.eatingAssetKey

    private data class PendingReaction(val event: AsaEvent, val kind: DialogueKind)

    private enum class Wake { DEADLINE, TIME, NUDGE }
}
