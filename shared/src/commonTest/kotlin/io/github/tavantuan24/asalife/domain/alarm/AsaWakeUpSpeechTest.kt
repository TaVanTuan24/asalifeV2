package io.github.tavantuan24.asalife.domain.alarm

import io.github.tavantuan24.asalife.domain.schedule.ScheduleCategory
import io.github.tavantuan24.asalife.domain.schedule.ScheduleInterval
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlinx.datetime.LocalDate

class AsaWakeUpSpeechTest {
    @Test
    fun scheduleReadsTheFirstThreeItemsInDayOrderIncludingOvernightEvents() {
        val today = LocalDate(2026, 11, 26)
        val items = listOf(
            item("Học", 600),
            item("Hẹn", 720),
            item("Tập thể dục", 510),
            item("Họp nhóm", 450),
            item("Đã bỏ", 420).copy(localDate = null, weekdaysMask = 127, exceptionDates = setOf(today.toString())),
            item("Trực đêm", 1320).copy(localDate = "2026-11-25", endMinute = 180),
        )
        assertEquals(
            "Lịch hôm nay của bạn đây. Từ tối qua, bạn có Trực đêm. " +
                "7 giờ 30 phút, bạn có Họp nhóm. 8 giờ 30 phút, bạn có Tập thể dục. Bạn còn 2 mục lịch nữa.",
            asaWakeUpSchedule(today, items),
        )
        assertEquals("Hôm nay lịch của bạn đang trống.", asaWakeUpSchedule(LocalDate(2026, 11, 27), items.take(4)))
    }

    @Test
    fun weatherSpeaksAvailableDetails() {
        assertEquals(
            "Hôm nay ở Hà Nội, có mưa. Nhiệt độ khoảng 26 đến 32 độ. Khả năng mưa khoảng 70 phần trăm.",
            asaWakeUpWeather("Hà Nội", 80, 26, 32, 70),
        )
        assertNull(asaWakeUpWeather("Hà Nội", null, null, null, null))
    }

    private fun item(title: String, start: Int) = ScheduleInterval(
        id = title,
        title = title,
        category = ScheduleCategory.WORK,
        startMinute = start,
        endMinute = start + 30,
        localDate = "2026-11-26",
    )
}
