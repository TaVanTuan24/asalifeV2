package io.github.tavantuan24.asalife.alarm

import android.app.Activity
import android.app.AlarmManager
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.core.app.NotificationManagerCompat
import io.github.tavantuan24.asalife.platform.AlarmPermissionMonitor
import io.github.tavantuan24.asalife.platform.AlarmPermissionSnapshot

class AndroidAlarmPermissions(
    private val context: Context,
) : AlarmPermissionMonitor {
    var host: Activity? = null

    override fun current(): AlarmPermissionSnapshot {
        val notifications = NotificationManagerCompat.from(context).areNotificationsEnabled()
        val exact = if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) {
            true
        } else {
            context.getSystemService(AlarmManager::class.java).canScheduleExactAlarms()
        }
        val fullScreen = if (Build.VERSION.SDK_INT < 34) {
            true
        } else {
            context.getSystemService(NotificationManager::class.java).canUseFullScreenIntent()
        }
        val battery = context.getSystemService(PowerManager::class.java)
            .isIgnoringBatteryOptimizations(context.packageName)
        return AlarmPermissionSnapshot(
            exactGranted = exact,
            notificationsEnabled = notifications,
            fullScreenIntentAllowed = fullScreen,
            batteryUnrestricted = battery,
        )
    }

    override fun openExactAlarmSettings() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return
        start(
            Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM).apply {
                data = Uri.parse("package:${context.packageName}")
            },
        )
    }

    override fun openNotificationSettings() {
        start(
            Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
            },
        )
    }

    override fun openFullScreenIntentSettings() {
        if (Build.VERSION.SDK_INT < 34) return
        start(Intent(Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT).apply {
            data = Uri.parse("package:${context.packageName}")
        })
    }

    override fun openBatterySettings() {
        start(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
    }

    override fun requestNotifications() {
        val activity = host ?: return
        if (Build.VERSION.SDK_INT < 33) return
        activity.requestPermissions(arrayOf(android.Manifest.permission.POST_NOTIFICATIONS), REQUEST_NOTIFICATIONS)
    }

    private fun start(intent: Intent) {
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        runCatching { context.startActivity(intent) }
    }

    private companion object {
        const val REQUEST_NOTIFICATIONS = 4101
    }
}
