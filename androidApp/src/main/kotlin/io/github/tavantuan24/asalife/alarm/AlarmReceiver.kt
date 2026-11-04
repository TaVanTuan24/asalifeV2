package io.github.tavantuan24.asalife.alarm

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.content.ContextCompat

class AlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val alarmId = intent?.getStringExtra(AlarmIntents.EXTRA_ALARM_ID) ?: return
        val scheduledAt = intent.getLongExtra(AlarmIntents.EXTRA_SCHEDULED_AT, 0L)
        if (scheduledAt <= 0L) return
        val service = Intent(context, AlarmRingService::class.java).apply {
            action = intent.action
            putExtra(AlarmIntents.EXTRA_ALARM_ID, alarmId)
            putExtra(AlarmIntents.EXTRA_SCHEDULED_AT, scheduledAt)
        }
        try {
            ContextCompat.startForegroundService(context, service)
        } catch (error: IllegalStateException) {
            val blocked = Build.VERSION.SDK_INT >= 31 &&
                error is android.app.ForegroundServiceStartNotAllowedException
            if (!blocked) throw error
            AlarmNotifier(context).postFallback(alarmId, scheduledAt, "Báo thức")
        }
    }
}
