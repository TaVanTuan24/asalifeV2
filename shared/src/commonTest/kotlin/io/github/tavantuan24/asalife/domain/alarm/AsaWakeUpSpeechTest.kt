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
            "Hôm nay là thứ Năm, ngày 26 tháng 11 nè. Cậu có 5 việc nè. Từ tối qua, Trực đêm. " +
                "Lúc 7 giờ 30 sáng, Họp nhóm. Lúc 8 giờ 30 sáng, Tập thể dục. Còn 2 việc nữa, cậu xem trong Lịch nha.",
            asaWakeUpSchedule(today, items),
        )
        assertEquals(
            "Hôm nay là thứ Sáu, ngày 27 tháng 11 nè. Lịch của cậu trống trơn, cứ thong thả nha.",
            asaWakeUpSchedule(LocalDate(2026, 11, 27), items.take(4)),
        )
    }

    @Test
    fun spokenDateNamesTheWeekdayDayAndMonth() {
        assertEquals("thứ Hai, ngày 30 tháng 11", asaSpokenDate(LocalDate(2026, 11, 30)))
        assertEquals("Chủ nhật, ngày 6 tháng 12", asaSpokenDate(LocalDate(2026, 12, 6)))
    }

    @Test
    fun greetingSaysTheTimeAndTheNameOnlyWhenTheUserGaveOne() {
        val day = LocalDate(2026, 11, 30) // epoch day % 3 == 0
        assertEquals(0L, day.toEpochDays().mod(3L))
        assertEquals("Tuấn ơi, chào buổi sáng nè! Bây giờ là 6 giờ 30 sáng rồi, tớ gọi cậu dậy nè.", asaWakeUpGreeting(6, 30, day, "Tuấn"))
        assertEquals("Cậu ơi, chào buổi sáng nè! Bây giờ là 7 giờ sáng rồi, tớ gọi cậu dậy nè.", asaWakeUpGreeting(7, 0, day, null))
        assertEquals("Cậu ơi, dậy thôi nè! Bây giờ là 2 giờ 15 chiều rồi, tớ gọi cậu dậy nè.", asaWakeUpGreeting(14, 15, day, null))
        assertEquals("Dậy thôi Tuấn ơi! Tớ gọi nè. Bây giờ là 6 giờ sáng rồi nha.", asaWakeUpGreeting(6, 0, day.plusDays(1), "Tuấn"))
        assertEquals("Cậu ơi, tớ đây! Bây giờ là 12 giờ đêm rồi, dậy với tớ nha.", asaWakeUpGreeting(0, 0, day.plusDays(2), null))
        assertEquals("Tuấn ơi, tớ gọi lần nữa nè. Bây giờ là 6 giờ 35 sáng rồi, cậu dậy đi mà!", asaSnoozeGreeting(6, 35, "Tuấn"))

        assertEquals("Tuấn", asaWakeUpCallName(" Tuấn\n", nameProvided = true))
        assertNull(asaWakeUpCallName("Bạn", nameProvided = false))
        assertNull(asaWakeUpCallName("  ", nameProvided = true))
    }

    @Test
    fun weatherAddsWhatToWear() {
        assertEquals(
            "Hôm nay ở Hà Nội có mưa, khoảng 17 đến 22 độ, khả năng mưa 70 phần trăm. " +
                "Sáng hơi se lạnh, cậu nhớ khoác thêm áo nha. Cậu nhớ mang ô hoặc áo mưa theo nha.",
            asaWakeUpWeather("Hà Nội", 80, 17, 22, 70),
        )
        assertEquals(
            "Hôm nay ở Huế trời nắng đẹp, khoảng 27 đến 35 độ, khả năng mưa 0 phần trăm. " +
                "Trưa nắng nóng lắm, cậu mặc đồ thoáng mát và uống nhiều nước nha. Nắng gắt lắm, cậu nhớ bôi kem chống nắng với đội mũ nha.",
            asaWakeUpWeather("Huế", 0, 27, 35, 0, uvIndex = 10),
        )
        assertEquals(
            "Trời lạnh lắm đó, cậu mặc áo ấm thật dày, quàng thêm khăn nữa nha. Có giông đó, cậu mang áo mưa và đừng ra ngoài lâu nha.",
            asaWakeUpOutfit(95, -2, 10, null, null),
        )
        assertEquals("Hôm nay ở Sa Pa khoảng âm 2 đến 5 độ. Trời lạnh lắm đó, cậu mặc áo ấm thật dày, quàng thêm khăn nữa nha.",
            asaWakeUpWeather("Sa Pa", null, -2, 5, null))
        assertEquals("Thời tiết dễ chịu, cậu mặc gì thoải mái là xinh rồi nè.", asaWakeUpOutfit(2, 22, 28, 10, 3))
        assertNull(asaWakeUpWeather("Hà Nội", null, null, null, null))
    }

    private fun LocalDate.plusDays(days: Int) = LocalDate.fromEpochDays(toEpochDays() + days)

    private fun item(title: String, start: Int) = ScheduleInterval(
        id = title,
        title = title,
        category = ScheduleCategory.WORK,
        startMinute = start,
        endMinute = start + 30,
        localDate = "2026-11-26",
    )
}
