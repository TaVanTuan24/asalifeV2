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

    /**
     * Cancels the next fire and the ring-timeout alarm. A pending snooze
     * stays armed so dismissing one occurrence cannot drop a snooze that
     * still has to ring.
     */
    suspend fun cancelFireOnly(alarmId: String) {
        cancel(alarmId)
    }

    suspend fun scheduleTimeout(
        alarmId: String,
        fireAtEpochMillis: Long,
        originEpochMillis: Long,
    ): ScheduleResult = ScheduleResult.Success(alarmId, capability(), fireAtEpochMillis)

    suspend fun cancelTimeout(alarmId: String) = Unit

    /**
     * Cancels a snooze that is still waiting. Dismiss uses this so the
     * snooze PendingIntent cannot fire after the user has already turned
     * the alarm off.
     */
    suspend fun cancelSnooze(alarmId: String) = Unit

    fun capability(): AlarmCapability
}
