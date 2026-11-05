package io.github.tavantuan24.asalife.domain.usecase

import io.github.tavantuan24.asalife.domain.alarm.AlarmSessionStateMachine
import io.github.tavantuan24.asalife.domain.alarm.DirectBootEventKind
import io.github.tavantuan24.asalife.domain.alarm.DirectBootSchedule
import io.github.tavantuan24.asalife.domain.repository.AlarmRepository
import io.github.tavantuan24.asalife.domain.time.TimeEnvironment
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant
import kotlinx.datetime.toLocalDateTime

/**
 * Replays the device-protected journal into Room. Each event key is applied
 * again without a second reward: beginRinging returns the existing session,
 * a miss insert is ignored, and the claim key is the dismiss day's date.
 */
class ApplyDirectBootJournalUseCase(
    private val alarms: AlarmRepository,
    private val claim: ClaimAlarmRewardUseCase,
    private val time: TimeEnvironment,
) {
    suspend fun invoke(schedule: DirectBootSchedule) {
        val zone = time.snapshot().zone
        schedule.events.sortedBy { it.atEpochMillis }.forEach { event ->
            val scheduledAt = Instant.fromEpochMilliseconds(event.scheduledAtEpochMillis)
            val at = Instant.fromEpochMilliseconds(event.atEpochMillis)
            val sessionId = AlarmSessionStateMachine.sessionId(event.alarmId, scheduledAt)
            when (event.kind) {
                DirectBootEventKind.FIRED ->
                    alarms.beginRinging(event.alarmId, scheduledAt, at, true)
                DirectBootEventKind.SNOOZED -> {
                    alarms.beginRinging(event.alarmId, scheduledAt, at, true)
                    val until = event.snoozeUntilEpochMillis ?: return@forEach
                    alarms.recordSnooze(sessionId, Instant.fromEpochMilliseconds(until), event.snoozeCount)
                }
                DirectBootEventKind.DISMISSED -> {
                    alarms.beginRinging(event.alarmId, scheduledAt, at, true)
                    claim.dismiss(
                        sessionId = sessionId,
                        claimDate = at.toLocalDateTime(zone).date,
                        decidedAt = at,
                    )
                }
                DirectBootEventKind.TIMED_OUT -> {
                    val started = at - AlarmSessionStateMachine.RING_TIMEOUT_MINUTES.minutes
                    alarms.beginRinging(event.alarmId, scheduledAt, started, true)
                    alarms.timeout(sessionId, at)
                }
                DirectBootEventKind.MISSED -> alarms.recordMiss(event.alarmId, scheduledAt)
            }
        }
    }
}
