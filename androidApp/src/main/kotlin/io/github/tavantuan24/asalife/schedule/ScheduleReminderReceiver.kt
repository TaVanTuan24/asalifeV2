package io.github.tavantuan24.asalife.schedule

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import io.github.tavantuan24.asalife.AsaLifeApplication
import io.github.tavantuan24.asalife.MainActivity
import io.github.tavantuan24.asalife.R
import io.github.tavantuan24.asalife.domain.alarm.formatClock
import io.github.tavantuan24.asalife.domain.schedule.ScheduleReminderPolicy
import kotlin.time.Instant
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.datetime.toLocalDateTime

/** Posts "Học · Bắt đầu lúc 08:00" and sets the next notice. */
class ScheduleReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val app = context.applicationContext as? AsaLifeApplication ?: return
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                handle(app, intent)
            } finally {
                pending.finish()
            }
        }
    }

    companion object {
        const val EXTRA_AT = "io.github.tavantuan24.asalife.extra.SCHEDULE_AT"
        const val EXTRA_START = "io.github.tavantuan24.asalife.extra.SCHEDULE_START"
        const val EXTRA_TITLES = "io.github.tavantuan24.asalife.extra.SCHEDULE_TITLES"
        const val CHANNEL_ID = "asa_schedule"
        const val NOTIFICATION_ID = 8_400

        /** True when the notice was shown. A late one (phone off for a while) is dropped. */
        internal suspend fun handle(app: AsaLifeApplication, intent: Intent): Boolean {
            val container = app.ownedContainer.container
            val now = container.timeEnvironment.snapshot()
            val at = intent.getLongExtra(EXTRA_AT, 0L)
            val start = intent.getLongExtra(EXTRA_START, 0L)
            val titles = intent.getStringArrayExtra(EXTRA_TITLES)?.toList().orEmpty()
            val onTime = at > 0L && start > 0L && titles.isNotEmpty() &&
                now.instant.toEpochMilliseconds() - at <= ScheduleReminderPolicy.LATE_LIMIT.inWholeMilliseconds
            val shown = onTime && post(app, titles, Instant.fromEpochMilliseconds(start).toLocalDateTime(now.zone).let { formatClock(it.hour, it.minute) })
            runCatching { container.scheduleReminders?.reschedule() }
            return shown
        }

        private fun post(context: Context, titles: List<String>, clock: String): Boolean {
            if (!NotificationManagerCompat.from(context).areNotificationsEnabled()) return false
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.getSystemService(NotificationManager::class.java).createNotificationChannel(
                    NotificationChannel(CHANNEL_ID, context.getString(R.string.schedule_reminder_channel), NotificationManager.IMPORTANCE_DEFAULT),
                )
            }
            val open = PendingIntent.getActivity(
                context,
                NOTIFICATION_ID,
                Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            val body = context.getString(R.string.schedule_reminder_body, clock)
            // The lock screen shows only a generic line; block titles stay private.
            val public = NotificationCompat.Builder(context, CHANNEL_ID)
                .setSmallIcon(android.R.drawable.ic_menu_my_calendar)
                .setContentTitle(context.getString(R.string.schedule_reminder_public))
                .setContentText(body)
                .build()
            val notification = NotificationCompat.Builder(context, CHANNEL_ID)
                .setSmallIcon(android.R.drawable.ic_menu_my_calendar)
                .setContentTitle(titles.joinToString(" · "))
                .setContentText(body)
                .setCategory(NotificationCompat.CATEGORY_REMINDER)
                .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
                .setPublicVersion(public)
                .setAutoCancel(true)
                .setContentIntent(open)
                .build()
            return try {
                NotificationManagerCompat.from(context).notify(NOTIFICATION_ID, notification)
                true
            } catch (_: SecurityException) {
                false
            }
        }
    }
}
