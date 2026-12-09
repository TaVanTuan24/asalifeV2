package io.github.tavantuan24.asalife.domain.chat

import io.github.tavantuan24.asalife.domain.alarm.AlarmLimits
import io.github.tavantuan24.asalife.domain.alarm.WeekdayMask
import io.github.tavantuan24.asalife.domain.model.Alarm
import io.github.tavantuan24.asalife.domain.model.AlarmDraft
import io.github.tavantuan24.asalife.domain.model.SaveAlarmResult
import io.github.tavantuan24.asalife.domain.repository.AlarmRepository
import io.github.tavantuan24.asalife.domain.repository.ScheduleRepository
import io.github.tavantuan24.asalife.domain.repository.ScheduleWriteResult
import io.github.tavantuan24.asalife.platform.ChatIds
import io.github.tavantuan24.asalife.domain.usecase.RescheduleAllAlarmsUseCase
import io.github.tavantuan24.asalife.platform.AlarmPermissionMonitor
import io.github.tavantuan24.asalife.platform.AlarmScheduler
import kotlin.coroutines.cancellation.CancellationException

/** An alarm Asa may talk about. Only [ref] and the alarm's fields leave the phone, never [alarmId]. */
data class ChatAlarmRef(
    val ref: String,
    val alarmId: String,
    val label: String,
    val hour: Int,
    val minute: Int,
    val weekdays: Int,
    val enabled: Boolean,
)

fun chatAlarmRefs(alarms: List<Alarm>): List<ChatAlarmRef> = alarms.take(AlarmLimits.MAX_ALARMS).mapIndexed { index, alarm ->
    ChatAlarmRef("a${index + 1}", alarm.id, alarm.label, alarm.hour, alarm.minute, alarm.weekdays, alarm.enabled)
}

/** A change Asa offers in chat, already checked on the phone. Nothing is saved until [ChatActionApplier.apply]. */
sealed interface ChatAction

sealed interface ChatAlarmAction : ChatAction {
    data class Create(val label: String, val hour: Int, val minute: Int, val weekdays: Int) : ChatAlarmAction

    data class Update(
        val target: ChatAlarmRef,
        val label: String,
        val hour: Int,
        val minute: Int,
        val weekdays: Int,
        val enabled: Boolean,
    ) : ChatAlarmAction

    data class Delete(val target: ChatAlarmRef) : ChatAlarmAction
}

private val CLOCK = Regex("""^([01]\d|2[0-3]):([0-5]\d)$""")
private val DAYS = listOf("MONDAY", "TUESDAY", "WEDNESDAY", "THURSDAY", "FRIDAY", "SATURDAY", "SUNDAY")

/** Turns what the server sent into an action on a known alarm; null when anything does not fit. */
fun resolveChatAlarmAction(
    type: String,
    ref: String?,
    time: String?,
    days: List<String>?,
    label: String?,
    enabled: Boolean?,
    known: List<ChatAlarmRef>,
): ChatAlarmAction? {
    val clock = time?.let { CLOCK.matchEntire(it) ?: return null }
    var mask: Int? = null
    days?.forEach { day ->
        val index = DAYS.indexOf(day)
        if (index < 0) return null
        mask = (mask ?: 0) or (1 shl index)
    }
    if (days != null && mask == null) mask = 0
    val name = label?.replace(Regex("[<>\\p{Cntrl}]"), " ")?.trim()?.take(40)
    val target = ref?.let { r -> known.firstOrNull { it.ref == r } }
    return when (type) {
        "alarm.create" -> clock?.let {
            ChatAlarmAction.Create(
                label = name?.ifEmpty { null } ?: AlarmLimits.DEFAULT_LABEL,
                hour = it.groupValues[1].toInt(),
                minute = it.groupValues[2].toInt(),
                weekdays = mask ?: 0,
            )
        }
        "alarm.update" -> target?.let {
            ChatAlarmAction.Update(
                target = it,
                label = name?.ifEmpty { null } ?: it.label,
                hour = clock?.groupValues?.get(1)?.toInt() ?: it.hour,
                minute = clock?.groupValues?.get(2)?.toInt() ?: it.minute,
                weekdays = mask ?: it.weekdays,
                enabled = enabled ?: it.enabled,
            ).takeIf { update -> update.changes() }
        }
        "alarm.delete" -> target?.let { ChatAlarmAction.Delete(it) }
        else -> null
    }
}

private fun ChatAlarmAction.Update.changes(): Boolean =
    label != target.label || hour != target.hour || minute != target.minute || weekdays != target.weekdays || enabled != target.enabled

/**
 * The card's text, written by the app from exactly what will be saved. [detail] is the whole
 * change in one line (read aloud by TalkBack); [time], [previousTime] and [meta] lay it out.
 */
data class ChatActionCard(
    val title: String,
    val detail: String,
    val time: String = "",
    val previousTime: String? = null,
    val meta: String = "",
    val kind: Kind = Kind.ALARM,
    val destructive: Boolean = false,
) {
    enum class Kind { ALARM, SCHEDULE }
}

/** Card parts for one side of a change: the big time and the rest of the line. */
internal data class CardSide(val time: String, val meta: String) {
    val line: String get() = "$time · $meta"
}

/** A before → after card: the old time only when it moved, the old meta only when the time did not. */
internal fun changeCard(title: String, before: CardSide, after: CardSide, kind: ChatActionCard.Kind): ChatActionCard =
    ChatActionCard(
        title = title,
        detail = "${before.line} → ${after.line}",
        time = after.time,
        previousTime = before.time.takeIf { it != after.time },
        meta = if (before.time == after.time && before.meta != after.meta) "${before.meta} → ${after.meta}" else after.meta,
        kind = kind,
    )

internal fun sideCard(title: String, side: CardSide, kind: ChatActionCard.Kind, destructive: Boolean = false): ChatActionCard =
    ChatActionCard(title, side.line, side.time, null, side.meta, kind, destructive)

fun chatActionCard(action: ChatAction): ChatActionCard = when (action) {
    is ChatAlarmAction -> chatAlarmCard(action)
    is ChatScheduleAction -> chatScheduleCard(action)
}

fun chatAlarmCard(action: ChatAlarmAction): ChatActionCard = when (action) {
    is ChatAlarmAction.Create -> sideCard("Báo thức mới", alarmSide(action.hour, action.minute, action.weekdays, action.label), ChatActionCard.Kind.ALARM)
    is ChatAlarmAction.Update -> {
        val before = action.target
        val after = alarmSide(action.hour, action.minute, action.weekdays, action.label)
        val onlySwitch = action.label == before.label && action.hour == before.hour &&
            action.minute == before.minute && action.weekdays == before.weekdays
        when {
            onlySwitch && action.enabled -> sideCard("Bật báo thức", after, ChatActionCard.Kind.ALARM)
            onlySwitch -> sideCard("Tắt báo thức", after, ChatActionCard.Kind.ALARM)
            else -> changeCard("Sửa báo thức", alarmSide(before.hour, before.minute, before.weekdays, before.label), after, ChatActionCard.Kind.ALARM)
        }
    }
    is ChatAlarmAction.Delete -> with(action.target) {
        sideCard("Xoá báo thức", alarmSide(hour, minute, weekdays, label), ChatActionCard.Kind.ALARM, destructive = true)
    }
}

private fun alarmSide(hour: Int, minute: Int, weekdays: Int, label: String): CardSide =
    CardSide("${hour.toString().padStart(2, '0')}:${minute.toString().padStart(2, '0')}", "${WeekdayMask.shortLabel(weekdays)} · $label")

enum class ChatActionOutcome { SAVED, NEEDS_EXACT_ALARM, LIMIT, GONE, FAILED }

/** Saves a confirmed card through the same paths as the Báo thức and Lịch screens. */
class ChatActionApplier(
    private val alarms: AlarmRepository,
    private val reschedule: RescheduleAllAlarmsUseCase,
    private val scheduler: AlarmScheduler,
    private val permissions: AlarmPermissionMonitor,
    private val schedule: ScheduleRepository? = null,
    private val userId: suspend () -> String = { "" },
) {
    suspend fun apply(action: ChatAction): ChatActionOutcome = when (action) {
        is ChatAlarmAction -> applyAlarm(action)
        is ChatScheduleAction -> applySchedule(action)
    }

    private suspend fun applySchedule(action: ChatScheduleAction): ChatActionOutcome = try {
        val repository = schedule ?: return ChatActionOutcome.FAILED
        val user = userId()
        suspend fun current(target: ChatScheduleRef) = repository.list(user).firstOrNull { it.id == target.interval.id }
        // Reminders and the ring-time schedule follow the repository, as after a save on the Lịch screen.
        val result = when (action) {
            is ChatScheduleAction.Add -> repository.save(user, action.block.copy(id = ChatIds.new(), exceptionDates = emptySet()))
            is ChatScheduleAction.Update -> {
                val row = current(action.target) ?: return ChatActionOutcome.GONE
                repository.save(
                    user,
                    row.copy(
                        title = action.block.title,
                        category = action.block.category,
                        weekdaysMask = action.block.weekdaysMask,
                        startMinute = action.block.startMinute,
                        endMinute = action.block.endMinute,
                        ambiguous = false,
                    ),
                )
            }
            is ChatScheduleAction.Delete -> {
                val row = current(action.target) ?: return ChatActionOutcome.GONE
                repository.delete(user, row.id)
            }
            is ChatScheduleAction.Skip -> {
                val row = current(action.target) ?: return ChatActionOutcome.GONE
                repository.skipDate(user, row.id, action.date.toString())
            }
        }
        if (result == ScheduleWriteResult.Saved) ChatActionOutcome.SAVED else ChatActionOutcome.FAILED
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (_: Exception) {
        ChatActionOutcome.FAILED
    }

    private suspend fun applyAlarm(action: ChatAlarmAction): ChatActionOutcome = try {
        when (action) {
            is ChatAlarmAction.Create -> {
                // The editor asks for exact alarms first; chat sends the user there instead of saving a late alarm.
                if (!permissions.current().exactGranted) return ChatActionOutcome.NEEDS_EXACT_ALARM
                saved(alarms.upsert(AlarmDraft(label = action.label, hour = action.hour, minute = action.minute, weekdays = action.weekdays)))
            }
            is ChatAlarmAction.Update -> {
                val existing = alarms.find(action.target.alarmId) ?: return ChatActionOutcome.GONE
                if (action.enabled && !permissions.current().exactGranted) return ChatActionOutcome.NEEDS_EXACT_ALARM
                saved(
                    alarms.upsert(
                        AlarmDraft(
                            id = existing.id,
                            label = action.label,
                            hour = action.hour,
                            minute = action.minute,
                            weekdays = action.weekdays,
                            enabled = action.enabled,
                            dismissChallenge = existing.dismissChallenge,
                            asaWakeUp = existing.asaWakeUp,
                        ),
                    ),
                )
            }
            is ChatAlarmAction.Delete -> {
                if (alarms.find(action.target.alarmId) == null) return ChatActionOutcome.GONE
                alarms.delete(action.target.alarmId)
                scheduler.cancel(action.target.alarmId)
                reschedule.invoke()
                ChatActionOutcome.SAVED
            }
        }
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (_: Exception) {
        ChatActionOutcome.FAILED
    }

    private suspend fun saved(result: SaveAlarmResult): ChatActionOutcome = when (result) {
        is SaveAlarmResult.Saved -> {
            reschedule.invoke()
            // Without notifications the alarm rings silently; ask, as the editor does on Lưu.
            if (result.alarm.enabled && !permissions.current().notificationsEnabled) permissions.requestNotifications()
            ChatActionOutcome.SAVED
        }
        SaveAlarmResult.LimitReached -> ChatActionOutcome.LIMIT
        SaveAlarmResult.Invalid, SaveAlarmResult.MissingProfile -> ChatActionOutcome.FAILED
    }
}
