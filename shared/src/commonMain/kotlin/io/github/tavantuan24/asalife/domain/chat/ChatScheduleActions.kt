package io.github.tavantuan24.asalife.domain.chat

import io.github.tavantuan24.asalife.domain.alarm.WeekdayMask
import io.github.tavantuan24.asalife.domain.schedule.SCHEDULE_TITLE_MAX
import io.github.tavantuan24.asalife.domain.schedule.ScheduleCategory
import io.github.tavantuan24.asalife.domain.schedule.ScheduleInterval
import io.github.tavantuan24.asalife.domain.schedule.ScheduleWeekday
import io.github.tavantuan24.asalife.domain.schedule.formatMinute
import io.github.tavantuan24.asalife.domain.schedule.isFixedWeeklyTemplate
import io.github.tavantuan24.asalife.domain.schedule.occursOn
import io.github.tavantuan24.asalife.domain.schedule.parseMinute
import io.github.tavantuan24.asalife.domain.schedule.templateBlockReason
import kotlinx.datetime.LocalDate

/** A weekly block Asa may talk about. Only [ref] and the block's fields leave the phone, never its id. */
data class ChatScheduleRef(val ref: String, val interval: ScheduleInterval)

/** The blocks of the week grid, in the order the user reads them. */
fun chatScheduleRefs(rules: List<ScheduleInterval>): List<ChatScheduleRef> = rules
    .filter(::isFixedWeeklyTemplate)
    .sortedWith(compareBy({ it.weekdaysMask.takeLowestOneBit() }, { it.startMinute }, { it.title }))
    .take(CHAT_SCHEDULE_MAX)
    .mapIndexed { index, rule -> ChatScheduleRef("s${index + 1}", rule) }

const val CHAT_SCHEDULE_MAX = 40

/** A schedule change Asa offers, already checked on the phone like the editor checks it. */
sealed interface ChatScheduleAction : ChatAction {
    data class Add(val block: ScheduleInterval) : ChatScheduleAction

    data class Update(val target: ChatScheduleRef, val block: ScheduleInterval) : ChatScheduleAction

    data class Delete(val target: ChatScheduleRef) : ChatScheduleAction

    /** Leaves one date out; the other weeks keep the block. */
    data class Skip(val target: ChatScheduleRef, val date: LocalDate) : ChatScheduleAction
}

/** Turns what the server sent into a change on a known block; null when it would not pass the editor. */
fun resolveChatScheduleAction(
    type: String,
    ref: String?,
    title: String?,
    category: String?,
    days: List<String>?,
    start: String?,
    end: String?,
    date: String?,
    known: List<ChatScheduleRef>,
): ChatScheduleAction? {
    val startMinute = start?.let { parseMinute(it) ?: return null }
    val endMinute = end?.let { parseMinute(it) ?: return null }
    val kind = category?.let { name -> ScheduleCategory.entries.firstOrNull { it.name == name } ?: return null }
    val mask = days?.let { list ->
        ScheduleWeekday.maskOf(list.map { name -> ScheduleWeekday.entries.firstOrNull { it.name == name } ?: return null }.toSet())
    }
    val name = title?.replace(Regex("[<>\\p{Cntrl}]"), " ")?.trim()?.take(SCHEDULE_TITLE_MAX)?.trim()
    val target = ref?.let { r -> known.firstOrNull { it.ref == r } }
    return when (type) {
        "schedule.add" -> {
            val block = ScheduleInterval(
                title = name ?: return null,
                category = kind ?: return null,
                weekdaysMask = mask ?: return null,
                startMinute = startMinute ?: return null,
                endMinute = endMinute ?: return null,
            )
            ChatScheduleAction.Add(block).takeIf { templateBlockReason(block) == null }
        }
        "schedule.update" -> target?.let {
            val block = it.interval.copy(
                title = name ?: it.interval.title,
                category = kind ?: it.interval.category,
                weekdaysMask = mask ?: it.interval.weekdaysMask,
                startMinute = startMinute ?: it.interval.startMinute,
                endMinute = endMinute ?: it.interval.endMinute,
                ambiguous = false,
            )
            ChatScheduleAction.Update(it, block).takeIf { _ -> block != it.interval.copy(ambiguous = false) && templateBlockReason(block) == null }
        }
        "schedule.delete" -> target?.let { ChatScheduleAction.Delete(it) }
        "schedule.skip" -> target?.let {
            val day = date?.let { text -> runCatching { LocalDate.parse(text) }.getOrNull() } ?: return null
            ChatScheduleAction.Skip(it, day).takeIf { _ -> occursOn(it.interval, day) }
        }
        else -> null
    }
}

fun chatScheduleCard(action: ChatScheduleAction): ChatActionCard = when (action) {
    is ChatScheduleAction.Add -> sideCard("Thêm vào lịch", blockSide(action.block), ChatActionCard.Kind.SCHEDULE)
    is ChatScheduleAction.Update -> changeCard("Sửa lịch", blockSide(action.target.interval), blockSide(action.block), ChatActionCard.Kind.SCHEDULE)
    is ChatScheduleAction.Delete -> sideCard("Xoá khỏi lịch", blockSide(action.target.interval), ChatActionCard.Kind.SCHEDULE, destructive = true)
    is ChatScheduleAction.Skip -> with(action.target.interval) {
        val day = WeekdayMask.shortLabel(ScheduleWeekday.fromIso(action.date.dayOfWeek).bit)
        val date = "${action.date.day.toString().padStart(2, '0')}/${action.date.monthNumber.toString().padStart(2, '0')}"
        val range = "${formatMinute(startMinute)}–${formatMinute(endMinute)}"
        ChatActionCard("Nghỉ một buổi", "$day $date · $range · $title", range, null, "$day $date · $title", ChatActionCard.Kind.SCHEDULE)
    }
}

private fun blockSide(block: ScheduleInterval): CardSide = CardSide(
    "${formatMinute(block.startMinute)}–${formatMinute(block.endMinute)}",
    "${WeekdayMask.shortLabel(block.weekdaysMask)} · ${block.title} (${categoryName(block.category)})",
)

private fun categoryName(category: ScheduleCategory): String = when (category) {
    ScheduleCategory.WORK -> "Công việc"
    ScheduleCategory.STUDY -> "Học tập"
    ScheduleCategory.HEALTH -> "Sức khỏe"
    ScheduleCategory.MEAL -> "Ăn uống"
    ScheduleCategory.MEETING -> "Cuộc họp"
    ScheduleCategory.REST -> "Nghỉ ngơi"
}
