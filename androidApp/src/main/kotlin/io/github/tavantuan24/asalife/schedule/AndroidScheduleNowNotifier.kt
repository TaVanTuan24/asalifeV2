package io.github.tavantuan24.asalife.schedule

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import io.github.tavantuan24.asalife.MainActivity
import io.github.tavantuan24.asalife.R
import io.github.tavantuan24.asalife.domain.alarm.formatClock
import io.github.tavantuan24.asalife.domain.overlay.BubbleRoutes
import io.github.tavantuan24.asalife.domain.schedule.ScheduleNowLine
import io.github.tavantuan24.asalife.platform.ScheduleNowNotifier
import kotlin.time.Instant

/**
 * The quiet "Lịch đến 13:45 · tiếp theo 14:00" line (mockup 3B). Block names only in the private
 * version; the lock screen gets times. One non-wakeup alarm redraws it at the next boundary.
 */
class AndroidScheduleNowNotifier(private val context: Context) : ScheduleNowNotifier {
    override fun post(line: ScheduleNowLine?, refreshAt: Instant) {
        refresh(PendingIntent.FLAG_UPDATE_CURRENT)?.let {
            // Non-wakeup with a bounded window: set() may be delivered up to an hour late.
            context.getSystemService(AlarmManager::class.java)?.setWindow(AlarmManager.RTC, refreshAt.toEpochMilliseconds(), REFRESH_WINDOW_MILLIS, it)
        }
        val manager = NotificationManagerCompat.from(context)
        if (line == null) {
            manager.cancel(NOTIFICATION_ID)
            return
        }
        if (!manager.areNotificationsEnabled()) return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            // DEFAULT, not LOW: silent notices are hidden from the lock screen by default.
            context.getSystemService(NotificationManager::class.java).createNotificationChannel(
                NotificationChannel(CHANNEL_ID, context.getString(R.string.schedule_now_channel), NotificationManager.IMPORTANCE_DEFAULT)
                    .apply {
                        setSound(null, null)
                        enableVibration(false)
                    },
            )
        }
        fun builder(text: String) = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_menu_my_calendar)
            .setContentText(text)
            .setShowWhen(false)
        val public = builder(scheduleNowPublicText(context, line)).build()
        val notification = builder(scheduleNowPrivateText(context, line))
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setCategory(NotificationCompat.CATEGORY_STATUS)
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
            .setPublicVersion(public)
            .setContentIntent(openSchedule())
            .build()
        try {
            manager.notify(NOTIFICATION_ID, notification)
        } catch (_: SecurityException) {
        }
    }

    override fun stop() {
        NotificationManagerCompat.from(context).cancel(NOTIFICATION_ID)
        refresh(PendingIntent.FLAG_NO_CREATE)?.let { context.getSystemService(AlarmManager::class.java)?.cancel(it) }
    }

    private fun refresh(flag: Int): PendingIntent? =
        PendingIntent.getBroadcast(context, REQUEST_CODE, Intent(context, ScheduleNowReceiver::class.java), flag or PendingIntent.FLAG_IMMUTABLE)

    private fun openSchedule(): PendingIntent =
        PendingIntent.getActivity(
            context,
            NOTIFICATION_ID,
            Intent(context, MainActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
                .putExtra(BubbleRoutes.EXTRA, BubbleRoutes.SCHEDULE),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

    companion object {
        const val CHANNEL_ID = "asa_schedule_now"
        const val NOTIFICATION_ID = 8_401
        const val REQUEST_CODE = 8_402
        private const val REFRESH_WINDOW_MILLIS = 10 * 60_000L
    }
}

private fun clock(minute: Int): String = (minute % (24 * 60)).let { formatClock(it / 60, it % 60) }

private fun titles(list: List<String>): String = list.joinToString(" · ")

/** Times only: what a locked phone that hides sensitive content shows. */
internal fun scheduleNowPublicText(context: Context, line: ScheduleNowLine): String {
    val end = line.endMinute
    val next = line.nextStart
    return when {
        end == null -> context.getString(R.string.schedule_now_next, clock(next ?: 0))
        next == null -> context.getString(R.string.schedule_now_until_last, clock(end))
        else -> context.getString(R.string.schedule_now_until_next, clock(end), clock(next))
    }
}

internal fun scheduleNowPrivateText(context: Context, line: ScheduleNowLine): String {
    val end = line.endMinute
    val next = line.nextStart
    return when {
        end == null -> context.getString(R.string.schedule_now_p_next, titles(line.nextTitles), clock(next ?: 0))
        next == null -> context.getString(R.string.schedule_now_p_until_last, titles(line.currentTitles), clock(end))
        else -> context.getString(R.string.schedule_now_p_until_next, titles(line.currentTitles), clock(end), titles(line.nextTitles), clock(next))
    }
}
