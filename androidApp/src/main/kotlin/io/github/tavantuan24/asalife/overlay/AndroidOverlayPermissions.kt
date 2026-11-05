package io.github.tavantuan24.asalife.overlay

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.app.NotificationManagerCompat
import io.github.tavantuan24.asalife.platform.OverlayPermissionMonitor
import io.github.tavantuan24.asalife.platform.OverlayPermissionSnapshot

class AndroidOverlayPermissions(
    private val context: Context,
) : OverlayPermissionMonitor {
    var host: Activity? = null

    override fun current(): OverlayPermissionSnapshot = OverlayPermissionSnapshot(
        canDrawOverlays = Settings.canDrawOverlays(context),
        notificationsEnabled = NotificationManagerCompat.from(context).areNotificationsEnabled(),
    )

    override fun openOverlaySettings() {
        val intent = Intent(
            Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
            Uri.parse("package:${context.packageName}"),
        )
        val activity = host
        if (activity == null) {
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            runCatching { context.startActivity(intent) }
        } else {
            runCatching { activity.startActivity(intent) }
        }
    }

    override fun requestNotifications() {
        val activity = host ?: return
        if (Build.VERSION.SDK_INT < 33) return
        if (NotificationManagerCompat.from(context).areNotificationsEnabled()) return
        activity.requestPermissions(arrayOf(android.Manifest.permission.POST_NOTIFICATIONS), REQUEST_NOTIFICATIONS)
    }

    companion object {
        const val REQUEST_NOTIFICATIONS = 4201
    }
}
