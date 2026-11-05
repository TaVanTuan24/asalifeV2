package io.github.tavantuan24.asalife.domain.alarm

import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant

enum class AlarmPhase {
    RINGING,
    SNOOZED,
    DISMISSED,
    TIMED_OUT,
}

data class AlarmSession(
    val sessionId: String,
    val alarmId: String,
    val userId: String,
    val scheduledAt: Instant,
    val phase: AlarmPhase,
    val snoozeCount: Int,
    val ringStartedAt: Instant,
    val snoozeUntil: Instant?,
    val systemTriggered: Boolean,
    val createdOrEditedAt: Instant,
    val rewardClaimed: Boolean,
)

sealed interface AlarmTransition {
    data class Moved(val session: AlarmSession) : AlarmTransition

    data class Rejected(val reason: String) : AlarmTransition
}

object AlarmSessionStateMachine {
    const val MAX_SNOOZES = 3
    const val SNOOZE_MINUTES = 5
    const val RING_TIMEOUT_MINUTES = 10

    fun sessionId(alarmId: String, scheduledAt: Instant): String =
        "$alarmId:${scheduledAt.toEpochMilliseconds()}"

    fun start(
        alarmId: String,
        userId: String,
        scheduledAt: Instant,
        ringStartedAt: Instant,
        systemTriggered: Boolean,
        createdOrEditedAt: Instant,
    ): AlarmSession = AlarmSession(
        sessionId = sessionId(alarmId, scheduledAt),
        alarmId = alarmId,
        userId = userId,
        scheduledAt = scheduledAt,
        phase = AlarmPhase.RINGING,
        snoozeCount = 0,
        ringStartedAt = ringStartedAt,
        snoozeUntil = null,
        systemTriggered = systemTriggered,
        createdOrEditedAt = createdOrEditedAt,
        rewardClaimed = false,
    )

    fun snooze(session: AlarmSession, now: Instant): AlarmTransition {
        if (session.phase != AlarmPhase.RINGING) {
            return AlarmTransition.Rejected("not ringing")
        }
        if (session.snoozeCount >= MAX_SNOOZES) {
            return AlarmTransition.Rejected("snooze limit")
        }
        return AlarmTransition.Moved(
            session.copy(
                phase = AlarmPhase.SNOOZED,
                snoozeCount = session.snoozeCount + 1,
                snoozeUntil = now + SNOOZE_MINUTES.minutes,
            ),
        )
    }

    fun resumeFromSnooze(session: AlarmSession, now: Instant): AlarmTransition {
        if (session.phase != AlarmPhase.SNOOZED) return AlarmTransition.Rejected("not snoozed")
        val until = session.snoozeUntil ?: return AlarmTransition.Rejected("no snooze deadline")
        if (now < until) return AlarmTransition.Rejected("snooze still waiting")
        return AlarmTransition.Moved(
            session.copy(phase = AlarmPhase.RINGING, ringStartedAt = now, snoozeUntil = null),
        )
    }

    fun dismiss(session: AlarmSession): AlarmTransition {
        if (session.phase != AlarmPhase.RINGING && session.phase != AlarmPhase.SNOOZED) {
            return AlarmTransition.Rejected("already finished")
        }
        return AlarmTransition.Moved(session.copy(phase = AlarmPhase.DISMISSED, snoozeUntil = null))
    }

    fun timeout(session: AlarmSession, now: Instant): AlarmTransition {
        if (session.phase != AlarmPhase.RINGING) return AlarmTransition.Rejected("not ringing")
        val deadline = session.ringStartedAt + RING_TIMEOUT_MINUTES.minutes
        if (now < deadline) return AlarmTransition.Rejected("still ringing")
        return AlarmTransition.Moved(session.copy(phase = AlarmPhase.TIMED_OUT, snoozeUntil = null))
    }

    fun canSnooze(session: AlarmSession): Boolean =
        session.phase == AlarmPhase.RINGING && session.snoozeCount < MAX_SNOOZES
}
