package io.github.tavantuan24.asalife.app.components

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.LocalDate
import kotlinx.datetime.plus

class VietnameseDateTest {
    @Test
    fun weekdays_areVietnameseRegardlessOfHostLocale() {
        val expected = listOf(
            DayOfWeek.MONDAY to "Thứ Hai",
            DayOfWeek.TUESDAY to "Thứ Ba",
            DayOfWeek.WEDNESDAY to "Thứ Tư",
            DayOfWeek.THURSDAY to "Thứ Năm",
            DayOfWeek.FRIDAY to "Thứ Sáu",
            DayOfWeek.SATURDAY to "Thứ Bảy",
            DayOfWeek.SUNDAY to "Chủ Nhật",
        )
        expected.forEach { (day, label) ->
            assertEquals(label, vietnameseWeekday(day))
        }
        assertEquals("Thứ Ba, 10 tháng 11", vietnameseDate(LocalDate(2026, 11, 10)))
    }

    @Test
    fun relativeDate_usesLocalCalendarAcrossDst() {
        val springForward = LocalDate(2026, 3, 8)
        val dayAfterSpring = springForward.plus(1, DateTimeUnit.DAY)
        assertEquals("ngày mai", relativeVietnameseDate(dayAfterSpring, springForward))
        assertEquals("hôm nay", relativeVietnameseDate(springForward, springForward))
        val fallBack = LocalDate(2026, 11, 1)
        assertEquals("ngày mai", relativeVietnameseDate(fallBack.plus(1, DateTimeUnit.DAY), fallBack))
        assertNotEquals("hôm nay", relativeVietnameseDate(fallBack.plus(1, DateTimeUnit.DAY), fallBack))
        assertEquals(
            "Chủ Nhật 01/11/2026",
            relativeVietnameseDate(fallBack, fallBack.plus(2, DateTimeUnit.DAY)),
        )
    }

    @Test
    fun yearAndMonthBoundaries_keepUnambiguousLabels() {
        assertEquals("Thứ Năm, 1 tháng 1", vietnameseDate(LocalDate(2026, 1, 1)))
        assertEquals("Thứ Năm, 31 tháng 12", vietnameseDate(LocalDate(2026, 12, 31)))
        val newYear = LocalDate(2027, 1, 1)
        assertEquals("ngày mai", relativeVietnameseDate(newYear, LocalDate(2026, 12, 31)))
        assertEquals("Thứ Năm 31/12/2026", relativeVietnameseDate(LocalDate(2026, 12, 31), newYear))
        assertEquals("Thứ Sáu 01/01/2027", relativeVietnameseDate(newYear, LocalDate(2026, 12, 30)))
    }

    @Test
    fun clockLabel_keepsLeadingZeros() {
        assertEquals("07:00", clockLabel(7, 0))
        assertEquals("00:05", clockLabel(0, 5))
        assertEquals("23:09", clockLabel(23, 9))
    }
}
