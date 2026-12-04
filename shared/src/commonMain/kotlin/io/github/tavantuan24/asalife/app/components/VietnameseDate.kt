package io.github.tavantuan24.asalife.app.components

import io.github.tavantuan24.asalife.domain.alarm.formatClock
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.LocalDate
import kotlinx.datetime.plus
import io.github.tavantuan24.asalife.domain.schedule.ScheduleWeekday

fun vietnameseWeekday(day: DayOfWeek): String = when (day) {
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

internal fun scheduleWeekdayShort(day: ScheduleWeekday): String = when (day) {
    ScheduleWeekday.MONDAY -> "T2"
    ScheduleWeekday.TUESDAY -> "T3"
    ScheduleWeekday.WEDNESDAY -> "T4"
    ScheduleWeekday.THURSDAY -> "T5"
    ScheduleWeekday.FRIDAY -> "T6"
    ScheduleWeekday.SATURDAY -> "T7"
    ScheduleWeekday.SUNDAY -> "CN"
}

internal fun scheduleWeekdayLong(day: ScheduleWeekday): String = when (day) {
    ScheduleWeekday.MONDAY -> "Thứ Hai"
    ScheduleWeekday.TUESDAY -> "Thứ Ba"
    ScheduleWeekday.WEDNESDAY -> "Thứ Tư"
    ScheduleWeekday.THURSDAY -> "Thứ Năm"
    ScheduleWeekday.FRIDAY -> "Thứ Sáu"
    ScheduleWeekday.SATURDAY -> "Thứ Bảy"
    ScheduleWeekday.SUNDAY -> "Chủ nhật"
}
