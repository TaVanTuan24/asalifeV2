package io.github.tavantuan24.asalife.domain.schedule

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.time.Instant
import kotlinx.datetime.TimeZone

class ScheduleReminderTest {
    private val saigon = TimeZone.of("Asia/Saigon")
    // Thursday 2026-11-19 07:00 in Saigon.
    private val now = Instant.parse("2026-11-19T00:00:00Z")
    private val category = ScheduleCategory.entries.first()
    private val study = ScheduleInterval(id = "a", title = "Học", category = category, weekdaysMask = 31, startMinute = 8 * 60, endMinute = 11 * 60)
    private val gym = ScheduleInterval(id = "b", title = "Gym", category = category, weekdaysMask = 31, startMinute = 8 * 60, endMinute = 9 * 60)

    @Test
    fun nextBlock_isNoticedLeadMinutesBefore_andSameStartIsOneNotice() {
        val next = ScheduleReminderPolicy.next(listOf(study, gym), now, saigon, 10)!!
        assertEquals(Instant.parse("2026-11-19T00:50:00Z"), next.at)
        assertEquals(Instant.parse("2026-11-19T01:00:00Z"), next.start)
        assertEquals(listOf("Gym", "Học"), next.titles)
    }

    @Test
    fun afterTheNoticeTime_itMovesToTheNextDay_andSkipsTheWeekend() {
        // Friday 07:55: today's 08:00 notice (07:50) has passed, so Monday's comes next.
        val friday = Instant.parse("2026-11-20T00:55:00Z")
        val next = ScheduleReminderPolicy.next(listOf(study), friday, saigon, 10)!!
        assertEquals(Instant.parse("2026-11-23T00:50:00Z"), next.at)
    }

    @Test
    fun offOrUnknownLead_orNoBlocks_meansNoNotice() {
        assertNull(ScheduleReminderPolicy.next(listOf(study), now, saigon, 0))
        assertNull(ScheduleReminderPolicy.next(listOf(study), now, saigon, 7))
        assertNull(ScheduleReminderPolicy.next(emptyList(), now, saigon, 5))
        assertEquals(0, ScheduleReminderPolicy.normalize(30))
    }

    @Test
    fun overnightBlock_isNoticedOnceAtItsStart() {
        val late = ScheduleInterval(id = "c", title = "Ca đêm", category = category, weekdaysMask = 127, startMinute = 22 * 60, endMinute = 6 * 60)
        val next = ScheduleReminderPolicy.next(listOf(late), now, saigon, 15)!!
        assertEquals(Instant.parse("2026-11-19T14:45:00Z"), next.at)
        assertEquals(listOf("Ca đêm"), next.titles)
    }
}
