package io.github.tavantuan24.asalife.focus

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.SystemClock
import android.view.View
import android.widget.RemoteViews
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import io.github.tavantuan24.asalife.MainActivity
import io.github.tavantuan24.asalife.R
import io.github.tavantuan24.asalife.domain.focus.FocusPolicy
import io.github.tavantuan24.asalife.domain.focus.FocusSession
import io.github.tavantuan24.asalife.platform.FocusNotice

/**
 * The running/paused focus notice on the lock screen and in the shade (mockup 1B). It shares
 * the done notice's id, so "done" replaces it in place. While running, a non-wakeup alarm
 * refreshes the progress bar about once a minute; it fires only when the phone is awake anyway.
 */
class AndroidFocusNotice(private val context: Context) : FocusNotice {
    override fun show(session: FocusSession, nowMillis: Long) {
        val manager = NotificationManagerCompat.from(context)
        if (!manager.areNotificationsEnabled()) {
            stopTick()
            return
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            context.getSystemService(NotificationManager::class.java).createNotificationChannel(
                NotificationChannel(CHANNEL_ID, context.getString(R.string.focus_live_channel), NotificationManager.IMPORTANCE_LOW),
            )
        }
        val remaining = FocusPolicy.remaining(session, nowMillis)
        val elapsed = FocusPolicy.elapsed(session, nowMillis).coerceAtMost(FocusPolicy.DURATION_MILLIS)
        val title = if (session.running) {
            context.getString(R.string.focus_running_title)
        } else {
            context.getString(R.string.focus_paused_title, formatRemaining(remaining))
        }
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle(title)
            .setContentText(context.getString(R.string.focus_cheer))
            .setStyle(NotificationCompat.DecoratedCustomViewStyle())
            .setCustomContentView(running(R.layout.notification_focus_small, title, session.running, remaining, elapsed))
            .setCustomBigContentView(running(R.layout.notification_focus_big, title, session.running, remaining, elapsed))
            .setOngoing(session.running)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setShowWhen(false)
            .setCategory(NotificationCompat.CATEGORY_PROGRESS)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setContentIntent(openApp(context))
            .build()
        try {
            manager.notify(FocusDoneReceiver.NOTIFICATION_ID, notification)
        } catch (_: SecurityException) {
            stopTick()
            return
        }
        if (session.running) startTick() else stopTick()
    }

    override fun clear() {
        NotificationManagerCompat.from(context).cancel(FocusDoneReceiver.NOTIFICATION_ID)
        stopTick()
    }

    private fun running(layout: Int, title: String, running: Boolean, remaining: Long, elapsed: Long) =
        RemoteViews(context.packageName, layout).apply {
            setTextViewText(R.id.focus_title, title)
            setChronometer(R.id.focus_chrono, SystemClock.elapsedRealtime() + remaining, null, running)
            setChronometerCountDown(R.id.focus_chrono, true)
            setViewVisibility(R.id.focus_chrono, if (running) View.VISIBLE else View.GONE)
            setProgressBar(R.id.focus_progress, FocusPolicy.DURATION_MILLIS.toInt(), elapsed.toInt(), false)
            if (layout == R.layout.notification_focus_big) setTextViewText(R.id.focus_line, context.getString(R.string.focus_cheer))
        }

    private fun startTick() {
        val alarms = context.getSystemService(AlarmManager::class.java) ?: return
        alarms.setRepeating(AlarmManager.RTC, System.currentTimeMillis() + TICK_MILLIS, TICK_MILLIS, tick(PendingIntent.FLAG_UPDATE_CURRENT) ?: return)
    }

    private fun stopTick() {
        tick(PendingIntent.FLAG_NO_CREATE)?.let { context.getSystemService(AlarmManager::class.java)?.cancel(it) }
    }

    private fun tick(flag: Int): PendingIntent? =
        PendingIntent.getBroadcast(context, TICK_REQUEST_CODE, Intent(context, FocusTickReceiver::class.java), flag or PendingIntent.FLAG_IMMUTABLE)

    companion object {
        const val CHANNEL_ID = "asa_focus_live"
        const val TICK_REQUEST_CODE = 8_302
        private const val TICK_MILLIS = 60_000L

        /** "18:24"; seconds are floored so it never shows more time than is left. */
        internal fun formatRemaining(millis: Long): String {
            val seconds = millis.coerceAtLeast(0L) / 1_000L
            return "%02d:%02d".format(seconds / 60L, seconds % 60L)
        }

        internal fun openApp(context: Context): PendingIntent =
            PendingIntent.getActivity(
                context,
                FocusDoneReceiver.NOTIFICATION_ID,
                Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
    }
}
