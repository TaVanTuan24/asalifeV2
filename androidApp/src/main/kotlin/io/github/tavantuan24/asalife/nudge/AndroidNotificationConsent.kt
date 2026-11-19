package io.github.tavantuan24.asalife.nudge

import android.Manifest
import android.content.Context
import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.activity.result.ActivityResultLauncher
import androidx.core.app.NotificationManagerCompat
import io.github.tavantuan24.asalife.platform.NotificationConsent

class AndroidNotificationConsent(
    private val context: Context,
) : NotificationConsent {
    var launcher: ActivityResultLauncher<String>? = null
    private var pending: ((Boolean) -> Unit)? = null

    override fun granted(): Boolean = NotificationManagerCompat.from(context).areNotificationsEnabled()

    override fun canPrompt(): Boolean = Build.VERSION.SDK_INT >= 33 && launcher != null

    override fun request(onResult: (Boolean) -> Unit) {
        if (granted()) {
            onResult(true)
            return
        }
        val launch = launcher
        if (Build.VERSION.SDK_INT < 33 || launch == null) {
            if (Build.VERSION.SDK_INT < 33) openNotificationSettings()
            onResult(false)
            return
        }
        pending = onResult
        launch.launch(Manifest.permission.POST_NOTIFICATIONS)
    }

    fun onResult(granted: Boolean) {
        val callback = pending
        pending = null
        callback?.invoke(granted)
    }

    private fun openNotificationSettings() {
        val intent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
            putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }
}
