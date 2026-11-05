package io.github.tavantuan24.asalife.domain.usecase

import io.github.tavantuan24.asalife.domain.repository.AlarmRepository
import io.github.tavantuan24.asalife.domain.repository.RescheduleReport
import io.github.tavantuan24.asalife.platform.AlarmScheduler
import kotlin.time.Instant

class RescheduleAllAlarmsUseCase(
    private val alarms: AlarmRepository,
    private val scheduler: AlarmScheduler,
) {
    suspend fun invoke(
        activeAlarmId: String? = null,
        activeScheduledAt: Instant? = null,
    ): RescheduleReport {
        val report = alarms.reschedule(activeAlarmId, activeScheduledAt)
        report.cancelled.forEach { alarmId -> scheduler.cancel(alarmId) }
        report.armed.forEach { alarm -> scheduler.schedule(alarm.toRule()) }
        report.snoozes.forEach { session ->
            val until = session.snoozeUntil ?: return@forEach
            scheduler.scheduleSnooze(
                session.alarmId,
                until.toEpochMilliseconds(),
                session.scheduledAt.toEpochMilliseconds(),
            )
        }
        return report
    }
}
