package io.github.tavantuan24.asalife.domain.model

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlinx.datetime.LocalDate

class DayStreakTest {
    private val today = LocalDate.parse("2026-12-02")
    private fun days(vararg d: String) = d.map { LocalDate.parse("2026-$it") }

    @Test
    fun nothingDone_isNone() = assertEquals(DayStreak.NONE, DayStreak.from(emptyList(), today))

    @Test
    fun runEndingToday_countsToday() =
        assertEquals(DayStreak(3, 3), DayStreak.from(days("11-30", "12-01", "12-02"), today))

    @Test
    fun todayNotDoneYet_keepsYesterdaysRun() =
        assertEquals(DayStreak(2, 2), DayStreak.from(days("11-30", "12-01"), today))

    @Test
    fun missedDay_restartsCurrentButKeepsBest() =
        assertEquals(DayStreak(0, 4), DayStreak.from(days("11-20", "11-21", "11-22", "11-23", "11-30"), today))

    @Test
    fun runAcrossMonths_unorderedDuplicates_andFutureDaysIgnored() =
        assertEquals(
            DayStreak(4, 4),
            DayStreak.from(days("12-02", "11-29", "12-01", "11-30", "12-01", "12-05"), today),
        )
}
