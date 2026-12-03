package io.github.tavantuan24.asalife.domain.alarm

import io.github.tavantuan24.asalife.domain.schedule.DaySegment
import io.github.tavantuan24.asalife.domain.schedule.ScheduleCategory
import io.github.tavantuan24.asalife.domain.schedule.ScheduleInterval
import io.github.tavantuan24.asalife.domain.schedule.segmentsOn
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.plus

/** How Asa talks when an alarm the user set rings. She never rings on her own. */
enum class AsaRingKind {
    /** Before the day's first plan: time, name, schedule, weather, what to wear. */
    WAKE,

    /** In a daytime rest block after the day began: wake up from the nap. */
    NAP,

    /** The day is under way: a gentle reminder with the alarm's label. */
    REMIND,
}

/** [current] is the block running at the ring, [next] the first one starting after it. */
data class AsaRingMoment(
    val kind: AsaRingKind,
    val current: DaySegment? = null,
    val next: DaySegment? = null,
    /** Something was planned today before the ring, so "done for today" can be said. */
    val dayUnderWay: Boolean = false,
)

/** Reads the day's schedule at [minute] of [date] to choose how the alarm talks. */
fun asaRingMoment(date: LocalDate, minute: Int, rules: List<ScheduleInterval>): AsaRingMoment {
    val today = segmentsOn(date, rules)
    // The shortest running block is the most specific: lunch or a meeting inside a work block.
    val active = today.filter { minute >= it.startMinute && minute < it.endMinute }.minWithOrNull(
        compareBy<DaySegment> { it.endMinute - it.startMinute }.thenBy { rank(it.category) }.thenBy { it.title },
    )
    val next = today.filter { !it.overnightTail && it.category != ScheduleCategory.REST && it.startMinute > minute }
        .minWithOrNull(compareBy({ it.startMinute }, { it.title }))
    // A night-shift tail counts as started: someone still at work at 5:00 is not woken up.
    val started = today.any { it.category != ScheduleCategory.REST && it.startMinute < minute }
    val kind = when {
        today.none { it.category != ScheduleCategory.REST } ->
            if (minute in WAKE_CLOCK_START until WAKE_CLOCK_END) AsaRingKind.WAKE else AsaRingKind.REMIND
        // Ringing right at the first plan's start still wakes: "Tập thể dục 6:00" with a 6:00 alarm.
        !started -> AsaRingKind.WAKE
        active?.category == ScheduleCategory.REST && minute < NAP_END -> AsaRingKind.NAP
        else -> AsaRingKind.REMIND
    }
    return AsaRingMoment(kind, active?.takeIf { it.category != ScheduleCategory.REST }, next, dayUnderWay = started)
}

/** A reminder: the alarm's label, the block running now, and what comes next. */
fun asaReminderSpeech(
    label: String,
    hour: Int,
    minute: Int,
    name: String?,
    moment: AsaRingMoment,
    snoozed: Boolean,
): String {
    val call = name?.let { "$it ơi, " } ?: ""
    val again = if (snoozed) "tớ nhắc lại nè" else "tớ nhắc nè"
    val what = spokenLabel(label)
    val clock = asaSpokenClock(hour, minute)
    return buildString {
        append("$call$again".replaceFirstChar(Char::uppercase))
        append(if (what != null) ": $what. Bây giờ là $clock." else ", bây giờ là $clock rồi đó.")
        moment.current?.let { append(" Cậu đang trong giờ ${spokenTitle(it.title)}, tới ${endClock(it)} nha.") }
        moment.next?.let { append(" Tiếp theo, lúc ${startClock(it)} cậu có ${spokenTitle(it.title)}.") }
        if (moment.current == null && moment.next == null && moment.dayUnderWay) {
            append(" Hôm nay xong việc rồi, cậu nghỉ ngơi nha.")
        }
    }
}

/** Waking from a daytime nap: no weather, just the time and what comes next. */
fun asaNapSpeech(hour: Int, minute: Int, name: String?, moment: AsaRingMoment, snoozed: Boolean): String {
    val call = name?.let { "$it ơi, " } ?: ""
    val opening = if (snoozed) "${call}tớ gọi lần nữa nè" else "${call}dậy thôi nè, cậu nghỉ vậy là đủ rồi đó"
    return buildString {
        append(opening.replaceFirstChar(Char::uppercase))
        append(". Bây giờ là ${asaSpokenClock(hour, minute)}.")
        moment.next?.let { append(" Lúc ${startClock(it)} cậu có ${spokenTitle(it.title)} nha.") }
    }
}

/** Before the first unlock the schedule is unreadable, so these say nothing personal. */
const val ASA_REMIND_GENERIC = "Tớ nhắc cậu nè, tới giờ rồi đó."
const val ASA_REMIND_SNOOZE_GENERIC = "Tớ nhắc lại nè, tới giờ rồi đó."
const val ASA_NAP_GENERIC = "Dậy thôi cậu ơi! Tới giờ rồi đó."

/** The label is spoken only when the user wrote one. */
private fun spokenLabel(label: String): String? =
    label.replace(Regex("[<>\\p{Cntrl}]"), " ").trim().take(40).trimEnd()
        .takeIf { it.isNotEmpty() && it != AlarmLimits.DEFAULT_LABEL }

private fun spokenTitle(title: String): String =
    title.replace(Regex("[<>\\p{Cntrl}]"), " ").trim().take(65).trimEnd().ifBlank { "một mục lịch" }

private fun startClock(segment: DaySegment) = asaSpokenClock(segment.startMinute / 60, segment.startMinute % 60)

private fun endClock(segment: DaySegment): String =
    if (segment.endMinute >= 24 * 60) "nửa đêm" else asaSpokenClock(segment.endMinute / 60, segment.endMinute % 60)

private fun rank(category: ScheduleCategory): Int = when (category) {
    ScheduleCategory.WORK, ScheduleCategory.STUDY, ScheduleCategory.MEETING -> 0
    ScheduleCategory.MEAL -> 1
    ScheduleCategory.HEALTH -> 2
    ScheduleCategory.REST -> 3
}

/** A day with no plans wakes the user from 4:00 until 11:00, and reminds otherwise. */
private const val WAKE_CLOCK_START = 4 * 60
private const val WAKE_CLOCK_END = 11 * 60

/** A rest block that rings from 18:00 on is the evening, not a nap. */
private const val NAP_END = 18 * 60

/**
 * The kinds this alarm rings as over its next week, for the editor's hint.
 * A one-time alarm looks only at its next ring: today, or tomorrow once [nowMinute] passed it.
 */
fun asaRingPreview(
    hour: Int,
    minute: Int,
    weekdays: Int,
    today: LocalDate,
    nowMinute: Int,
    rules: List<ScheduleInterval>,
): Set<AsaRingKind> {
    val at = hour * 60 + minute
    val dates = if (weekdays == 0) {
        listOf(if (at > nowMinute) today else today.plus(1, DateTimeUnit.DAY))
    } else {
        (0..6).map { today.plus(it, DateTimeUnit.DAY) }.filter { WeekdayMask.matches(it, weekdays) }
    }
    return dates.map { asaRingMoment(it, at, rules).kind }.toSet()
}
