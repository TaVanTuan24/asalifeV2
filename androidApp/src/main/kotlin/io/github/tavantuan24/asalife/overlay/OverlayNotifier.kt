package io.github.tavantuan24.asalife.overlay

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat

class OverlayNotifier(private val context: Context) {
    private val manager = context.getSystemService(NotificationManager::class.java)

    fun ensureChannel() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val channel = NotificationChannel(
            OverlayIntents.CHANNEL_ID,
            "Asa nổi",
            NotificationManager.IMPORTANCE_LOW,
        ).apply {
            setShowBadge(false)
            setSound(null, null)
        }
        manager.createNotificationChannel(channel)
    }

    fun ongoing(hidden: Boolean): Notification {
        ensureChannel()
        val builder = NotificationCompat.Builder(context, OverlayIntents.CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle("Asa đang nổi")
            .setContentText(
                if (hidden) {
                    "Asa đang ẩn. Bạn có thể hiện lại hoặc tắt."
                } else {
                    "Asa đang hiện trên các ứng dụng khác."
                },
            )
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .addAction(0, "Tắt Asa nổi", serviceAction(OverlayIntents.ACTION_STOP, 1))
        if (hidden) {
            builder.addAction(0, "Hiện lại", serviceAction(OverlayIntents.ACTION_SHOW, 2))
        }
        return builder.build()
    }

    private fun serviceAction(action: String, requestCode: Int): PendingIntent {
        val intent = Intent(context, FloatingAsaService::class.java).setAction(action)
        return PendingIntent.getService(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }
}
