package io.github.tavantuan24.asalife.domain.schedule

import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.LocalDate
import kotlinx.datetime.minus
import kotlinx.datetime.plus

enum class ScheduleCategory {
    WORK,
    STUDY,
    HEALTH,
    MEAL,
    MEETING,
    REST,
}

enum class ScheduleWeekday(val bit: Int) {
    MONDAY(1),
    TUESDAY(2),
    WEDNESDAY(4),
    THURSDAY(8),
    FRIDAY(16),
    SATURDAY(32),
    SUNDAY(64),
    ;

    companion object {
        fun fromMask(mask: Int): Set<ScheduleWeekday> = entries.filter { mask and it.bit != 0 }.toSet()

        fun maskOf(days: Set<ScheduleWeekday>): Int = days.fold(0) { acc, day -> acc or day.bit }

        fun fromIso(day: DayOfWeek): ScheduleWeekday = when (day) {
            DayOfWeek.MONDAY -> MONDAY
            DayOfWeek.TUESDAY -> TUESDAY
            DayOfWeek.WEDNESDAY -> WEDNESDAY
            DayOfWeek.THURSDAY -> THURSDAY
            DayOfWeek.FRIDAY -> FRIDAY
            DayOfWeek.SATURDAY -> SATURDAY
            DayOfWeek.SUNDAY -> SUNDAY
        }
    }
}

data class ScheduleInterval(
    val id: String = "",
    val title: String,
    val category: ScheduleCategory,
    val weekdaysMask: Int = 0,
    val startMinute: Int,
    val endMinute: Int,
    val localDate: String? = null,
    val exceptionDates: Set<String> = emptySet(),
    val ambiguous: Boolean = false,
)

data class DaySegment(
    val intervalId: String,
    val title: String,
    val category: ScheduleCategory,
    val startMinute: Int,
    val endMinute: Int,
    val overnightTail: Boolean,
)

fun weekStart(date: LocalDate): LocalDate =
    date.minus(date.dayOfWeek.ordinal, DateTimeUnit.DAY)

fun weekDates(start: LocalDate): List<LocalDate> = List(7) { start.plus(it, DateTimeUnit.DAY) }

fun formatMinute(minute: Int): String {
    val hour = (minute / 60).coerceIn(0, 24)
    val mins = if (minute >= 24 * 60) 0 else minute % 60
    return hour.toString().padStart(2, '0') + ":" + mins.toString().padStart(2, '0')
}

fun parseMinute(text: String): Int? {
    val match = Regex("""^(\d{1,2}):(\d{2})$""").matchEntire(text.trim()) ?: return null
    val hour = match.groupValues[1].toIntOrNull() ?: return null
    val minute = match.groupValues[2].toIntOrNull() ?: return null
    if (hour !in 0..23 || minute !in 0..59) return null
    return hour * 60 + minute
}

fun ScheduleInterval.coverageKey(): String = localDate?.let { "date:$it" } ?: "week:$weekdaysMask"

/**
 * A meal that sits inside a same-day work block replaces that block with the
 * part before lunch and the part after lunch. Touching endpoints are not overlap.
 * Differing weekday masks are left unchanged so a lunch on one day cannot
 * rewrite the rest of the week.
 */
fun splitWorkAroundMeals(events: List<ScheduleInterval>): List<ScheduleInterval> {
    val grouped = events.groupBy { it.coverageKey() }
    return events.map { it.coverageKey() }.distinct().flatMap { key -> splitGroup(grouped.getValue(key)) }
}

private fun splitGroup(group: List<ScheduleInterval>): List<ScheduleInterval> {
    val meals = group.filter { it.category == ScheduleCategory.MEAL && it.endMinute > it.startMinute }
    val pending = group.toMutableList()
    meals.forEach { meal ->
        val index = pending.indexOfFirst { work ->
            work.category == ScheduleCategory.WORK &&
                work.endMinute > work.startMinute &&
                work.startMinute <= meal.startMinute &&
                work.endMinute >= meal.endMinute &&
                work.endMinute - work.startMinute > meal.endMinute - meal.startMinute
        }
        if (index < 0) return@forEach
        val work = pending.removeAt(index)
        val pieces = buildList {
            if (meal.startMinute > work.startMinute) {
                add(work.copy(id = work.id + "-before", startMinute = work.startMinute, endMinute = meal.startMinute))
            }
            if (work.endMinute > meal.endMinute) {
                add(work.copy(id = work.id + "-after", startMinute = meal.endMinute, endMinute = work.endMinute))
            }
        }
        pending.addAll(index, pieces)
    }
    return pending.sortedBy { it.startMinute }
}

fun occursOn(rule: ScheduleInterval, date: LocalDate): Boolean {
    val iso = date.toString()
    if (iso in rule.exceptionDates) return false
    if (rule.localDate != null) return rule.localDate == iso
    val day = ScheduleWeekday.fromIso(date.dayOfWeek)
    return rule.weekdaysMask and day.bit != 0
}

fun segmentsOn(date: LocalDate, rules: List<ScheduleInterval>): List<DaySegment> {
    val previous = date.minus(1, DateTimeUnit.DAY)
    return rules.flatMap { rule ->
        buildList {
            if (rule.endMinute == 0 && rule.startMinute > 0 && occursOn(rule, date)) {
                add(segment(rule, rule.startMinute, 24 * 60, overnightTail = false))
            } else if (rule.endMinute > rule.startMinute && occursOn(rule, date)) {
                add(segment(rule, rule.startMinute, rule.endMinute, overnightTail = false))
            } else if (rule.endMinute in 1 until rule.startMinute) {
                if (occursOn(rule, date)) add(segment(rule, rule.startMinute, 24 * 60, overnightTail = false))
                if (occursOn(rule, previous)) add(segment(rule, 0, rule.endMinute, overnightTail = true))
            }
        }
    }.sortedWith(compareBy({ it.startMinute }, { it.title }))
}

private fun segment(rule: ScheduleInterval, start: Int, end: Int, overnightTail: Boolean) = DaySegment(
    intervalId = rule.id,
    title = rule.title,
    category = rule.category,
    startMinute = start,
    endMinute = end,
    overnightTail = overnightTail,
)

fun rangesOverlap(startA: Int, endA: Int, startB: Int, endB: Int): Boolean = startA < endB && startB < endA

fun conflictingIds(existing: List<ScheduleInterval>, incoming: List<ScheduleInterval>): Set<String> {
    val hits = mutableSetOf<String>()
    incoming.forEach { draft ->
        existing.forEach { rule ->
            if (rule.id.isNotBlank() && rule.id == draft.id) return@forEach
            if (coversOverlap(rule, draft)) hits += rule.id
        }
    }
    return hits
}

private fun coversOverlap(left: ScheduleInterval, right: ScheduleInterval): Boolean {
    val days = mutableSetOf<LocalDate>()
    left.localDate?.let { runCatching { LocalDate.parse(it) }.getOrNull() }?.let(days::add)
    right.localDate?.let { runCatching { LocalDate.parse(it) }.getOrNull() }?.let(days::add)
    if (left.localDate == null || right.localDate == null) {
        val anchor = LocalDate(2026, 1, 5)
        weekDates(anchor).forEach(days::add)
    }
    return days.any { date ->
        val leftParts = segmentsOn(date, listOf(left))
        val rightParts = segmentsOn(date, listOf(right))
        leftParts.any { a -> rightParts.any { b -> rangesOverlap(a.startMinute, a.endMinute, b.startMinute, b.endMinute) } }
    }
}

const val SCHEDULE_TITLE_MAX = 40
const val SCHEDULE_DRAFT_MAX = 32
const val SCHEDULE_PHRASE_MAX = 1000
const val TEMPLATE_START_MINUTE = 7 * 60
const val TEMPLATE_END_MINUTE = 22 * 60

fun fitsTemplateWindow(startMinute: Int, endMinute: Int): Boolean =
    startMinute >= TEMPLATE_START_MINUTE &&
        endMinute <= TEMPLATE_END_MINUTE &&
        endMinute > startMinute

fun isFixedWeeklyTemplate(interval: ScheduleInterval): Boolean =
    interval.localDate.isNullOrBlank() &&
        ScheduleWeekday.fromMask(interval.weekdaysMask).isNotEmpty() &&
        fitsTemplateWindow(interval.startMinute, interval.endMinute)

/**
 * Reason a new or confirmed block cannot join the fixed week.
 * Dated rows and times outside 06:00–22:00 stay stored; they are not rewritten here.
 */
fun templateBlockReason(interval: ScheduleInterval): String? {
    validateInterval(interval)?.let { return it }
    if (!interval.localDate.isNullOrBlank()) return "dated"
    if (ScheduleWeekday.fromMask(interval.weekdaysMask).isEmpty()) return "when"
    if (!fitsTemplateWindow(interval.startMinute, interval.endMinute)) return "window"
    return null
}

fun templateSegments(day: ScheduleWeekday, rules: List<ScheduleInterval>): List<DaySegment> =
    rules.filter { isFixedWeeklyTemplate(it) && it.weekdaysMask and day.bit != 0 }
        .map {
            DaySegment(
                intervalId = it.id,
                title = it.title,
                category = it.category,
                startMinute = it.startMinute,
                endMinute = it.endMinute,
                overnightTail = false,
            )
        }
        .sortedWith(compareBy({ it.startMinute }, { it.title }))

fun validateInterval(interval: ScheduleInterval): String? {
    val title = interval.title.trim()
    if (title.isEmpty()) return "title"
    if (title.length > SCHEDULE_TITLE_MAX) return "title"
    if (interval.startMinute !in 0..1439 || interval.endMinute !in 0..1439) return "time"
    if (interval.endMinute == interval.startMinute) return "time"
    val date = interval.localDate
    val dated = !date.isNullOrBlank()
    val weekly = interval.weekdaysMask != 0
    if (dated == weekly) return "when"
    if (date != null && date.isNotBlank() && runCatching { LocalDate.parse(date) }.isFailure) return "date"
    if (!dated && ScheduleWeekday.fromMask(interval.weekdaysMask).isEmpty()) return "when"
    return null
}

fun validateDraft(events: List<ScheduleInterval>): String? {
    if (events.isEmpty() || events.size > SCHEDULE_DRAFT_MAX) return "size"
    return events.firstNotNullOfOrNull(::validateInterval)
}
