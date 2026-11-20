package io.github.tavantuan24.asalife.feature.schedule

import io.github.tavantuan24.asalife.domain.schedule.DaySegment
import io.github.tavantuan24.asalife.domain.schedule.ScheduleCategory
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class ScheduleNowCardTest {
    private fun seg(id: String, start: Int, end: Int) =
        DaySegment(id, id, ScheduleCategory.STUDY, start, end, overnightTail = false)

    private val day = listOf(seg("lunch", 12 * 60, 13 * 60), seg("study", 8 * 60 + 30, 11 * 60 + 30))

    @Test
    fun insideABlock_isCurrent() {
        assertEquals(NowOrNext(day[1], current = true), nowOrNext(day, 9 * 60 + 35))
    }

    @Test
    fun betweenBlocks_isTheNextOneEvenIfListedOutOfOrder() {
        assertEquals(NowOrNext(day[0], current = false), nowOrNext(day, 11 * 60 + 45))
    }

    @Test
    fun endMinuteIsExclusive_soItMovesOnToTheNext() {
        assertEquals(NowOrNext(day[0], current = false), nowOrNext(day, 11 * 60 + 30))
    }

    @Test
    fun afterTheLastBlockOrEmpty_isNothing() {
        assertNull(nowOrNext(day, 13 * 60))
        assertNull(nowOrNext(emptyList(), 9 * 60))
    }
}
