package io.github.tavantuan24.asalife.focus

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import io.github.tavantuan24.asalife.platform.FocusScheduler

/**
 * One while-idle alarm at the end of the session. WorkManager waited for a Doze
 * maintenance window, so "Xong 25 phút" often never showed. Exact when the app may
 * set exact alarms (it already asks for them for its alarm clock), inexact otherwise.
 */
class AndroidFocusScheduler(private val context: Context) : FocusScheduler {
    private val alarmManager get() = context.getSystemService(AlarmManager::class.java)

    override fun schedule(delayMillis: Long) {
        val manager = alarmManager ?: return
        val at = System.currentTimeMillis() + delayMillis.coerceAtLeast(0L)
        val pending = pending(PendingIntent.FLAG_UPDATE_CURRENT) ?: return
        try {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S || manager.canScheduleExactAlarms()) {
                manager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pending)
            } else {
                manager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pending)
            }
        } catch (_: SecurityException) {
            manager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pending)
        }
    }

    override fun cancel() {
        pending(PendingIntent.FLAG_NO_CREATE)?.let { alarmManager?.cancel(it) }
    }

    private fun pending(flag: Int): PendingIntent? =
        PendingIntent.getBroadcast(
            context,
            REQUEST_CODE,
            Intent(context, FocusDoneReceiver::class.java),
            flag or PendingIntent.FLAG_IMMUTABLE,
        )

    companion object {
        const val REQUEST_CODE = 8_301
    }
}
