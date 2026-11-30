package io.github.tavantuan24.asalife.feature.schedule

import io.github.tavantuan24.asalife.domain.schedule.ScheduleCategory
import io.github.tavantuan24.asalife.domain.schedule.ScheduleInterval
import io.github.tavantuan24.asalife.domain.schedule.TEMPLATE_END_MINUTE
import io.github.tavantuan24.asalife.domain.schedule.ScheduleWeekday.FRIDAY
import io.github.tavantuan24.asalife.domain.schedule.ScheduleWeekday.SUNDAY
import io.github.tavantuan24.asalife.domain.schedule.ScheduleWeekday.WEDNESDAY
import io.github.tavantuan24.asalife.domain.schedule.ScheduleWeekday.MONDAY
import io.github.tavantuan24.asalife.domain.schedule.ScheduleWeekday.SATURDAY
import io.github.tavantuan24.asalife.domain.schedule.ScheduleWeekday.TUESDAY
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ScheduleGridTest {
    @Test
    fun gridBlocks_allSevenDaysInsideWindow() {
        val blocks = gridBlocks(
            listOf(
                rule("mixed", MONDAY.bit or SATURDAY.bit, 8 * 60, 9 * 60),
                rule("early", MONDAY.bit, 6 * 60, 8 * 60),
                ScheduleInterval("dated", "Khám", ScheduleCategory.HEALTH, 0, 9 * 60, 10 * 60, localDate = "2026-11-18"),
            ),
        )
        assertEquals(listOf("mixed_MONDAY", "mixed_SATURDAY"), blocks.map { it.key })
        assertEquals(listOf(MONDAY, SATURDAY), blocks.map { it.day })
        assertTrue(blocks.all { it.style == GridBlockStyle.Saved && it.draftIndex == null })
    }

    @Test
    fun scheduleContent_listsOnlyRulesOutsideTheWindowBelowTheGrid() {
        val outside = scheduleContent(
            listOf(
                rule("mixed", MONDAY.bit or SATURDAY.bit, 8 * 60, 9 * 60),
                rule("early", MONDAY.bit, 6 * 60, 8 * 60),
                rule("weekday", MONDAY.bit or FRIDAY.bit, 8 * 60, 9 * 60),
            ),
        ).outsideWindow.map { it.id }
        assertFalse("mixed" in outside)
        assertTrue("early" in outside)
        assertFalse("weekday" in outside)
    }

    @Test
    fun scheduleTimeInput_splitsHourAndMinute_andKeepsHalfTypedValues() {
        assertEquals(io.github.tavantuan24.asalife.feature.alarm.AlarmTimeInput("08", "30"), scheduleTimeInput("08:30"))
        assertEquals(io.github.tavantuan24.asalife.feature.alarm.AlarmTimeInput("8", ""), scheduleTimeInput("8:"))
        assertEquals(io.github.tavantuan24.asalife.feature.alarm.AlarmTimeInput("", ""), scheduleTimeInput(""))
    }

    @Test
    fun gridTitleLines_growWithBlockHeight() {
        assertEquals(1, gridTitleLines(15))
        assertEquals(1, gridTitleLines(30))
        assertEquals(5, gridTitleLines(90))
        assertEquals(6, gridTitleLines(240))
    }

    @Test
    fun gridLanes_threeOverlapping_getThreeLanes() {
        val lanes = gridLanes(
            gridBlocks(
                listOf(
                    rule("a", MONDAY.bit, 8 * 60, 10 * 60),
                    rule("b", MONDAY.bit, 8 * 60 + 30, 9 * 60 + 30),
                    rule("c", MONDAY.bit, 9 * 60, 11 * 60),
                    rule("d", MONDAY.bit, 11 * 60, 12 * 60),
                ),
            ),
        )
        val cluster = listOf("a_MONDAY", "b_MONDAY", "c_MONDAY").map { lanes.getValue(it) }
        assertEquals(setOf(0, 1, 2), cluster.map { it.index }.toSet())
        assertTrue(cluster.all { it.count == 3 })
        assertEquals(GridLane(0, 1), lanes.getValue("d_MONDAY"))
    }

    @Test
    fun gridLanes_touchingEndpoints_doNotOverlap() {
        val lanes = gridLanes(
            gridBlocks(listOf(rule("a", MONDAY.bit, 8 * 60, 9 * 60), rule("b", MONDAY.bit, 9 * 60, 10 * 60))),
        )
        assertEquals(GridLane(0, 1), lanes.getValue("a_MONDAY"))
        assertEquals(GridLane(0, 1), lanes.getValue("b_MONDAY"))
    }

    @Test
    fun gridLanes_differentDays_areIndependent() {
        val lanes = gridLanes(
            gridBlocks(listOf(rule("a", MONDAY.bit, 8 * 60, 10 * 60), rule("b", TUESDAY.bit, 8 * 60, 10 * 60))),
        )
        assertEquals(GridLane(0, 1), lanes.getValue("a_MONDAY"))
        assertEquals(GridLane(0, 1), lanes.getValue("b_TUESDAY"))
    }

    @Test
    fun gridSlot_snapsToHourAndClamps() {
        assertEquals(420 to 480, gridSlot(0))
        assertEquals(1260 to 1320, gridSlot(14 * 60 + 40))
        assertEquals(420 to 480, gridSlot(-5))
        assertEquals(1260 to 1320, gridSlot(15 * 60))
    }

    @Test
    fun previewGridBlocks_marksConflictsAndAmbiguity() {
        val existing = listOf(rule("r1", MONDAY.bit, 8 * 60, 10 * 60))
        val preview = SchedulePreview(
            events = listOf(
                rule("", MONDAY.bit, 9 * 60, 11 * 60),
                rule("", TUESDAY.bit, 14 * 60, 15 * 60).copy(ambiguous = true),
            ),
            conflicts = setOf("r1"),
            note = null,
        )
        val blocks = previewGridBlocks(existing, preview).associateBy { it.key }
        assertEquals(GridBlockStyle.DraftConflict, blocks.getValue("draft0_MONDAY").style)
        assertEquals(0, blocks.getValue("draft0_MONDAY").draftIndex)
        assertEquals(GridBlockStyle.Draft, blocks.getValue("draft1_TUESDAY").style)
        assertTrue(blocks.getValue("draft1_TUESDAY").ambiguous)
        assertEquals(GridBlockStyle.Faded, blocks.getValue("r1_MONDAY").style)
    }

    @Test
    fun adjacentShortBlocks_doNotCreateOverlappingHitRegions() {
        val blocks = gridBlocks(
            listOf(
                rule("water", MONDAY.bit, 8 * 60, 8 * 60 + 15),
                rule("stretch", MONDAY.bit, 8 * 60 + 15, 8 * 60 + 30),
                rule("lone", TUESDAY.bit, 8 * 60, 8 * 60 + 15),
            ),
        )
        val room = gridTouchRoomMinutes(blocks)
        // 08:00-08:15 may only grow up to 08:15, where the next block on that day starts.
        assertEquals(15, room.getValue("water_MONDAY"))
        assertTrue(8 * 60 + room.getValue("water_MONDAY") <= 8 * 60 + 15)
        assertEquals(TEMPLATE_END_MINUTE - (8 * 60 + 15), room.getValue("stretch_MONDAY"))
        // A block on another day does not limit it.
        assertEquals(TEMPLATE_END_MINUTE - 8 * 60, room.getValue("lone_TUESDAY"))
    }

    @Test
    fun weeklyRulesInOrder_listsEveryGridRuleByFirstDayThenTime() {
        val rules = listOf(
            rule("sun", SUNDAY.bit, 7 * 60, 8 * 60),
            rule("wedLate", WEDNESDAY.bit, 20 * 60, 21 * 60),
            rule("monTue", MONDAY.bit or TUESDAY.bit, 9 * 60, 10 * 60),
            rule("mon", MONDAY.bit, 8 * 60, 9 * 60),
            ScheduleInterval("dated", "Khám", ScheduleCategory.HEALTH, 0, 9 * 60, 10 * 60, localDate = "2026-11-30"),
            rule("early", MONDAY.bit, 6 * 60, 7 * 60),
        )
        // Dated and outside-window rules keep their own rows below; they are not repeated here.
        assertEquals(listOf("mon", "monTue", "wedLate", "sun"), weeklyRulesInOrder(rules).map { it.id })
    }

    private fun rule(id: String, mask: Int, start: Int, end: Int) =
        ScheduleInterval(id, "Học", ScheduleCategory.STUDY, mask, start, end)
}
