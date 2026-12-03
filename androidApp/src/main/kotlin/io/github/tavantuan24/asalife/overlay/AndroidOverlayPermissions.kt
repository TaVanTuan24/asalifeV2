package io.github.tavantuan24.asalife.overlay

import android.app.Activity
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.result.ActivityResultLauncher
import androidx.core.app.NotificationManagerCompat
import io.github.tavantuan24.asalife.platform.OverlayPermissionMonitor
import io.github.tavantuan24.asalife.platform.OverlayPermissionResult
import io.github.tavantuan24.asalife.platform.OverlayPermissionSnapshot
import kotlinx.coroutines.CompletableDeferred

class AndroidOverlayPermissions(
    private val context: Context,
) : OverlayPermissionMonitor {
    var host: Activity? = null
    var settingsLauncher: ActivityResultLauncher<Intent>? = null
    private var pending: CompletableDeferred<OverlayPermissionResult>? = null

    override fun current(): OverlayPermissionSnapshot = OverlayPermissionSnapshot(
        canDrawOverlays = Settings.canDrawOverlays(context),
        notificationsEnabled = NotificationManagerCompat.from(context).areNotificationsEnabled() &&
            context.getSystemService(NotificationManager::class.java)
                ?.getNotificationChannel(OverlayIntents.CHANNEL_ID)?.importance != NotificationManager.IMPORTANCE_NONE,
    )

    override suspend fun requestOverlayPermission(): OverlayPermissionResult {
        if (Settings.canDrawOverlays(context)) return OverlayPermissionResult.GRANTED
        val launcher = settingsLauncher ?: return OverlayPermissionResult.UNAVAILABLE
        if (pending != null) return OverlayPermissionResult.UNAVAILABLE
        val request = CompletableDeferred<OverlayPermissionResult>()
        pending = request
        val intent = Intent(
            Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
            Uri.parse("package:${context.packageName}"),
        )
        if (runCatching { launcher.launch(intent) }.isFailure) {
            pending = null
            return OverlayPermissionResult.UNAVAILABLE
        }
        return try {
            request.await()
        } finally {
            request.cancel()
        }
    }

    fun onSettingsReturned() {
        val request = pending ?: return
        pending = null
        val result = if (Settings.canDrawOverlays(context)) {
            OverlayPermissionResult.GRANTED
        } else {
            OverlayPermissionResult.DENIED
        }
        request.complete(result)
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
