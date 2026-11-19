package io.github.tavantuan24.asalife.domain.schedule

import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.LocalTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.plus
import kotlinx.datetime.toInstant
import kotlinx.datetime.toLocalDateTime

/** One notice for every block that starts at [start]. */
data class ScheduleReminder(
    val at: Instant,
    val start: Instant,
    val titles: List<String>,
)

object ScheduleReminderPolicy {
    val CHOICES = listOf(0, 5, 10, 15)

    /** A notice later than this (phone off, process killed) is dropped instead of shown late. */
    val LATE_LIMIT = 5.minutes

    private const val DAYS_AHEAD = 7

    fun normalize(minutes: Int): Int = if (minutes in CHOICES) minutes else 0

    /** The next notice strictly after [now], or null when reminders are off or nothing is coming. */
    fun next(rules: List<ScheduleInterval>, now: Instant, zone: TimeZone, leadMinutes: Int): ScheduleReminder? {
        val lead = normalize(leadMinutes)
        if (lead == 0) return null
        val today = now.toLocalDateTime(zone).date
        val starts = (0..DAYS_AHEAD).flatMap { offset ->
            val date = today.plus(offset, DateTimeUnit.DAY)
            segmentsOn(date, rules)
                .filter { !it.overnightTail }
                .map { segment ->
                    LocalDateTime(date, LocalTime(segment.startMinute / 60, segment.startMinute % 60)).toInstant(zone) to segment.title
                }
        }
        val first = starts.filter { (start, _) -> start - lead.minutes > now }.minByOrNull { it.first } ?: return null
        val titles = starts.filter { it.first == first.first }.map { it.second }.distinct().sorted()
        return ScheduleReminder(at = first.first - lead.minutes, start = first.first, titles = titles)
    }
}
