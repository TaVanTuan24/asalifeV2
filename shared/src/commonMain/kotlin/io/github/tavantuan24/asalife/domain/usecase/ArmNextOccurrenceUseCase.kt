package io.github.tavantuan24.asalife.domain.usecase

import io.github.tavantuan24.asalife.domain.model.Alarm
import io.github.tavantuan24.asalife.domain.repository.AlarmRepository
import io.github.tavantuan24.asalife.platform.AlarmScheduler

/**
 * Arms the following occurrence after a fire, dismiss, timeout, or a
 * finished one-shot. [AlarmScheduler.schedule] replaces only the fire
 * PendingIntent, so a pending snooze is left in place. A one-shot cancels
 * the fire and the ring timeout.
 */
class ArmNextOccurrenceUseCase(
    private val alarms: AlarmRepository,
    private val scheduler: AlarmScheduler,
) {
    suspend fun invoke(alarmId: String): Alarm? {
        val next = alarms.advanceAfterOccurrence(alarmId)
        if (next == null) {
            scheduler.cancelFireOnly(alarmId)
            return null
        }
        scheduler.schedule(next.toRule())
        return next
    }
}
