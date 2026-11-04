package io.github.tavantuan24.asalife.domain.repository

import io.github.tavantuan24.asalife.domain.alarm.AlarmSession
import io.github.tavantuan24.asalife.domain.alarm.ClaimAlarmRewardResult
import io.github.tavantuan24.asalife.domain.alarm.MissedOccurrence
import io.github.tavantuan24.asalife.domain.model.Alarm
import io.github.tavantuan24.asalife.domain.model.AlarmDraft
import io.github.tavantuan24.asalife.domain.model.SaveAlarmResult
import kotlin.time.Instant
import kotlinx.coroutines.flow.Flow

data class RescheduleReport(
    val armed: List<Alarm>,
    val cancelled: List<String>,
    val missed: List<MissedOccurrence>,
    val snoozes: List<AlarmSession>,
)

interface AlarmRepository {
    fun observe(): Flow<List<Alarm>>

    suspend fun list(): List<Alarm>

    suspend fun count(): Int

    suspend fun find(id: String): Alarm?

    suspend fun upsert(draft: AlarmDraft): SaveAlarmResult

    suspend fun setEnabled(id: String, enabled: Boolean): Alarm?

    suspend fun delete(id: String)

    suspend fun setScheduledTrigger(id: String, triggerAt: Instant?)

    suspend fun beginRinging(
        alarmId: String,
        scheduledAt: Instant,
        ringStartedAt: Instant,
        systemTriggered: Boolean,
    ): AlarmSession?

    suspend fun findSession(sessionId: String): AlarmSession?

    suspend fun snooze(sessionId: String, now: Instant): AlarmSession?

    suspend fun resumeSnooze(sessionId: String, now: Instant): AlarmSession?

    suspend fun dismissAndClaim(sessionId: String): ClaimAlarmRewardResult

    suspend fun timeout(sessionId: String, now: Instant): ClaimAlarmRewardResult

    suspend fun reschedule(): RescheduleReport
}
