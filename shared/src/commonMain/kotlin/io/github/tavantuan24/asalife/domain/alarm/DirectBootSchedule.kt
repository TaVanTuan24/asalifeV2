package io.github.tavantuan24.asalife.domain.alarm

import io.github.tavantuan24.asalife.domain.model.Alarm
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant
import kotlinx.datetime.TimeZone

enum class DirectBootEventKind {
    FIRED,
    DISMISSED,
    SNOOZED,
    TIMED_OUT,
    MISSED,
}

data class DirectBootAlarm(
    val id: String,
    val label: String,
    val hour: Int,
    val minute: Int,
    val weekdays: Int,
    val enabled: Boolean,
    val triggerEpochMillis: Long?,
    val speechAssetKey: String,
    val editedEpochMillis: Long,
    val snoozeUntilEpochMillis: Long?,
    val snoozeOriginEpochMillis: Long?,
    val snoozeCount: Int,
    val dismissChallenge: Boolean = false,
    val asaWakeUp: Boolean = false,
)

data class DirectBootEvent(
    val key: String,
    val alarmId: String,
    val scheduledAtEpochMillis: Long,
    val kind: DirectBootEventKind,
    val atEpochMillis: Long,
    val snoozeCount: Int,
    val snoozeUntilEpochMillis: Long?,
)

data class DirectBootSchedule(
    val alarms: List<DirectBootAlarm>,
    val events: List<DirectBootEvent>,
) {
    companion object {
        val empty = DirectBootSchedule(emptyList(), emptyList())

        fun fromRoom(alarms: List<Alarm>, snoozes: List<AlarmSession>): DirectBootSchedule {
            val snoozeByAlarm = snoozes.associateBy { it.alarmId }
            return DirectBootSchedule(
                alarms = alarms.map { alarm ->
                    val snooze = snoozeByAlarm[alarm.id]
                    DirectBootAlarm(
                        id = alarm.id,
                        // N7: the label stays in credential storage. Before unlock the UI shows a generic title.
                        label = "",
                        hour = alarm.hour,
                        minute = alarm.minute,
                        weekdays = alarm.weekdays,
                        enabled = alarm.enabled,
                        triggerEpochMillis = alarm.scheduledTriggerAt?.toEpochMilliseconds(),
                        speechAssetKey = alarm.speechAssetKey,
                        editedEpochMillis = alarm.createdOrEditedAt.toEpochMilliseconds(),
                        snoozeUntilEpochMillis = snooze?.snoozeUntil?.toEpochMilliseconds(),
                        snoozeOriginEpochMillis = snooze?.scheduledAt?.toEpochMilliseconds(),
                        snoozeCount = snooze?.snoozeCount ?: 0,
                        dismissChallenge = alarm.dismissChallenge,
                        asaWakeUp = alarm.asaWakeUp.enabled,
                    )
                },
                events = emptyList(),
            )
        }
    }
}

data class LockedBootPlan(
    val schedule: DirectBootSchedule,
    val arm: List<DirectBootAlarm>,
    val snoozes: List<DirectBootAlarm>,
    val misses: List<MissedOccurrence>,
)

object DirectBootCodec {
    fun encode(schedule: DirectBootSchedule): String = buildString {
        append("v1\n")
        schedule.alarms.forEach { alarm ->
            append("A|")
            append(enc(alarm.id))
            append('|')
            append(enc(alarm.label))
            append('|')
            append(alarm.hour)
            append('|')
            append(alarm.minute)
            append('|')
            append(alarm.weekdays)
            append('|')
            append(if (alarm.enabled) "1" else "0")
            append('|')
            append(alarm.triggerEpochMillis?.toString().orEmpty())
            append('|')
            append(enc(alarm.speechAssetKey))
            append('|')
            append(alarm.editedEpochMillis)
            append('|')
            append(alarm.snoozeUntilEpochMillis?.toString().orEmpty())
            append('|')
            append(alarm.snoozeOriginEpochMillis?.toString().orEmpty())
            append('|')
            append(alarm.snoozeCount)
            append('|')
            append(if (alarm.dismissChallenge) "1" else "0")
            append('|')
            append(if (alarm.asaWakeUp) "1" else "0")
            append('\n')
        }
        schedule.events.forEach { event ->
            append("J|")
            append(enc(event.key))
            append('|')
            append(enc(event.alarmId))
            append('|')
            append(event.scheduledAtEpochMillis)
            append('|')
            append(event.kind.name)
            append('|')
            append(event.atEpochMillis)
            append('|')
            append(event.snoozeCount)
            append('|')
            append(event.snoozeUntilEpochMillis?.toString().orEmpty())
            append('\n')
        }
    }

    fun decode(text: String): DirectBootSchedule {
        val alarms = mutableListOf<DirectBootAlarm>()
        val events = mutableListOf<DirectBootEvent>()
        text.lineSequence().forEach { raw ->
            if (raw.isBlank() || raw == "v1") return@forEach
            val parts = raw.split('|')
            when (parts.firstOrNull()) {
                "A" -> alarms += decodeAlarm(parts)
                "J" -> events += decodeEvent(parts)
            }
        }
        return DirectBootSchedule(alarms, events)
    }

    private fun decodeAlarm(parts: List<String>): DirectBootAlarm {
        require(parts.size >= 13) { "alarm row" }
        return DirectBootAlarm(
            id = dec(parts[1]),
            label = dec(parts[2]),
            hour = parts[3].toInt(),
            minute = parts[4].toInt(),
            weekdays = parts[5].toInt(),
            enabled = parts[6] == "1",
            triggerEpochMillis = parts[7].toLongOrNull(),
            speechAssetKey = dec(parts[8]),
            editedEpochMillis = parts[9].toLong(),
            snoozeUntilEpochMillis = parts[10].toLongOrNull(),
            snoozeOriginEpochMillis = parts[11].toLongOrNull(),
            snoozeCount = parts[12].toInt(),
            // Rows written before the challenge existed have 13 fields.
            dismissChallenge = parts.getOrNull(13) == "1",
            asaWakeUp = parts.getOrNull(14) == "1",
        )
    }

    private fun decodeEvent(parts: List<String>): DirectBootEvent {
        require(parts.size >= 8) { "event row" }
        return DirectBootEvent(
            key = dec(parts[1]),
            alarmId = dec(parts[2]),
            scheduledAtEpochMillis = parts[3].toLong(),
            kind = DirectBootEventKind.valueOf(parts[4]),
            atEpochMillis = parts[5].toLong(),
            snoozeCount = parts[6].toInt(),
            snoozeUntilEpochMillis = parts[7].toLongOrNull(),
        )
    }

    private fun enc(value: String): String = buildString {
        value.forEach { ch ->
            when (ch) {
                '%' -> append("%25")
                '|' -> append("%7C")
                '\n' -> append("%0A")
                '\r' -> append("%0D")
                else -> append(ch)
            }
        }
    }

    private fun dec(value: String): String {
        val out = StringBuilder()
        var index = 0
        while (index < value.length) {
            if (value[index] == '%' && index + 2 < value.length) {
                val code = value.substring(index + 1, index + 3).toIntOrNull(16)
                if (code != null) {
                    out.append(code.toChar())
                    index += 3
                    continue
                }
            }
            out.append(value[index])
            index++
        }
        return out.toString()
    }
}

object DirectBootPlanner {
    fun plan(schedule: DirectBootSchedule, now: Instant, zone: TimeZone): LockedBootPlan {
        val events = schedule.events.toMutableList()
        val updated = mutableListOf<DirectBootAlarm>()
        val arm = mutableListOf<DirectBootAlarm>()
        val snoozes = mutableListOf<DirectBootAlarm>()
        val misses = mutableListOf<MissedOccurrence>()
        schedule.alarms.forEach { alarm ->
            if (!alarm.enabled) {
                updated += alarm
                return@forEach
            }
            var current = alarm
            val snoozeUntil = current.snoozeUntilEpochMillis
            if (snoozeUntil != null && snoozeUntil <= now.toEpochMilliseconds()) {
                val origin = current.snoozeOriginEpochMillis ?: snoozeUntil
                events += event(
                    alarmId = current.id,
                    scheduledAt = origin,
                    kind = DirectBootEventKind.TIMED_OUT,
                    at = now.toEpochMilliseconds(),
                    snoozeCount = current.snoozeCount,
                    snoozeUntil = null,
                )
                current = current.copy(snoozeUntilEpochMillis = null, snoozeOriginEpochMillis = null)
            } else if (snoozeUntil != null) {
                snoozes += current
            }
            val trigger = current.triggerEpochMillis
            if (trigger != null && trigger <= now.toEpochMilliseconds()) {
                val key = missKey(current.id, trigger)
                if (events.none { it.key == key }) {
                    events += event(
                        alarmId = current.id,
                        scheduledAt = trigger,
                        kind = DirectBootEventKind.MISSED,
                        at = now.toEpochMilliseconds(),
                        snoozeCount = 0,
                        snoozeUntil = null,
                    )
                    misses += MissedOccurrence(current.id, Instant.fromEpochMilliseconds(trigger))
                }
            }
            val next = NextTriggerCalculator.nextTrigger(
                hour = current.hour,
                minute = current.minute,
                weekdays = current.weekdays,
                enabled = true,
                now = now,
                zone = zone,
            )
            val armed = current.copy(triggerEpochMillis = next?.toEpochMilliseconds())
            updated += armed
            if (next != null) arm += armed
        }
        return LockedBootPlan(
            schedule = DirectBootSchedule(updated, events.distinctBy { it.key }),
            arm = arm,
            snoozes = snoozes,
            misses = misses,
        )
    }

    private fun missKey(alarmId: String, scheduledAt: Long): String = "$alarmId:$scheduledAt:MISSED"
}

object DirectBootMutations {
    fun fire(
        schedule: DirectBootSchedule,
        alarmId: String,
        scheduledAt: Long,
        now: Instant,
        zone: TimeZone,
        resume: Boolean,
    ): DirectBootSchedule {
        val alarm = schedule.alarms.firstOrNull { it.id == alarmId } ?: return schedule
        if (resume) {
            val until = alarm.snoozeUntilEpochMillis
            if (until != null && until > now.toEpochMilliseconds()) return schedule
        }
        val fired = append(
            schedule,
            event(alarmId, scheduledAt, DirectBootEventKind.FIRED, now.toEpochMilliseconds(), alarm.snoozeCount, null),
        )
        return advance(fired, alarmId, now, zone, clearSnooze = true)
    }

    fun dismiss(
        schedule: DirectBootSchedule,
        alarmId: String,
        scheduledAt: Long,
        now: Instant,
    ): DirectBootSchedule {
        val alarm = schedule.alarms.firstOrNull { it.id == alarmId } ?: return schedule
        val marked = append(
            schedule,
            event(alarmId, scheduledAt, DirectBootEventKind.DISMISSED, now.toEpochMilliseconds(), alarm.snoozeCount, null),
        )
        return marked.copy(
            alarms = marked.alarms.map { row ->
                if (row.id != alarmId) row else row.copy(snoozeUntilEpochMillis = null, snoozeOriginEpochMillis = null)
            },
        )
    }

    fun snooze(
        schedule: DirectBootSchedule,
        alarmId: String,
        scheduledAt: Long,
        now: Instant,
    ): DirectBootSchedule {
        val alarm = schedule.alarms.firstOrNull { it.id == alarmId } ?: return schedule
        if (alarm.snoozeCount >= AlarmSessionStateMachine.MAX_SNOOZES) return schedule
        val until = (now + AlarmSessionStateMachine.SNOOZE_MINUTES.minutes).toEpochMilliseconds()
        val count = alarm.snoozeCount + 1
        val marked = append(
            schedule,
            event(alarmId, scheduledAt, DirectBootEventKind.SNOOZED, now.toEpochMilliseconds(), count, until),
        )
        return marked.copy(
            alarms = marked.alarms.map { row ->
                if (row.id != alarmId) {
                    row
                } else {
                    row.copy(
                        snoozeCount = count,
                        snoozeUntilEpochMillis = until,
                        snoozeOriginEpochMillis = scheduledAt,
                    )
                }
            },
        )
    }

    fun timeout(
        schedule: DirectBootSchedule,
        alarmId: String,
        scheduledAt: Long,
        now: Instant,
        zone: TimeZone,
    ): DirectBootSchedule {
        val alarm = schedule.alarms.firstOrNull { it.id == alarmId } ?: return schedule
        val marked = append(
            schedule,
            event(alarmId, scheduledAt, DirectBootEventKind.TIMED_OUT, now.toEpochMilliseconds(), alarm.snoozeCount, null),
        )
        return advance(marked, alarmId, now, zone, clearSnooze = true)
    }

    private fun advance(
        schedule: DirectBootSchedule,
        alarmId: String,
        now: Instant,
        zone: TimeZone,
        clearSnooze: Boolean,
    ): DirectBootSchedule = schedule.copy(
        alarms = schedule.alarms.map { row ->
            if (row.id != alarmId) return@map row
            if (row.weekdays == 0) {
                row.copy(
                    enabled = false,
                    triggerEpochMillis = null,
                    snoozeUntilEpochMillis = if (clearSnooze) null else row.snoozeUntilEpochMillis,
                    snoozeOriginEpochMillis = if (clearSnooze) null else row.snoozeOriginEpochMillis,
                )
            } else {
                val next = NextTriggerCalculator.nextTrigger(row.hour, row.minute, row.weekdays, true, now, zone)
                row.copy(
                    triggerEpochMillis = next?.toEpochMilliseconds(),
                    snoozeUntilEpochMillis = if (clearSnooze) null else row.snoozeUntilEpochMillis,
                    snoozeOriginEpochMillis = if (clearSnooze) null else row.snoozeOriginEpochMillis,
                )
            }
        },
    )

    private fun append(schedule: DirectBootSchedule, event: DirectBootEvent): DirectBootSchedule {
        if (schedule.events.any { it.key == event.key }) return schedule
        return schedule.copy(events = schedule.events + event)
    }
}

private fun event(
    alarmId: String,
    scheduledAt: Long,
    kind: DirectBootEventKind,
    at: Long,
    snoozeCount: Int,
    snoozeUntil: Long?,
): DirectBootEvent = DirectBootEvent(
    key = "$alarmId:$scheduledAt:${kind.name}",
    alarmId = alarmId,
    scheduledAtEpochMillis = scheduledAt,
    kind = kind,
    atEpochMillis = at,
    snoozeCount = snoozeCount,
    snoozeUntilEpochMillis = snoozeUntil,
)
