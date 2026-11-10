package io.github.tavantuan24.asalife.feature.home

import io.github.tavantuan24.asalife.domain.alarm.formatClock
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.LocalDate
import kotlinx.datetime.plus

internal fun vietnameseWeekday(day: DayOfWeek): String = when (day) {
    DayOfWeek.MONDAY -> "Thứ Hai"
    DayOfWeek.TUESDAY -> "Thứ Ba"
    DayOfWeek.WEDNESDAY -> "Thứ Tư"
    DayOfWeek.THURSDAY -> "Thứ Năm"
    DayOfWeek.FRIDAY -> "Thứ Sáu"
    DayOfWeek.SATURDAY -> "Thứ Bảy"
    DayOfWeek.SUNDAY -> "Chủ Nhật"
}

internal fun vietnameseDate(date: LocalDate): String =
    "${vietnameseWeekday(date.dayOfWeek)}, ${date.day} tháng ${date.monthNumber}"

internal fun relativeVietnameseDate(date: LocalDate, today: LocalDate): String = when {
    date == today -> "hôm nay"
    date == today.plus(1, DateTimeUnit.DAY) -> "ngày mai"
    else -> "${vietnameseWeekday(date.dayOfWeek)} ${date.day.toString().padStart(2, '0')}/${date.monthNumber.toString().padStart(2, '0')}/${date.year}"
}

internal fun clockLabel(hour: Int, minute: Int): String = formatClock(hour, minute)
