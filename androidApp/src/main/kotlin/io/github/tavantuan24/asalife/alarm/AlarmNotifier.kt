package io.github.tavantuan24.asalife.alarm

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.RingtoneManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import io.github.tavantuan24.asalife.domain.alarm.AlarmIds

class AlarmNotifier(private val context: Context) {
    private val manager = context.getSystemService(NotificationManager::class.java)

    fun ensureChannels() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val silent = NotificationChannel(
            AlarmIntents.CHANNEL_ALARM,
            "Báo thức",
            NotificationManager.IMPORTANCE_HIGH,
        ).apply {
            setSound(null, null)
            lockscreenVisibility = Notification.VISIBILITY_PUBLIC
        }
        val alarmUri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
        val fallback = NotificationChannel(
            AlarmIntents.CHANNEL_FALLBACK,
            "Báo thức dự phòng",
            NotificationManager.IMPORTANCE_HIGH,
        ).apply {
            setSound(
                alarmUri,
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ALARM)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build(),
            )
            lockscreenVisibility = Notification.VISIBILITY_PUBLIC
        }
        val missed = NotificationChannel(
            AlarmIntents.CHANNEL_MISSED,
            "Báo thức bị lỡ",
            NotificationManager.IMPORTANCE_DEFAULT,
        ).apply {
            setSound(null, null)
        }
        manager.createNotificationChannel(silent)
        manager.createNotificationChannel(fallback)
        manager.createNotificationChannel(missed)
    }

    fun fullScreenAllowed(): Boolean {
        if (Build.VERSION.SDK_INT < 34) return true
        return manager.canUseFullScreenIntent()
    }

    fun ringing(
        alarmId: String,
        scheduledAt: Long,
        label: String,
        fullScreen: Boolean,
        snoozeAllowed: Boolean,
        silent: Boolean,
        clock: String = "",
        showLabel: Boolean = true,
        dismissAction: Boolean = true,
    ): Notification {
        ensureChannels()
        val content = ringingActivity(alarmId, scheduledAt)
        val dismiss = serviceIntent(AlarmIntents.ACTION_DISMISS, alarmId, scheduledAt, 1)
        val title = if (showLabel) label.ifBlank { AlarmActions.GENERIC_TITLE } else AlarmActions.GENERIC_TITLE
        val detail = if (fullScreen) {
            "Đến giờ rồi"
        } else {
            "Đến giờ rồi. Có thể không hiện trên màn khóa, và có thể chỉ hiện thông báo"
        }
        val text = if (clock.isBlank()) detail else "$clock · $detail"
        val builder = NotificationCompat.Builder(
            context,
            if (silent) AlarmIntents.CHANNEL_ALARM else AlarmIntents.CHANNEL_FALLBACK,
        )
            .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
            .setContentTitle(title)
            .setContentText(text)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setOngoing(true)
            .setContentIntent(content)
        // With the tap challenge the stop lives only on the ringing screen.
        if (dismissAction) builder.addAction(0, "Tắt báo thức", dismiss)
        // No setSilent(): SystemUI suppresses the full-screen ring screen for it. CHANNEL_ALARM has no sound, the app plays its own.
        if (fullScreen) builder.setFullScreenIntent(content, true)
        if (snoozeAllowed) {
            builder.addAction(0, "Báo lại 5 phút", serviceIntent(AlarmIntents.ACTION_SNOOZE, alarmId, scheduledAt, 2))
        }
        return builder.build()
    }

    fun timedOut(label: String): Notification {
        ensureChannels()
        return NotificationCompat.Builder(context, AlarmIntents.CHANNEL_MISSED)
            .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
            .setContentTitle("Báo thức đã tự tắt")
            .setContentText(label.ifBlank { "Báo thức" })
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setAutoCancel(true)
            .setSilent(true)
            .build()
    }

    fun quiet(title: String): Notification {
        ensureChannels()
        return NotificationCompat.Builder(context, AlarmIntents.CHANNEL_ALARM)
            .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
            .setContentTitle(title.ifBlank { "Báo thức" })
            .setContentText("Đang xử lý báo thức")
            .setSilent(true)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .build()
    }

    fun missed(clock: String, key: String) {
        if (!notificationsEnabled()) return
        ensureChannels()
        val notification = NotificationCompat.Builder(context, AlarmIntents.CHANNEL_MISSED)
            .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
            .setContentTitle("Báo thức bị lỡ lúc $clock")
            .setContentText("Không kêu bù và không nhận thưởng.")
            .setAutoCancel(true)
            .setSilent(true)
            .build()
        manager.notify(AlarmIds.missedNotificationId(key), notification)
    }

    fun postFallback(
        alarmId: String,
        scheduledAt: Long,
        label: String,
        clock: String = "",
        showLabel: Boolean = true,
    ) {
        if (!notificationsEnabled()) return
        val notification = ringing(
            alarmId = alarmId,
            scheduledAt = scheduledAt,
            label = label,
            fullScreen = false,
            snoozeAllowed = true,
            silent = false,
            clock = clock,
            showLabel = showLabel,
        ).apply {
            flags = flags or Notification.FLAG_INSISTENT
        }
        manager.notify(AlarmIds.fallbackNotificationId(alarmId), notification)
    }

    fun notifyTimeout(alarmId: String, notification: Notification) {
        if (!notificationsEnabled()) return
        manager.notify(AlarmIds.timeoutNotificationId(alarmId), notification)
    }

    fun cancel(alarmId: String) {
        manager.cancel(idFor(alarmId))
        manager.cancel(fallbackId(alarmId))
    }

    fun idFor(alarmId: String): Int = AlarmIds.ringingNotificationId(alarmId)

    fun fallbackId(alarmId: String): Int = AlarmIds.fallbackNotificationId(alarmId)

    fun timeoutId(alarmId: String): Int = AlarmIds.timeoutNotificationId(alarmId)

    private fun notificationsEnabled(): Boolean =
        NotificationManagerCompat.from(context).areNotificationsEnabled()

    private fun ringingActivity(alarmId: String, scheduledAt: Long): PendingIntent {
        val intent = AlarmRingingNow.ringingScreen(context, AlarmRingingNow.Ring(alarmId, scheduledAt))
        return PendingIntent.getActivity(
            context,
            AlarmIds.requestCode("ui:$alarmId"),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    private fun serviceIntent(action: String, alarmId: String, scheduledAt: Long, salt: Int): PendingIntent {
        val intent = Intent(context, AlarmRingService::class.java).apply {
            this.action = action
            putExtra(AlarmIntents.EXTRA_ALARM_ID, alarmId)
            putExtra(AlarmIntents.EXTRA_SCHEDULED_AT, scheduledAt)
        }
        return PendingIntent.getService(
            context,
            AlarmIds.requestCode("$action:$alarmId") + salt,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }
}
