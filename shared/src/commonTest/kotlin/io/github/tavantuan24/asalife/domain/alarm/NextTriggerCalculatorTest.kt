package io.github.tavantuan24.asalife.domain.alarm

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.hours
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.LocalTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.plus
import kotlinx.datetime.toInstant
import kotlinx.datetime.toLocalDateTime

class NextTriggerCalculatorTest {
    private val utc = TimeZone.UTC

    @Test
    fun oneShot_laterToday_andAfterTheHourHasPassed() {
        val today = LocalDate(2026, 6, 15)
        val morning = at(today, 6, 0, utc)
        val later = NextTriggerCalculator.nextTrigger(7, 30, 0, true, morning, utc)
        assertEquals(at(today, 7, 30, utc), later)
        val evening = at(today, 8, 0, utc)
        val tomorrow = NextTriggerCalculator.nextTrigger(7, 30, 0, true, evening, utc)
        assertEquals(at(today.plus(1, DateTimeUnit.DAY), 7, 30, utc), tomorrow)
    }

    @Test
    fun repeat_skipsUnselectedDays_andWrapsTheWeek() {
        val monday = LocalDate(2026, 6, 15)
        assertEquals(DayOfWeek.MONDAY, monday.dayOfWeek)
        val wednesdayMorning = at(monday.plus(2, DateTimeUnit.DAY), 6, 0, utc)
        val nextMonday = NextTriggerCalculator.nextTrigger(7, 0, WeekdayMask.MONDAY, true, wednesdayMorning, utc)
        assertEquals(at(monday.plus(7, DateTimeUnit.DAY), 7, 0, utc), nextMonday)
        val sundayNight = at(monday.plus(6, DateTimeUnit.DAY), 23, 0, utc)
        val wrapped = NextTriggerCalculator.nextTrigger(7, 0, WeekdayMask.MONDAY, true, sundayNight, utc)
        assertEquals(at(monday.plus(7, DateTimeUnit.DAY), 7, 0, utc), wrapped)
    }

    @Test
    fun midnight_isTheNextCivilDay() {
        val today = LocalDate(2026, 6, 15)
        val late = at(today, 23, 15, utc)
        val next = NextTriggerCalculator.nextTrigger(0, 0, WeekdayMask.MONDAY or WeekdayMask.TUESDAY, true, late, utc)
        val tomorrow = today.plus(1, DateTimeUnit.DAY)
        assertEquals(DayOfWeek.TUESDAY, tomorrow.dayOfWeek)
        assertEquals(at(tomorrow, 0, 0, utc), next)
    }

    @Test
    fun disabledOrInvalid_hasNoTrigger_andExactNowMovesToTomorrow() {
        val now = at(LocalDate(2026, 6, 15), 7, 0, utc)
        assertNull(NextTriggerCalculator.nextTrigger(7, 0, 0, false, now, utc))
        assertEquals(at(LocalDate(2026, 6, 16), 7, 0, utc), NextTriggerCalculator.nextTrigger(7, 0, 0, true, now, utc))
        assertNull(NextTriggerCalculator.nextTrigger(24, 0, 0, true, now, utc))
    }

    @Test
    fun springGap_movesToTheNextValidInstant() {
        val zone = TimeZone.of("America/Los_Angeles")
        val now = at(LocalDate(2026, 3, 8), 1, 0, zone)
        val trigger = NextTriggerCalculator.nextTrigger(2, 30, 0, true, now, zone)
        val local = trigger!!.toLocalDateTime(zone)
        assertEquals(LocalDate(2026, 3, 8), local.date)
        assertEquals(3, local.hour)
        assertEquals(0, local.minute)
        assertEquals(0, local.second)
    }

    @Test
    fun fallOverlap_usesTheEarlierInstant() {
        val zone = TimeZone.of("America/Los_Angeles")
        val now = at(LocalDate(2026, 11, 1), 0, 30, zone)
        val trigger = NextTriggerCalculator.nextTrigger(1, 30, 0, true, now, zone)!!
        val local = trigger.toLocalDateTime(zone)
        assertEquals(1, local.hour)
        assertEquals(30, local.minute)
        val oneHourLater = (trigger + 1.hours).toLocalDateTime(zone)
        assertEquals(1, oneHourLater.hour)
        assertEquals(30, oneHourLater.minute)
        assertTrue(trigger < trigger + 1.hours)
    }

    @Test
    fun saigon_hasNoDstShift() {
        val zone = TimeZone.of("Asia/Saigon")
        val now = at(LocalDate(2026, 3, 8), 1, 0, zone)
        val trigger = NextTriggerCalculator.nextTrigger(2, 30, 0, true, now, zone)!!
        val local = trigger.toLocalDateTime(zone)
        assertEquals(2, local.hour)
        assertEquals(30, local.minute)
        assertEquals(LocalDate(2026, 3, 8), local.date)
    }

    private fun at(date: LocalDate, hour: Int, minute: Int, zone: TimeZone) =
        LocalDateTime(date, LocalTime(hour, minute)).toInstant(zone)
}
