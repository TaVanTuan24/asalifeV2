package io.github.tavantuan24.asalife.domain.chat

import io.github.tavantuan24.asalife.domain.alarm.AlarmLimits
import io.github.tavantuan24.asalife.domain.alarm.WeekdayMask
import io.github.tavantuan24.asalife.domain.model.Alarm
import io.github.tavantuan24.asalife.domain.model.AlarmDraft
import io.github.tavantuan24.asalife.domain.model.SaveAlarmResult
import io.github.tavantuan24.asalife.domain.repository.AlarmRepository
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
sealed interface ChatAlarmAction {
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

/** The card's text, written by the app from exactly what will be saved. */
data class ChatAlarmCard(val title: String, val detail: String)

fun chatAlarmCard(action: ChatAlarmAction): ChatAlarmCard = when (action) {
    is ChatAlarmAction.Create -> ChatAlarmCard("Báo thức mới", alarmLine(action.hour, action.minute, action.weekdays, action.label))
    is ChatAlarmAction.Update -> {
        val before = action.target
        val after = alarmLine(action.hour, action.minute, action.weekdays, action.label)
        val onlySwitch = action.label == before.label && action.hour == before.hour &&
            action.minute == before.minute && action.weekdays == before.weekdays
        when {
            onlySwitch && action.enabled -> ChatAlarmCard("Bật báo thức", after)
            onlySwitch -> ChatAlarmCard("Tắt báo thức", after)
            else -> ChatAlarmCard("Sửa báo thức", "${alarmLine(before.hour, before.minute, before.weekdays, before.label)} → $after")
        }
    }
    is ChatAlarmAction.Delete -> with(action.target) { ChatAlarmCard("Xoá báo thức", alarmLine(hour, minute, weekdays, label)) }
}

private fun alarmLine(hour: Int, minute: Int, weekdays: Int, label: String): String =
    "${hour.toString().padStart(2, '0')}:${minute.toString().padStart(2, '0')} · ${WeekdayMask.shortLabel(weekdays)} · $label"

enum class ChatActionOutcome { SAVED, NEEDS_EXACT_ALARM, LIMIT, GONE, FAILED }

/** Saves a confirmed card through the same paths as the Báo thức screen. */
class ChatActionApplier(
    private val alarms: AlarmRepository,
    private val reschedule: RescheduleAllAlarmsUseCase,
    private val scheduler: AlarmScheduler,
    private val permissions: AlarmPermissionMonitor,
) {
    suspend fun apply(action: ChatAlarmAction): ChatActionOutcome = try {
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
            ChatActionOutcome.SAVED
        }
        SaveAlarmResult.LimitReached -> ChatActionOutcome.LIMIT
        SaveAlarmResult.Invalid, SaveAlarmResult.MissingProfile -> ChatActionOutcome.FAILED
    }
}
