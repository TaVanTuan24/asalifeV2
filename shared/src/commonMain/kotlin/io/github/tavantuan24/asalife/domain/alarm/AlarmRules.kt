package io.github.tavantuan24.asalife.domain.alarm

import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.LocalTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.plus
import kotlinx.datetime.toInstant
import kotlinx.datetime.toLocalDateTime

object AlarmLimits {
    const val MAX_ALARMS = 10
    const val INEXACT_WINDOW_MILLIS = 10 * 60 * 1000L
    const val DEFAULT_SPEECH_KEY = "voice_wakeup_greeting"
    const val DEFAULT_LABEL = "Báo thức"
}

object WeekdayMask {
    const val MONDAY = 1 shl 0
    const val TUESDAY = 1 shl 1
    const val WEDNESDAY = 1 shl 2
    const val THURSDAY = 1 shl 3
    const val FRIDAY = 1 shl 4
    const val SATURDAY = 1 shl 5
    const val SUNDAY = 1 shl 6

    fun bit(day: DayOfWeek): Int = 1 shl day.ordinal

    fun matches(date: LocalDate, mask: Int): Boolean = (mask and bit(date.dayOfWeek)) != 0

    fun shortLabel(mask: Int): String {
        if (mask == 0) return "Một lần"
        val names = listOf("T2", "T3", "T4", "T5", "T6", "T7", "CN")
        val selected = names.filterIndexed { index, _ -> mask and (1 shl index) != 0 }
        if (selected.size == 7) return "Mỗi ngày"
        return selected.joinToString(", ")
    }
}

object NextTriggerCalculator {
    /**
     * Next instant strictly after [now] when [hour]:[minute] should ring.
     * [weekdays] bit 0 is Monday through bit 6 Sunday. `0` is a one-shot.
     * A civil time that does not exist is moved to the next valid instant.
     * A repeated civil time uses the earlier instant.
     */
    fun nextTrigger(
        hour: Int,
        minute: Int,
        weekdays: Int,
        enabled: Boolean,
        now: Instant,
        zone: TimeZone,
    ): Instant? {
        if (!enabled) return null
        if (hour !in 0..23 || minute !in 0..59) return null
        if (weekdays !in 0..127) return null
        val today = now.toLocalDateTime(zone).date
        val lastOffset = if (weekdays == 0) 1 else 8
        for (offset in 0..lastOffset) {
            val date = today.plus(offset, DateTimeUnit.DAY)
            if (weekdays != 0 && !WeekdayMask.matches(date, weekdays)) continue
            val instant = resolveCivil(date, hour, minute, zone)
            if (instant > now) return instant
        }
        return null
    }

    fun resolveCivil(date: LocalDate, hour: Int, minute: Int, zone: TimeZone): Instant {
        val target = LocalDateTime(date, LocalTime(hour, minute))
        val anchor = target.toInstant(TimeZone.UTC)
        var cursor = anchor - 18.hours
        val end = anchor + 18.hours
        while (cursor <= end) {
            if (civilAtLeast(cursor.toLocalDateTime(zone), target)) {
                return refineEarliest(cursor - 1.minutes, cursor, target, zone)
            }
            cursor += 1.minutes
        }
        return anchor
    }

    private fun refineEarliest(
        low: Instant,
        high: Instant,
        target: LocalDateTime,
        zone: TimeZone,
    ): Instant {
        if (civilAtLeast(low.toLocalDateTime(zone), target)) return low
        var second = low
        while (second < high) {
            val next = if (second + 1.seconds > high) high else second + 1.seconds
            if (civilAtLeast(next.toLocalDateTime(zone), target)) {
                var fine = second
                while (fine < next) {
                    val upcoming = fine + 1.milliseconds
                    if (upcoming > next) break
                    if (civilAtLeast(upcoming.toLocalDateTime(zone), target)) return upcoming
                    fine = upcoming
                }
                return next
            }
            if (next == second) break
            second = next
        }
        return high
    }

    private fun civilAtLeast(local: LocalDateTime, target: LocalDateTime): Boolean {
        if (local.date != target.date) return local.date > target.date
        if (local.hour != target.hour) return local.hour > target.hour
        if (local.minute != target.minute) return local.minute > target.minute
        return local.second >= target.second
    }
}

fun formatClock(hour: Int, minute: Int): String =
    hour.toString().padStart(2, '0') + ":" + minute.toString().padStart(2, '0')

fun formatNextTrigger(instant: Instant, zone: TimeZone): String {
    val local = instant.toLocalDateTime(zone)
    val weekday = when (local.dayOfWeek) {
        DayOfWeek.MONDAY -> "Thứ Hai"
        DayOfWeek.TUESDAY -> "Thứ Ba"
        DayOfWeek.WEDNESDAY -> "Thứ Tư"
        DayOfWeek.THURSDAY -> "Thứ Năm"
        DayOfWeek.FRIDAY -> "Thứ Sáu"
        DayOfWeek.SATURDAY -> "Thứ Bảy"
        DayOfWeek.SUNDAY -> "Chủ Nhật"
    }
    return "$weekday ${formatClock(local.hour, local.minute)}, ${local.day}/${local.monthNumber}"
}

object AlarmIds {
    fun requestCode(alarmId: String): Int {
        var hash = 0x811c9dc5.toInt()
        for (byte in alarmId.encodeToByteArray()) {
            hash = hash xor (byte.toInt() and 0xff)
            hash *= 0x01000193
        }
        return hash and 0x7fffffff
    }

    fun snoozeRequestCode(alarmId: String): Int = requestCode("$alarmId#snooze")

    fun timeoutRequestCode(alarmId: String): Int = requestCode("$alarmId#timeout")

    fun ringingNotificationId(alarmId: String): Int = 0x10000 or slot(alarmId)

    fun timeoutNotificationId(alarmId: String): Int = 0x20000 or slot(alarmId)

    fun missedNotificationId(key: String): Int = 0x30000 or slot(key)

    fun fallbackNotificationId(alarmId: String): Int = 0x40000 or slot(alarmId)

    private fun slot(key: String): Int = requestCode(key) and 0xFFFF
}
