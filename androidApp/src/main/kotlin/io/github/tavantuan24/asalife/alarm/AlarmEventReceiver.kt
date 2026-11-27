package io.github.tavantuan24.asalife.alarm

import android.app.AlarmManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import io.github.tavantuan24.asalife.AsaLifeApplication
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class AlarmEventReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action ?: return
        if (action !in ALLOWED) return
        AlarmProcessStart.markBackground()
        // Null only when onReceive is called directly (tests), not on a system delivery.
        val pending: PendingResult? = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                runCatching { handle(context, action) }
            } finally {
                pending?.finish()
            }
        }
    }

    private suspend fun handle(context: Context, action: String) {
        val app = context.applicationContext as? AsaLifeApplication ?: return
        if (!context.deviceUserUnlocked()) {
            if (action == Intent.ACTION_USER_UNLOCKED) return
            AlarmDirectBoot.onLockedBoot(context)
            return
        }
        app.startUnlockedWork()
        app.publishReschedule()
    }

    private companion object {
        val ALLOWED = setOf(
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_LOCKED_BOOT_COMPLETED,
            "android.intent.action.QUICKBOOT_POWERON",
            "com.htc.intent.action.QUICKBOOT_POWERON",
            Intent.ACTION_TIME_CHANGED,
            Intent.ACTION_TIMEZONE_CHANGED,
            Intent.ACTION_MY_PACKAGE_REPLACED,
            Intent.ACTION_USER_UNLOCKED,
            AlarmManager.ACTION_SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED,
        )
    }
}
