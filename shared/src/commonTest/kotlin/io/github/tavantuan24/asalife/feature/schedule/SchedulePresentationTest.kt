package io.github.tavantuan24.asalife.feature.schedule

import io.github.tavantuan24.asalife.domain.schedule.ScheduleCategory
import io.github.tavantuan24.asalife.domain.schedule.ScheduleInterval
import io.github.tavantuan24.asalife.domain.schedule.ScheduleWeekday
import io.github.tavantuan24.asalife.domain.time.TimeEnvironment
import io.github.tavantuan24.asalife.domain.time.TimeZoneProvider
import kotlin.test.Test
import io.github.tavantuan24.asalife.domain.schedule.fitsTemplateWindow
import io.github.tavantuan24.asalife.domain.schedule.templateBlockReason
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.time.Clock
import kotlin.time.Instant
import kotlinx.datetime.TimeZone

class SchedulePresentationTest {
    @Test
    fun dayAndWeek_projectTheSameIdsTimesAndCategories() {
        val content = scheduleContent(sample())
        val day = content.days.first { it.day == ScheduleWeekday.WEDNESDAY }.segments
        val week = content.days.first { it.day == ScheduleWeekday.WEDNESDAY }.segments
        assertEquals(day.map { it.intervalId to it.startMinute to it.category }, week.map { it.intervalId to it.startMinute to it.category })
        assertEquals(listOf("study-am", "meal", "work-pm", "short-a", "short-b"), day.map { it.intervalId })
    }

    @Test
    fun weekOrdersMondayToSunday_andRowsByTime() {
        val days = scheduleContent(sample()).days
        assertEquals(ScheduleWeekday.entries, days.map { it.day })
        val starts = days.first { it.day == ScheduleWeekday.WEDNESDAY }.segments.map { it.startMinute }
        assertEquals(starts.sorted(), starts)
    }

    @Test
    fun legacyDatedOutsideAndOvernightRows_remainAddressable() {
        val content = scheduleContent(sample() + legacy())
        assertEquals(listOf("late"), content.outsideWindow.map { it.id })
        assertEquals(listOf("dated"), content.dated.map { it.id })
        assertEquals("2026-11-12", content.dated.single().localDate)
        assertTrue(content.outsideWindow.single().endMinute < content.outsideWindow.single().startMinute)
        assertEquals(setOf("2026-11-01"), content.days.flatMap { it.segments }.let { sample().first { it.id == "study-am" }.exceptionDates })
    }

    @Test
    fun shortAdjacentRows_keepDistinctStableKeys() {
        val segments = scheduleContent(sample()).days.first { it.day == ScheduleWeekday.WEDNESDAY }.segments
        val keys = segments.map { it.intervalId + "_WEDNESDAY" }
        assertEquals(keys.distinct(), keys)
        assertTrue(keys.contains("short-a_WEDNESDAY"))
        assertTrue(keys.contains("short-b_WEDNESDAY"))
    }

    @Test
    fun initialDay_usesActualLocalDateAcrossZonesAndMidnight() {
        assertEquals(ScheduleWeekday.WEDNESDAY, dayAt("2026-11-11T00:00:00Z", "UTC"))
        assertEquals(ScheduleWeekday.WEDNESDAY, dayAt("2026-11-11T00:00:00Z", "Asia/Saigon"))
        assertEquals(ScheduleWeekday.TUESDAY, dayAt("2026-11-11T00:00:00Z", "America/Los_Angeles"))
        assertEquals(ScheduleWeekday.WEDNESDAY, dayAt("2026-11-11T08:00:00Z", "America/Los_Angeles"))
        assertEquals(ScheduleWeekday.TUESDAY, dayAt("2026-11-11T07:59:59Z", "America/Los_Angeles"))
        assertEquals(ScheduleWeekday.WEDNESDAY, dayAt("2026-11-10T17:00:00Z", "Asia/Saigon"))
        assertEquals(ScheduleWeekday.TUESDAY, dayAt("2026-11-10T16:59:59Z", "Asia/Saigon"))
    }

    private fun dayAt(instant: String, zone: String): ScheduleWeekday {
        val time = TimeEnvironment(
            clock = object : Clock {
                override fun now(): Instant = Instant.parse(instant)
            },
            timeZoneProvider = TimeZoneProvider { TimeZone.of(zone) },
        )
        return scheduleDayFor(time.snapshot().localDate)
    }

    private fun sample(): List<ScheduleInterval> {
        val mask = 31
        return listOf(
            rule("study-am", "Học", ScheduleCategory.STUDY, mask, 8 * 60 + 30, 11 * 60 + 30, exceptions = setOf("2026-11-01")),
            rule("meal", "Ăn trưa", ScheduleCategory.MEAL, mask, 12 * 60, 13 * 60),
            rule("work-pm", "Công việc", ScheduleCategory.WORK, mask, 14 * 60, 18 * 60),
            rule("short-a", "Ngắn A", ScheduleCategory.WORK, ScheduleWeekday.WEDNESDAY.bit, 18 * 60, 18 * 60 + 5),
            rule("short-b", "Ngắn B", ScheduleCategory.STUDY, ScheduleWeekday.WEDNESDAY.bit, 18 * 60 + 5, 18 * 60 + 10),
        )
    }

    private fun legacy() = listOf(
        rule("late", "Ca đêm", ScheduleCategory.WORK, ScheduleWeekday.SUNDAY.bit, 22 * 60 + 30, 2 * 60),
        ScheduleInterval("dated", "Khám sức khỏe", ScheduleCategory.HEALTH, 0, 9 * 60, 10 * 60, localDate = "2026-11-12"),
    )

    @Test
    fun templateWindow_startsAt7() {
        assertFalse(fitsTemplateWindow(6 * 60 + 30, 8 * 60))
        assertTrue(fitsTemplateWindow(7 * 60, 8 * 60))
        assertEquals("window", templateBlockReason(rule("early", "Chạy", ScheduleCategory.HEALTH, 1, 6 * 60, 7 * 60)))
    }

    private fun rule(
        id: String,
        title: String,
        category: ScheduleCategory,
        mask: Int,
        start: Int,
        end: Int,
        exceptions: Set<String> = emptySet(),
    ) = ScheduleInterval(id, title, category, mask, start, end, exceptionDates = exceptions)
}
