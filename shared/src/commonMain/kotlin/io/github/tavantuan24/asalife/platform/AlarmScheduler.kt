package io.github.tavantuan24.asalife.platform

interface AlarmScheduler {
    suspend fun schedule(rule: AlarmRule): ScheduleResult

    suspend fun cancel(alarmId: String)

    fun capability(): AlarmCapability
}
