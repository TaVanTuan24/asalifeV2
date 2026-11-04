package io.github.tavantuan24.asalife.platform

interface AlarmScheduler {
    suspend fun schedule(rule: AlarmRule): ScheduleResult

    /**
     * Arms the snooze fire. [originEpochMillis] is the session's original
     * scheduled instant, so the receiver resumes the same session.
     */
    suspend fun scheduleSnooze(
        alarmId: String,
        triggerAtEpochMillis: Long,
        originEpochMillis: Long = triggerAtEpochMillis,
    ): ScheduleResult

    suspend fun cancel(alarmId: String)

    fun capability(): AlarmCapability
}
