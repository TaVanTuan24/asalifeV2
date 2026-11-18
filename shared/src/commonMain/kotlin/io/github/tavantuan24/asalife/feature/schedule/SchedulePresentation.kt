package io.github.tavantuan24.asalife.feature.schedule

import io.github.tavantuan24.asalife.domain.schedule.DaySegment
import io.github.tavantuan24.asalife.domain.schedule.ScheduleInterval
import io.github.tavantuan24.asalife.domain.schedule.ScheduleWeekday
import io.github.tavantuan24.asalife.domain.schedule.isFixedWeeklyTemplate
import io.github.tavantuan24.asalife.domain.schedule.templateSegments
import kotlinx.datetime.LocalDate

internal data class ScheduleDayUi(
    val day: ScheduleWeekday,
    val segments: List<DaySegment>,
)

internal data class ScheduleContentUi(
    val days: List<ScheduleDayUi>,
    val outsideWindow: List<ScheduleInterval>,
    val dated: List<ScheduleInterval>,
)

internal fun scheduleContent(rules: List<ScheduleInterval>): ScheduleContentUi {
    val days = ScheduleWeekday.entries.map { day ->
        ScheduleDayUi(day, templateSegments(day, rules))
    }
    val outside = rules
        .filter { it.localDate.isNullOrBlank() && (!isFixedWeeklyTemplate(it) || it.weekdaysMask and WEEKEND_BITS != 0) }
        .sortedWith(compareBy({ it.startMinute }, { it.title }, { it.id }))
    val dated = rules
        .filter { !it.localDate.isNullOrBlank() }
        .sortedWith(compareBy({ it.localDate.orEmpty() }, { it.startMinute }, { it.title }, { it.id }))
    return ScheduleContentUi(days, outside, dated)
}

// The grid shows Monday–Friday only, so weekend days are also listed below it.
private val WEEKEND_BITS = ScheduleWeekday.SATURDAY.bit or ScheduleWeekday.SUNDAY.bit

internal fun scheduleDayFor(date: LocalDate): ScheduleWeekday = ScheduleWeekday.fromIso(date.dayOfWeek)

internal fun legacyDateLabel(iso: String): String {
    val date = runCatching { LocalDate.parse(iso) }.getOrNull() ?: return iso
    return date.dayOfMonth.toString() + "/" + date.monthNumber + "/" + date.year
}
