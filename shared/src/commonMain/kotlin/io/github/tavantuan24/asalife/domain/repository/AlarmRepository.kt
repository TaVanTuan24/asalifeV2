package io.github.tavantuan24.asalife.domain.repository

import io.github.tavantuan24.asalife.domain.alarm.AlarmSession
import io.github.tavantuan24.asalife.domain.alarm.ClaimAlarmRewardResult
import io.github.tavantuan24.asalife.domain.alarm.MissedOccurrence
import io.github.tavantuan24.asalife.domain.model.Alarm
import io.github.tavantuan24.asalife.domain.model.AlarmDraft
import io.github.tavantuan24.asalife.domain.model.SaveAlarmResult
import kotlin.time.Instant
import kotlinx.coroutines.flow.Flow
import kotlinx.datetime.LocalDate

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

    /**
     * [claimDate] is the local day that earns the wake reward. A deferred
     * Direct Boot dismiss passes the day of the dismiss, not the unlock day.
     * [decidedAt] is the instant of that dismiss. The 10 minute ring limit
     * is measured against it.
     */
    suspend fun dismissAndClaim(
        sessionId: String,
        claimDate: LocalDate? = null,
        decidedAt: Instant? = null,
    ): ClaimAlarmRewardResult

    suspend fun timeout(sessionId: String, now: Instant): ClaimAlarmRewardResult

    /**
     * [activeAlarmId] and [activeScheduledAt] are the occurrence ringing
     * right now. That occurrence is not a miss, and its one-shot stays
     * enabled until dismiss or timeout.
     */
    suspend fun reschedule(
        activeAlarmId: String? = null,
        activeScheduledAt: Instant? = null,
    ): RescheduleReport

    /**
     * Moves a repeating alarm to its next future instant. A one-shot is
     * disabled and the result is null, so the caller cancels only the fire.
     */
    suspend fun advanceAfterOccurrence(alarmId: String): Alarm?

    suspend fun ringingSessions(): List<AlarmSession>

    suspend fun snoozedSessions(): List<AlarmSession>

    suspend fun recordMiss(alarmId: String, scheduledAt: Instant): Boolean

    /** Restores a snooze that was stored before the credential database was open. */
    suspend fun recordSnooze(sessionId: String, until: Instant, count: Int): AlarmSession?
}
