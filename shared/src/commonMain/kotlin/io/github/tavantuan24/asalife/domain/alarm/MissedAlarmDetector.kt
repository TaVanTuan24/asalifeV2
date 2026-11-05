package io.github.tavantuan24.asalife.domain.alarm

import kotlin.time.Instant
import kotlinx.datetime.TimeZone

data class MissedOccurrence(
    val alarmId: String,
    val scheduledAt: Instant,
)

object MissedAlarmDetector {
    const val MAX_WALK = 14

    /**
     * Occurrences at or before [now] that were armed, have no ringing session,
     * and have not already been reported. A powered-off phone does not ring
     * them later and does not create a reward session.
     */
    fun missed(
        alarmId: String,
        hour: Int,
        minute: Int,
        weekdays: Int,
        enabled: Boolean,
        armedAt: Instant?,
        now: Instant,
        zone: TimeZone,
        sessions: Set<String>,
        alreadyNotified: Set<String>,
    ): List<MissedOccurrence> {
        val start = armedAt ?: return emptyList()
        if (!enabled || start > now) return emptyList()
        val found = mutableListOf<MissedOccurrence>()
        var cursor = start
        var steps = 0
        while (cursor <= now && steps < MAX_WALK) {
            val id = AlarmSessionStateMachine.sessionId(alarmId, cursor)
            if (id !in sessions && id !in alreadyNotified) {
                found += MissedOccurrence(alarmId, cursor)
            }
            if (weekdays == 0) break
            val next = NextTriggerCalculator.nextTrigger(hour, minute, weekdays, true, cursor, zone) ?: break
            if (next <= cursor) break
            cursor = next
            steps++
        }
        return found
    }
}
