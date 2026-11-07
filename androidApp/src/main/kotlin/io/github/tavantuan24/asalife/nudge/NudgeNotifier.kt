package io.github.tavantuan24.asalife.nudge

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import io.github.tavantuan24.asalife.R
import io.github.tavantuan24.asalife.domain.nudge.NudgeKind

class NudgeNotifier(private val context: Context) {
    fun post(kind: NudgeKind): Boolean {
        if (!NotificationManagerCompat.from(context).areNotificationsEnabled()) return false
        ensureChannel()
        val notification = NotificationCompat.Builder(context, NudgeIntents.CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle(context.getString(title(kind)))
            .setContentText(context.getString(body(kind)))
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)
            .setContentIntent(NudgeIntents.contentPending(context, kind))
            .build()
        return try {
            NotificationManagerCompat.from(context).notify(id(kind), notification)
            true
        } catch (_: SecurityException) {
            false
        }
    }

    private fun ensureChannel() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(NotificationManager::class.java)
        val channel = NotificationChannel(
            NudgeIntents.CHANNEL_ID,
            context.getString(R.string.nudge_channel),
            NotificationManager.IMPORTANCE_DEFAULT,
        )
        manager.createNotificationChannel(channel)
    }

    private fun id(kind: NudgeKind): Int = 8_100 + kind.ordinal

    private fun title(kind: NudgeKind): Int = when (kind) {
        NudgeKind.WATER -> R.string.nudge_water_title
        NudgeKind.LUNCH_SHARE -> R.string.nudge_lunch_title
        NudgeKind.EOD_SHARE -> R.string.nudge_eod_title
    }

    private fun body(kind: NudgeKind): Int = when (kind) {
        NudgeKind.WATER -> R.string.nudge_water_body
        NudgeKind.LUNCH_SHARE -> R.string.nudge_lunch_body
        NudgeKind.EOD_SHARE -> R.string.nudge_eod_body
    }
}
