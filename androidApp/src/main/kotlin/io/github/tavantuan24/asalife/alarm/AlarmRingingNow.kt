package io.github.tavantuan24.asalife.alarm

import android.content.Context
import android.content.Intent
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Alarms this process is playing right now. With notifications off, the ring
 * notification is hidden, so the ringing screen is the only dismiss/snooze
 * control. [MainActivity] listens while it is resumed. [currentSession] is
 * the same newest session.
 *
 * A session is an alarm id plus its scheduled time. The label is not stored
 * here; it stays in credential storage.
 */
internal object AlarmRingingNow {
    data class Ring(val alarmId: String, val scheduledAt: Long)

    private val lock = Any()

    /** Oldest first. The last entry was started or updated most recently. */
    private val sessions = LinkedHashMap<String, Ring>()
    private val currentState = MutableStateFlow<Ring?>(null)
    private val listeners = ArrayList<(Ring?) -> Unit>()

    /** Newest active session, or null when nothing is ringing. */
    val currentSession: StateFlow<Ring?> = currentState.asStateFlow()

    fun current(): Ring? = currentState.value

    /** Records this occurrence and makes it current. Any other alarm stays. */
    fun set(alarmId: String, scheduledAt: Long) {
        val ring = Ring(alarmId, scheduledAt)
        val notify = synchronized(lock) {
            sessions.remove(alarmId)
            sessions[alarmId] = ring
            currentState.value = ring
            listeners.toList()
        }
        notify.forEach { it(ring) }
    }

    /**
     * Drops that occurrence only. A stop for an older scheduled time must not
     * hide a newer occurrence, and dropping the newest session leaves the
     * previous one current.
     */
    fun clear(alarmId: String, scheduledAt: Long) {
        val published = synchronized(lock) {
            val existing = sessions[alarmId] ?: return
            if (existing.scheduledAt != scheduledAt) return
            sessions.remove(alarmId)
            val next = sessions.values.lastOrNull()
            currentState.value = next
            next to listeners.toList()
        }
        published.second.forEach { it(published.first) }
    }

    fun clearAll() {
        val notify = synchronized(lock) {
            sessions.clear()
            currentState.value = null
            listeners.toList()
        }
        notify.forEach { it(null) }
    }

    /** Notified on the caller thread after each published session, including null. */
    fun addCurrentListener(listener: (Ring?) -> Unit) {
        synchronized(lock) { listeners.add(listener) }
    }

    fun removeCurrentListener(listener: (Ring?) -> Unit) {
        synchronized(lock) { listeners.remove(listener) }
    }

    fun ringingScreen(context: Context, ring: Ring): Intent =
        Intent(context, AlarmRingingActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(AlarmIntents.EXTRA_ALARM_ID, ring.alarmId)
            putExtra(AlarmIntents.EXTRA_SCHEDULED_AT, ring.scheduledAt)
        }
}
