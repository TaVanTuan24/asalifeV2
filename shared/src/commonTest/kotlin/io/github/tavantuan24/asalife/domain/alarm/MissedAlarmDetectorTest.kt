package io.github.tavantuan24.asalife.domain.alarm

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.hours
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.LocalTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toInstant

class MissedAlarmDetectorTest {
    private val zone = TimeZone.UTC
    private val armed = LocalDateTime(LocalDate(2026, 6, 15), LocalTime(7, 0)).toInstant(zone)

    @Test
    fun poweredOffPastAOneShot_reportsOnce_andASessionOrNoticeSuppressesIt() {
        val later = armed + 2.hours
        val missed = MissedAlarmDetector.missed(
            alarmId = "a",
            hour = 7,
            minute = 0,
            weekdays = 0,
            enabled = true,
            armedAt = armed,
            now = later,
            zone = zone,
            sessions = emptySet(),
            alreadyNotified = emptySet(),
        )
        assertEquals(listOf(armed), missed.map { it.scheduledAt })
        val sessionId = AlarmSessionStateMachine.sessionId("a", armed)
        assertTrue(
            MissedAlarmDetector.missed("a", 7, 0, 0, true, armed, later, zone, setOf(sessionId), emptySet()).isEmpty(),
        )
        assertTrue(
            MissedAlarmDetector.missed("a", 7, 0, 0, true, armed, later, zone, emptySet(), setOf(sessionId)).isEmpty(),
        )
        assertTrue(MissedAlarmDetector.missed("a", 7, 0, 0, true, armed, armed - 1.hours, zone, emptySet(), emptySet()).isEmpty())
        assertTrue(MissedAlarmDetector.missed("a", 7, 0, 0, false, armed, later, zone, emptySet(), emptySet()).isEmpty())
        assertTrue(MissedAlarmDetector.missed("a", 7, 0, 0, true, null, later, zone, emptySet(), emptySet()).isEmpty())
    }

    @Test
    fun repeatingAlarm_walksMissedDays_withoutACatchUpSession() {
        val now = armed + 2.days + 1.hours
        val missed = MissedAlarmDetector.missed(
            alarmId = "daily",
            hour = 7,
            minute = 0,
            weekdays = 127,
            enabled = true,
            armedAt = armed,
            now = now,
            zone = zone,
            sessions = emptySet(),
            alreadyNotified = emptySet(),
        )
        assertEquals(3, missed.size)
        assertTrue(missed.all { it.alarmId == "daily" })
        val notified = missed.map { AlarmSessionStateMachine.sessionId(it.alarmId, it.scheduledAt) }.toSet()
        val again = MissedAlarmDetector.missed(
            "daily", 7, 0, 127, true, armed, now, zone, emptySet(), notified,
        )
        assertTrue(again.isEmpty())
    }
}
