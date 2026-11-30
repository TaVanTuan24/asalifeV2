package io.github.tavantuan24.asalife.domain.alarm

import io.github.tavantuan24.asalife.domain.schedule.ScheduleCategory
import io.github.tavantuan24.asalife.domain.schedule.ScheduleInterval
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlinx.datetime.LocalDate

class AsaRingMomentTest {
    private val monday = LocalDate(2026, 11, 30)
    private val sunday = LocalDate(2026, 12, 6)
    private val week = listOf(
        block("Ngủ", ScheduleCategory.REST, 23 * 60, 6 * 60, weekdays = 127),
        block("Tập thể dục", ScheduleCategory.HEALTH, 6 * 60 + 30, 7 * 60),
        block("Làm việc", ScheduleCategory.WORK, 8 * 60, 17 * 60),
        block("Ăn trưa", ScheduleCategory.MEAL, 12 * 60, 12 * 60 + 30),
        block("Ngủ trưa", ScheduleCategory.REST, 12 * 60 + 30, 13 * 60),
        block("Họp nhóm", ScheduleCategory.MEETING, 15 * 60, 16 * 60),
    )

    @Test
    fun theDaysScheduleChoosesWakeNapOrReminder() {
        fun kind(date: LocalDate, hour: Int, minute: Int = 0) = asaRingMoment(date, hour * 60 + minute, week).kind
        assertEquals(AsaRingKind.WAKE, kind(monday, 2), "asleep, nothing started yet")
        assertEquals(AsaRingKind.WAKE, kind(monday, 6, 30), "ringing right at the first plan still wakes")
        assertEquals(AsaRingKind.REMIND, kind(monday, 9), "at work")
        assertEquals(AsaRingKind.REMIND, kind(monday, 12, 10), "lunch")
        assertEquals(AsaRingKind.NAP, kind(monday, 12, 45), "daytime rest after the day began")
        assertEquals(AsaRingKind.REMIND, kind(monday, 20), "after the last plan")
        assertEquals(AsaRingKind.REMIND, kind(monday, 23, 30), "evening rest is not a nap")
        // Sunday has only sleep: the clock decides.
        assertEquals(AsaRingKind.WAKE, kind(sunday, 9))
        assertEquals(AsaRingKind.REMIND, kind(sunday, 11))
        assertEquals(AsaRingKind.WAKE, asaRingMoment(sunday, 4 * 60, emptyList()).kind)
        assertEquals(AsaRingKind.REMIND, asaRingMoment(sunday, 3 * 60 + 59, emptyList()).kind)
        // A night shift still running at 5:00 is not woken up.
        val nightShift = listOf(block("Trực đêm", ScheduleCategory.WORK, 22 * 60, 6 * 60, weekdays = 127))
        assertEquals(AsaRingKind.REMIND, asaRingMoment(monday, 5 * 60, nightShift).kind)
    }

    @Test
    fun reminderSaysTheLabelWhatRunsNowAndWhatIsNext() {
        val atWork = asaRingMoment(monday, 14 * 60 + 30, week)
        assertEquals(
            "Tuấn ơi, Asa nhắc nè: Uống thuốc. Bây giờ là 2 giờ 30 chiều. " +
                "Mình đang trong giờ Làm việc, tới 5 giờ chiều nha. Tiếp theo, lúc 3 giờ chiều mình có Họp nhóm.",
            asaReminderSpeech("Uống thuốc", 14, 30, "Tuấn", atWork, snoozed = false),
        )
        // The default label is not read out; a snooze says "again".
        assertEquals(
            "Asa nhắc lại nè, bây giờ là 8 giờ tối rồi đó. Hôm nay xong việc rồi, mình nghỉ ngơi nha.",
            asaReminderSpeech(AlarmLimits.DEFAULT_LABEL, 20, 0, null, asaRingMoment(monday, 20 * 60, week), snoozed = true),
        )
        assertEquals(
            "Dậy thôi nè, nghỉ vậy là đủ rồi đó. Bây giờ là 1 giờ chiều. Lúc 3 giờ chiều mình có Họp nhóm nha.",
            asaNapSpeech(13, 0, null, asaRingMoment(monday, 12 * 60 + 59, week), snoozed = false),
        )
    }

    @Test
    fun editorPreviewCoversTheAlarmsDays() {
        val everyDay = 127
        // 9:00 every day: at work Monday to Friday, free on the weekend.
        assertEquals(setOf(AsaRingKind.REMIND, AsaRingKind.WAKE), asaRingPreview(9, 0, everyDay, monday, 8 * 60, week))
        assertEquals(setOf(AsaRingKind.REMIND), asaRingPreview(9, 0, 31, monday, 8 * 60, week))
        assertEquals(setOf(AsaRingKind.WAKE), asaRingPreview(6, 0, everyDay, monday, 8 * 60, week))
        // A one-time 9:00 alarm set on Friday at 8:00 rings at work; set at 10:00 it rings on Saturday.
        val friday = LocalDate(2026, 12, 4)
        assertEquals(setOf(AsaRingKind.REMIND), asaRingPreview(9, 0, 0, friday, 8 * 60, week))
        assertEquals(setOf(AsaRingKind.WAKE), asaRingPreview(9, 0, 0, friday, 10 * 60, week))
    }

    private fun block(
        title: String,
        category: ScheduleCategory,
        start: Int,
        end: Int,
        weekdays: Int = 31,
    ) = ScheduleInterval(
        id = title,
        title = title,
        category = category,
        weekdaysMask = weekdays,
        startMinute = start,
        endMinute = end,
    )
}
