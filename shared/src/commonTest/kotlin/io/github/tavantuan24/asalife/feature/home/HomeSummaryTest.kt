package io.github.tavantuan24.asalife.feature.home

import io.github.tavantuan24.asalife.domain.alarm.NextTriggerCalculator
import io.github.tavantuan24.asalife.domain.alarm.WeekdayMask
import io.github.tavantuan24.asalife.domain.model.Alarm
import io.github.tavantuan24.asalife.domain.schedule.ScheduleCategory
import io.github.tavantuan24.asalife.domain.schedule.ScheduleInterval
import io.github.tavantuan24.asalife.domain.schedule.ScheduleWeekday
import io.github.tavantuan24.asalife.domain.time.TimeSnapshot
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Instant
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import kotlinx.datetime.toInstant

class HomeSummaryTest {
    private val saigon = TimeZone.of("Asia/Saigon")
    private val tuesdayMorning = snapshot(Instant.parse("2026-11-10T00:00:00Z"), saigon)

    @Test
    fun nextAlarm_ignoresDisabledAndInvalidRows() {
        val alarms = listOf(
            alarm("off", 8, 0, enabled = false),
            alarm("bad-hour", 25, 0),
            alarm("bad-minute", 8, 70),
            alarm("bad-mask", 8, 0, weekdays = 200),
            alarm("ok", 9, 15),
        )
        val next = nextHomeAlarm(alarms, tuesdayMorning)
        assertEquals("ok", next?.alarmId)
        assertEquals(alarms, alarms.toList())
    }

    @Test
    fun nextAlarm_choosesEarliestAndBreaksTiesById() {
        val now = tuesdayMorning
        val alarms = listOf(
            alarm("later", 9, 0),
            alarm("b", 8, 0),
            alarm("a", 8, 0),
            alarm("past", 6, 0),
        )
        val next = nextHomeAlarm(alarms, now)
        assertEquals("a", next?.alarmId)
        assertTrue(next!!.triggerAt > now.instant)
        assertEquals(
            NextTriggerCalculator.nextTrigger(8, 0, 0, true, now.instant, now.zone),
            next.triggerAt,
        )
    }

    @Test
    fun nextAlarm_usesExistingDstAndWeekdayRules() {
        val zone = TimeZone.of("America/Los_Angeles")
        val beforeGap = snapshot(Instant.parse("2026-03-08T09:00:00Z"), zone)
        val gap = alarm("gap", 2, 30, weekdays = WeekdayMask.SUNDAY)
        val chosen = nextHomeAlarm(listOf(gap), beforeGap)
        assertEquals(
            NextTriggerCalculator.nextTrigger(2, 30, WeekdayMask.SUNDAY, true, beforeGap.instant, zone),
            chosen?.triggerAt,
        )
        val wednesdayOnly = alarm("wed", 7, 0, weekdays = WeekdayMask.WEDNESDAY)
        val tuesday = nextHomeAlarm(listOf(wednesdayOnly), tuesdayMorning)
        assertEquals(
            NextTriggerCalculator.nextTrigger(7, 0, WeekdayMask.WEDNESDAY, true, tuesdayMorning.instant, saigon),
            tuesday?.triggerAt,
        )
        assertEquals(LocalDate(2026, 11, 11), tuesday!!.triggerAt.toLocalDateTime(saigon).date)
    }

    @Test
    fun schedule_prefersRunningThenUpcomingToday() {
        val rules = listOf(
            block("later", "Việc sau", 13 * 60, 14 * 60),
            block("study", "Học", 8 * 60 + 30, 11 * 60 + 30),
            block("early", "Sớm", 6 * 60, 7 * 60),
        )
        val upcoming = upcomingHomeSchedule(rules, tuesdayMorning)
        assertEquals("study", upcoming?.intervalId)
        assertFalse(upcoming!!.happeningNow)
        val during = upcomingHomeSchedule(rules, atSaigon(9, 0))
        assertEquals("study", during?.intervalId)
        assertTrue(during!!.happeningNow)
        val tie = listOf(
            block("b", "B", 9 * 60, 12 * 60),
            block("a", "A", 9 * 60, 10 * 60),
        )
        assertEquals("a", upcomingHomeSchedule(tie, atSaigon(9, 30))?.intervalId)
    }

    @Test
    fun schedule_exactStartAndEndHaveDefinedBoundaries() {
        val rule = block("study", "Học", 8 * 60 + 30, 11 * 60 + 30)
        val atStart = upcomingHomeSchedule(listOf(rule), atSaigon(8, 30))
        assertEquals(true, atStart?.happeningNow)
        val atEnd = upcomingHomeSchedule(listOf(rule), atSaigon(11, 30))
        assertNull(atEnd)
        val beforeEnd = upcomingHomeSchedule(listOf(rule), atSaigon(11, 29))
        assertEquals(true, beforeEnd?.happeningNow)
    }

    @Test
    fun schedule_preservesDatedOutsideWindowAndOvernightRows() {
        val dated = ScheduleInterval(
            id = "late",
            title = "Khuya",
            category = ScheduleCategory.REST,
            startMinute = 23 * 60,
            endMinute = 23 * 60 + 30,
            localDate = "2026-11-10",
        )
        assertEquals("late", upcomingHomeSchedule(listOf(dated), atSaigon(22, 0))?.intervalId)
        val overnight = ScheduleInterval(
            id = "night",
            title = "Đêm",
            category = ScheduleCategory.REST,
            weekdaysMask = ScheduleWeekday.MONDAY.bit,
            startMinute = 23 * 60,
            endMinute = 60,
        )
        val tail = upcomingHomeSchedule(listOf(overnight), atSaigon(0, 30))
        assertEquals("night", tail?.intervalId)
        assertEquals(true, tail?.happeningNow)
        assertEquals(0, tail?.startMinute)
        assertEquals(60, tail?.endMinute)
    }

    @Test
    fun schedule_honorsExceptionsAndDoesNotInventTomorrow() {
        val skipped = block("study", "Học", 8 * 60 + 30, 11 * 60 + 30).copy(
            exceptionDates = setOf("2026-11-10"),
        )
        assertNull(upcomingHomeSchedule(listOf(skipped), tuesdayMorning))
        val wednesday = block("wed", "Thứ tư", 8 * 60, 9 * 60).copy(weekdaysMask = ScheduleWeekday.WEDNESDAY.bit)
        assertNull(upcomingHomeSchedule(listOf(wednesday), tuesdayMorning))
        assertEquals("wed", upcomingHomeSchedule(listOf(wednesday), atSaigon(7, 0, LocalDate(2026, 11, 11)))?.intervalId)
    }

    @Test
    fun sameInstant_usesEachActualLocalDay() {
        val instant = Instant.parse("2026-11-10T00:00:00Z")
        val tuesday = block("tue", "Học", 8 * 60 + 30, 11 * 60 + 30)
        val saigonSnap = snapshot(instant, saigon)
        val utcSnap = snapshot(instant, TimeZone.UTC)
        val losAngeles = snapshot(instant, TimeZone.of("America/Los_Angeles"))
        assertEquals(LocalDate(2026, 11, 10), saigonSnap.localDate)
        assertEquals(LocalDate(2026, 11, 10), utcSnap.localDate)
        assertEquals(LocalDate(2026, 11, 9), losAngeles.localDate)
        assertEquals("tue", upcomingHomeSchedule(listOf(tuesday), saigonSnap)?.intervalId)
        assertEquals("tue", upcomingHomeSchedule(listOf(tuesday), utcSnap)?.intervalId)
        assertNull(upcomingHomeSchedule(listOf(tuesday), losAngeles))
        val alarm = alarm("am", 8, 0, weekdays = WeekdayMask.TUESDAY)
        assertEquals(LocalDate(2026, 11, 10), nextHomeAlarm(listOf(alarm), saigonSnap)?.triggerAt?.toLocalDateTime(saigon)?.date)
        assertEquals(LocalDate(2026, 11, 10), nextHomeAlarm(listOf(alarm), losAngeles)?.triggerAt?.toLocalDateTime(TimeZone.of("America/Los_Angeles"))?.date)
    }

    @Test
    fun summaryProjection_neverWritesOrSchedules() {
        val original = alarm("a", 8, 0, enabled = true)
        val before = original.copy()
        val projected = nextHomeAlarm(listOf(original), tuesdayMorning)
        assertEquals(before, original)
        assertNull(original.scheduledTriggerAt)
        assertEquals("a", projected?.alarmId)
        val rule = block("study", "Học", 8 * 60 + 30, 11 * 60 + 30)
        val copy = rule.copy()
        upcomingHomeSchedule(listOf(rule), tuesdayMorning)
        assertEquals(copy, rule)
    }

    private fun snapshot(instant: Instant, zone: TimeZone) =
        TimeSnapshot(instant, zone, instant.toLocalDateTime(zone).date)

    private fun atSaigon(hour: Int, minute: Int, date: LocalDate = LocalDate(2026, 11, 10)): TimeSnapshot {
        val instant = kotlinx.datetime.LocalDateTime(date, kotlinx.datetime.LocalTime(hour, minute)).toInstant(saigon)
        return snapshot(instant, saigon)
    }

    private fun alarm(
        id: String,
        hour: Int,
        minute: Int,
        weekdays: Int = 0,
        enabled: Boolean = true,
    ) = Alarm(
        id = id,
        userId = "wp3-user",
        label = "Báo thức",
        hour = hour,
        minute = minute,
        weekdays = weekdays,
        enabled = enabled,
        speechAssetKey = "voice",
        createdAt = Instant.parse("2026-01-01T00:00:00Z"),
        createdOrEditedAt = Instant.parse("2026-01-01T00:00:00Z"),
        scheduledTriggerAt = null,
    )

    private fun block(id: String, title: String, start: Int, end: Int) = ScheduleInterval(
        id = id,
        title = title,
        category = ScheduleCategory.STUDY,
        weekdaysMask = ScheduleWeekday.TUESDAY.bit,
        startMinute = start,
        endMinute = end,
    )
}
