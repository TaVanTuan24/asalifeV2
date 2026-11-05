package io.github.tavantuan24.asalife.alarm

import kotlin.time.Instant

/**
 * Set on the main thread from a receiver or service before the application
 * posts its startup reschedule. A process started that way must not record
 * the firing occurrence as missed.
 */
object AlarmProcessStart {
    @Volatile
    var backgroundComponent: Boolean = false

    @Volatile
    var firingAlarmId: String? = null

    @Volatile
    var firingScheduledAt: Long = 0L

    fun markBackground(alarmId: String? = null, scheduledAt: Long = 0L) {
        backgroundComponent = true
        if (!alarmId.isNullOrBlank() && scheduledAt > 0L) {
            firingAlarmId = alarmId
            firingScheduledAt = scheduledAt
        }
    }

    fun clearFiring(alarmId: String) {
        if (firingAlarmId == alarmId) {
            firingAlarmId = null
            firingScheduledAt = 0L
        }
    }

    fun firing(): Pair<String?, Instant?> {
        val id = firingAlarmId ?: return null to null
        val at = firingScheduledAt
        if (at <= 0L) return id to null
        return id to Instant.fromEpochMilliseconds(at)
    }
}
