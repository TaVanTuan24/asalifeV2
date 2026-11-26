package io.github.tavantuan24.asalife.domain.schedule

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class ScheduleNowPolicyTest {
    private fun seg(title: String, start: Int, end: Int, tail: Boolean = false) =
        DaySegment(title, title, ScheduleCategory.STUDY, start, end, overnightTail = tail)

    @Test
    fun inBlock_withNext() {
        val s = listOf(seg("Chợ", 840, 900), seg("Học", 780, 825))
        assertEquals(ScheduleNowLine(825, listOf("Học"), 840, listOf("Chợ")), ScheduleNowPolicy.line(s, 800))
        assertEquals(825, ScheduleNowPolicy.nextRefreshMinute(s, 800))
    }

    @Test
    fun inBlock_lastOfDay() {
        assertEquals(ScheduleNowLine(825, listOf("Học"), null, emptyList()), ScheduleNowPolicy.line(listOf(seg("Học", 780, 825)), 800))
    }

    @Test
    fun between_withinAnHour_showsNext_elseNothing() {
        val s = listOf(seg("Chợ", 840, 900))
        assertEquals(ScheduleNowLine(null, emptyList(), 840, listOf("Chợ")), ScheduleNowPolicy.line(s, 790))
        assertEquals(ScheduleNowLine(null, emptyList(), 840, listOf("Chợ")), ScheduleNowPolicy.line(s, 780))
        assertNull(ScheduleNowPolicy.line(s, 700))
        assertEquals(780, ScheduleNowPolicy.nextRefreshMinute(s, 700))
        assertEquals(840, ScheduleNowPolicy.nextRefreshMinute(s, 790))
    }

    @Test
    fun backToBack_countsAsTheNextBlock() {
        val s = listOf(seg("A", 780, 840), seg("B", 840, 900))
        assertEquals(ScheduleNowLine(900, listOf("B"), null, emptyList()), ScheduleNowPolicy.line(s, 840))
    }

    @Test
    fun sameTimes_titlesJoinedSorted() {
        val s = listOf(seg("Đọc", 780, 825), seg("Ăn", 780, 825), seg("Tắm", 840, 900), seg("Chợ", 840, 900))
        assertEquals(ScheduleNowLine(825, listOf("Ăn", "Đọc"), 840, listOf("Chợ", "Tắm")), ScheduleNowPolicy.line(s, 800))
    }

    @Test
    fun overlapping_endsAtTheEarliestEnd() {
        val s = listOf(seg("Dài", 780, 900), seg("Ngắn", 790, 820))
        assertEquals(ScheduleNowLine(820, listOf("Ngắn"), null, emptyList()), ScheduleNowPolicy.line(s, 800))
        assertEquals(820, ScheduleNowPolicy.nextRefreshMinute(s, 800))
    }

    @Test
    fun overnight_headEndsAtMidnight_tailNextDay() {
        assertEquals(1440, ScheduleNowPolicy.line(listOf(seg("Ngủ", 1320, 1440)), 1410)?.endMinute)
        assertEquals(1440, ScheduleNowPolicy.nextRefreshMinute(listOf(seg("Ngủ", 1320, 1440)), 1410))
        assertEquals(360, ScheduleNowPolicy.line(listOf(seg("Ngủ", 0, 360, tail = true)), 30)?.endMinute)
    }

    @Test
    fun nothingLeft_refreshIsNull() {
        assertNull(ScheduleNowPolicy.nextRefreshMinute(listOf(seg("A", 60, 120)), 600))
        assertNull(ScheduleNowPolicy.line(listOf(seg("A", 60, 120)), 600))
    }
}
