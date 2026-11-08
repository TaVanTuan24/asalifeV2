package io.github.tavantuan24.asalife.domain.schedule

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.plus

class ScheduleMathTest {
    @Test
    fun lunchSplit_dropsTheSpanningWorkBlock() {
        val work = interval("work", ScheduleCategory.WORK, mask = WEEKDAYS, start = minute(8, 30), end = minute(18, 0))
        val lunch = interval("lunch", ScheduleCategory.MEAL, mask = WEEKDAYS, start = minute(12, 45), end = minute(14, 0))
        val split = splitWorkAroundMeals(listOf(work, lunch))
        assertEquals(listOf("08:30-12:45", "12:45-14:00", "14:00-18:00"), split.map { "${formatMinute(it.startMinute)}-${formatMinute(it.endMinute)}" })
        assertEquals(listOf(ScheduleCategory.WORK, ScheduleCategory.MEAL, ScheduleCategory.WORK), split.map { it.category })
        assertFalse(split.any { formatMinute(it.endMinute) == "14:30" || formatMinute(it.endMinute) == "14:45" })
        assertEquals(split, splitWorkAroundMeals(split))
    }

    @Test
    fun touchingEndpoints_areNotConflicts_andOverlapIsReported() {
        val morning = interval("a", ScheduleCategory.WORK, mask = WEEKDAYS, start = minute(8, 30), end = minute(12, 45))
        val lunch = interval("b", ScheduleCategory.MEAL, mask = WEEKDAYS, start = minute(12, 45), end = minute(14, 0))
        assertTrue(conflictingIds(listOf(morning), listOf(lunch)).isEmpty())
        val spanning = interval("c", ScheduleCategory.WORK, mask = WEEKDAYS, start = minute(8, 30), end = minute(18, 0))
        assertEquals(setOf("a"), conflictingIds(listOf(morning), listOf(spanning)))
    }

    @Test
    fun overnightSunday_isVisibleMondayMorning_andAnExceptionRemovesBoth() {
        val rule = interval(
            id = "night",
            category = ScheduleCategory.REST,
            mask = ScheduleWeekday.SUNDAY.bit,
            start = minute(22, 0),
            end = minute(2, 0),
        )
        val sunday = LocalDate(2026, 1, 4)
        val monday = LocalDate(2026, 1, 5)
        assertEquals(listOf(22 * 60 to 24 * 60), segmentsOn(sunday, listOf(rule)).map { it.startMinute to it.endMinute })
        assertEquals(listOf(0 to 2 * 60), segmentsOn(monday, listOf(rule)).map { it.startMinute to it.endMinute })
        val skipped = rule.copy(exceptionDates = setOf(sunday.toString()))
        assertTrue(segmentsOn(sunday, listOf(skipped)).isEmpty())
        assertTrue(segmentsOn(monday, listOf(skipped)).isEmpty())
    }

    @Test
    fun templateGrid_keepsOutsideAndDatedRulesOffTheWeek() {
        val monday = ScheduleWeekday.MONDAY
        val weekly = interval("work", ScheduleCategory.WORK, mask = monday.bit, start = minute(8, 30), end = minute(12, 0))
        val outside = interval("late", ScheduleCategory.REST, mask = monday.bit, start = minute(22, 0), end = minute(23, 0))
        val dated = interval("once", ScheduleCategory.STUDY, mask = 0, start = minute(9, 0), end = minute(10, 0), date = "2026-01-06")
        val shown = templateSegments(monday, listOf(weekly, outside, dated))
        assertEquals(listOf("work"), shown.map { it.intervalId })
        assertNull(templateBlockReason(weekly))
        assertEquals("window", templateBlockReason(outside))
        assertEquals("dated", templateBlockReason(dated))
        assertTrue(isFixedWeeklyTemplate(weekly))
        assertFalse(isFixedWeeklyTemplate(outside))
        assertFalse(isFixedWeeklyTemplate(dated))
    }

    @Test
    fun oneOffDate_doesNotRepeat_andFullDayMinutesStayAddressable() {
        val once = interval("once", ScheduleCategory.STUDY, mask = 0, start = minute(0, 15), end = minute(23, 45), date = "2026-01-06")
        val tuesday = LocalDate(2026, 1, 6)
        assertEquals(1, segmentsOn(tuesday, listOf(once)).size)
        assertTrue(segmentsOn(tuesday.plusOne(), listOf(once)).isEmpty())
        assertEquals(15, segmentsOn(tuesday, listOf(once)).single().startMinute)
        assertTrue(segmentsOn(tuesday, listOf(once)).single().endMinute > 23 * 60)
        assertNull(validateInterval(once))
        assertEquals("time", validateInterval(once.copy(endMinute = once.startMinute)))
    }

    private fun LocalDate.plusOne() = this.plus(1, DateTimeUnit.DAY)

    private fun minute(hour: Int, mins: Int) = hour * 60 + mins

    private fun interval(
        id: String,
        category: ScheduleCategory,
        mask: Int,
        start: Int,
        end: Int,
        date: String? = null,
    ) = ScheduleInterval(id = id, title = id, category = category, weekdaysMask = mask, startMinute = start, endMinute = end, localDate = date)

    private companion object {
        val WEEKDAYS = ScheduleWeekday.maskOf(
            setOf(
                ScheduleWeekday.MONDAY,
                ScheduleWeekday.TUESDAY,
                ScheduleWeekday.WEDNESDAY,
                ScheduleWeekday.THURSDAY,
                ScheduleWeekday.FRIDAY,
            ),
        )
    }
}
