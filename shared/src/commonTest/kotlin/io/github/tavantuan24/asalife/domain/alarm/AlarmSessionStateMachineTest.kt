package io.github.tavantuan24.asalife.domain.alarm

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant

class AlarmSessionStateMachineTest {
    private val start = Instant.fromEpochMilliseconds(1_700_000_000_000L)
    private val scheduled = start + 5.minutes

    @Test
    fun snooze_stopsAtThree_andTimeoutNeedsTenMinutes() {
        var session = AlarmSessionStateMachine.start(
            alarmId = "a",
            userId = "u",
            scheduledAt = scheduled,
            ringStartedAt = start,
            systemTriggered = true,
            createdOrEditedAt = start - 10.minutes,
        )
        assertEquals(AlarmPhase.RINGING, session.phase)
        assertTrue(AlarmSessionStateMachine.canSnooze(session))
        repeat(3) { index ->
            val moved = assertIs<AlarmTransition.Moved>(AlarmSessionStateMachine.snooze(session, start))
            session = moved.session
            assertEquals(index + 1, session.snoozeCount)
            assertEquals(AlarmPhase.SNOOZED, session.phase)
            val resumed = assertIs<AlarmTransition.Moved>(
                AlarmSessionStateMachine.resumeFromSnooze(session, session.snoozeUntil!!),
            )
            session = resumed.session
            assertEquals(AlarmPhase.RINGING, session.phase)
        }
        assertFalse(AlarmSessionStateMachine.canSnooze(session))
        val fourth = AlarmSessionStateMachine.snooze(session, start)
        assertIs<AlarmTransition.Rejected>(fourth)
        val early = AlarmSessionStateMachine.timeout(session, session.ringStartedAt + 10.minutes - 1.minutes)
        assertIs<AlarmTransition.Rejected>(early)
        val timedOut = assertIs<AlarmTransition.Moved>(
            AlarmSessionStateMachine.timeout(session, session.ringStartedAt + 10.minutes),
        )
        assertEquals(AlarmPhase.TIMED_OUT, timedOut.session.phase)
    }

    @Test
    fun dismiss_fromRingingOrSnoozed_andRejectsASecondDismiss() {
        val ringing = fresh()
        val dismissed = assertIs<AlarmTransition.Moved>(AlarmSessionStateMachine.dismiss(ringing))
        assertEquals(AlarmPhase.DISMISSED, dismissed.session.phase)
        assertIs<AlarmTransition.Rejected>(AlarmSessionStateMachine.dismiss(dismissed.session))
        val snoozed = assertIs<AlarmTransition.Moved>(AlarmSessionStateMachine.snooze(fresh(), start)).session
        val fromSnooze = assertIs<AlarmTransition.Moved>(AlarmSessionStateMachine.dismiss(snoozed))
        assertEquals(AlarmPhase.DISMISSED, fromSnooze.session.phase)
        assertIs<AlarmTransition.Rejected>(AlarmSessionStateMachine.timeout(snoozed, start + 10.minutes))
        assertIs<AlarmTransition.Rejected>(AlarmSessionStateMachine.resumeFromSnooze(snoozed, start))
    }

    private fun fresh() = AlarmSessionStateMachine.start(
        alarmId = "a",
        userId = "u",
        scheduledAt = scheduled,
        ringStartedAt = start,
        systemTriggered = true,
        createdOrEditedAt = start - 10.minutes,
    )
}
