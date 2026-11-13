package io.github.tavantuan24.asalife.alarm

import android.content.Context
import android.content.Intent

/**
 * The ring this process is playing right now. With notifications off the ring
 * notification is hidden, so opening the app is the only way to reach the
 * ringing screen; [MainActivity] reads this on resume and opens it.
 */
internal object AlarmRingingNow {
    data class Ring(val alarmId: String, val scheduledAt: Long)

    @Volatile
    private var ring: Ring? = null

    fun current(): Ring? = ring

    fun set(alarmId: String, scheduledAt: Long) {
        ring = Ring(alarmId, scheduledAt)
    }

    /** Clears only that alarm's ring, so a stale stop never hides a newer ring. */
    fun clear(alarmId: String) {
        if (ring?.alarmId == alarmId) ring = null
    }

    fun clearAll() {
        ring = null
    }

    fun ringingScreen(context: Context, ring: Ring): Intent =
        Intent(context, AlarmRingingActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(AlarmIntents.EXTRA_ALARM_ID, ring.alarmId)
            putExtra(AlarmIntents.EXTRA_SCHEDULED_AT, ring.scheduledAt)
        }
}
