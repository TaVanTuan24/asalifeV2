package io.github.tavantuan24.asalife.nudge

import android.Manifest
import android.content.Context
import android.os.Build
import androidx.activity.result.ActivityResultLauncher
import androidx.core.app.NotificationManagerCompat
import io.github.tavantuan24.asalife.platform.NotificationConsent

class AndroidNotificationConsent(
    private val context: Context,
) : NotificationConsent {
    var launcher: ActivityResultLauncher<String>? = null
    private var pending: ((Boolean) -> Unit)? = null

    override fun granted(): Boolean = NotificationManagerCompat.from(context).areNotificationsEnabled()

    override fun request(onResult: (Boolean) -> Unit) {
        if (granted()) {
            onResult(true)
            return
        }
        val launch = launcher
        if (Build.VERSION.SDK_INT < 33 || launch == null) {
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
}
