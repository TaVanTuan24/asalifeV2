package io.github.tavantuan24.asalife.domain.alarm

import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant
import kotlinx.datetime.LocalDate

enum class AlarmRewardDenial {
    NOT_DISMISSED,
    TIMED_OUT,
    TOO_MANY_SNOOZES,
    TOO_CLOSE_TO_TRIGGER,
    NOT_SYSTEM_TRIGGERED,
    MISSED,
    ALREADY_CLAIMED,
    SNOOZE,
}

object AlarmRewardPolicy {
    val minimumLead = 5.minutes
    const val WAKE_QUEST_ID = "wake"

    fun claimKey(localDate: LocalDate): String = "alarm:$localDate"

    /**
     * A null result means the dismiss may pay the wake quest.
     * Snooze never pays. More than 3 snoozes, a timeout, a missed alarm,
     * a manual open, or an edit inside the 5 minute lead all refuse the reward.
     * Exactly 5 minutes of lead is allowed.
     */
    fun decide(
        phase: AlarmPhase,
        dismissedFrom: AlarmPhase,
        snoozeCount: Int,
        createdOrEditedAt: Instant,
        scheduledAt: Instant,
        systemTriggered: Boolean,
        alreadyClaimed: Boolean,
        missed: Boolean,
        requestingSnoozeReward: Boolean,
    ): AlarmRewardDenial? {
        if (requestingSnoozeReward) return AlarmRewardDenial.SNOOZE
        if (missed) return AlarmRewardDenial.MISSED
        if (alreadyClaimed) return AlarmRewardDenial.ALREADY_CLAIMED
        if (phase == AlarmPhase.TIMED_OUT) return AlarmRewardDenial.TIMED_OUT
        if (phase != AlarmPhase.DISMISSED || dismissedFrom != AlarmPhase.RINGING) {
            return AlarmRewardDenial.NOT_DISMISSED
        }
        if (snoozeCount > AlarmSessionStateMachine.MAX_SNOOZES) return AlarmRewardDenial.TOO_MANY_SNOOZES
        if (!systemTriggered) return AlarmRewardDenial.NOT_SYSTEM_TRIGGERED
        if (scheduledAt - createdOrEditedAt < minimumLead) return AlarmRewardDenial.TOO_CLOSE_TO_TRIGGER
        return null
    }
}
