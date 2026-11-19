package io.github.tavantuan24.asalife.schedule

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import io.github.tavantuan24.asalife.domain.schedule.ScheduleReminder
import io.github.tavantuan24.asalife.platform.ScheduleReminderScheduler

/** A while-idle alarm, so the notice is not held back until a Doze maintenance window. */
class AndroidScheduleReminderScheduler(private val context: Context) : ScheduleReminderScheduler {
    private val alarmManager get() = context.getSystemService(AlarmManager::class.java)

    override fun schedule(reminder: ScheduleReminder) {
        val manager = alarmManager ?: return
        val at = reminder.at.toEpochMilliseconds()
        val intent = Intent(context, ScheduleReminderReceiver::class.java)
            .putExtra(ScheduleReminderReceiver.EXTRA_AT, at)
            .putExtra(ScheduleReminderReceiver.EXTRA_START, reminder.start.toEpochMilliseconds())
            .putExtra(ScheduleReminderReceiver.EXTRA_TITLES, reminder.titles.toTypedArray())
        val pending = PendingIntent.getBroadcast(
            context,
            REQUEST_CODE,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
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
        PendingIntent.getBroadcast(
            context,
            REQUEST_CODE,
            Intent(context, ScheduleReminderReceiver::class.java),
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE,
        )?.let { alarmManager?.cancel(it) }
    }

    companion object {
        const val REQUEST_CODE = 8_401
    }
}
