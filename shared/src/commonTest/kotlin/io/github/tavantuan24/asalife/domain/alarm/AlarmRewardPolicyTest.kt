package io.github.tavantuan24.asalife.domain.alarm

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant
import kotlinx.datetime.LocalDate

class AlarmRewardPolicyTest {
    private val scheduled = Instant.fromEpochMilliseconds(1_700_000_000_000L)

    @Test
    fun dismissWithinThreeSnoozes_pays_andAFourthSnoozeDoesNot() {
        assertNull(decide(snoozeCount = 3, lead = 5.minutes))
        assertEquals(AlarmRewardDenial.TOO_MANY_SNOOZES, decide(snoozeCount = 4, lead = 5.minutes))
        assertEquals(AlarmRewardDenial.SNOOZE, decide(requestingSnoozeReward = true))
        assertEquals(
            AlarmRewardDenial.NOT_DISMISSED,
            decide(phase = AlarmPhase.DISMISSED, dismissedFrom = AlarmPhase.SNOOZED),
        )
        assertNull(decide(dismissedFrom = AlarmPhase.SNOOZED, snoozeCount = 1))
        assertNull(decide(dismissedFrom = AlarmPhase.SNOOZED, snoozeCount = 3))
    }

    @Test
    fun leadTime_allowsExactlyFiveMinutes() {
        assertEquals(AlarmRewardDenial.TOO_CLOSE_TO_TRIGGER, decide(lead = 1.minutes))
        assertEquals(AlarmRewardDenial.TOO_CLOSE_TO_TRIGGER, decide(lead = 5.minutes - 1.minutes))
        assertNull(decide(lead = 5.minutes))
        assertNull(decide(lead = 6.minutes))
    }

    @Test
    fun timeoutMissedManualAndClaimed_doNotPay() {
        assertEquals(AlarmRewardDenial.TIMED_OUT, decide(phase = AlarmPhase.TIMED_OUT))
        assertEquals(AlarmRewardDenial.MISSED, decide(missed = true))
        assertEquals(AlarmRewardDenial.NOT_SYSTEM_TRIGGERED, decide(systemTriggered = false))
        assertEquals(AlarmRewardDenial.ALREADY_CLAIMED, decide(alreadyClaimed = true))
        assertEquals("alarm:2026-06-15", AlarmRewardPolicy.claimKey(LocalDate(2026, 6, 15)))
    }

    private fun decide(
        phase: AlarmPhase = AlarmPhase.DISMISSED,
        dismissedFrom: AlarmPhase = AlarmPhase.RINGING,
        snoozeCount: Int = 0,
        lead: kotlin.time.Duration = 5.minutes,
        systemTriggered: Boolean = true,
        alreadyClaimed: Boolean = false,
        missed: Boolean = false,
        requestingSnoozeReward: Boolean = false,
    ): AlarmRewardDenial? = AlarmRewardPolicy.decide(
        phase = phase,
        dismissedFrom = dismissedFrom,
        snoozeCount = snoozeCount,
        createdOrEditedAt = scheduled - lead,
        scheduledAt = scheduled,
        systemTriggered = systemTriggered,
        alreadyClaimed = alreadyClaimed,
        missed = missed,
        requestingSnoozeReward = requestingSnoozeReward,
    )
}
