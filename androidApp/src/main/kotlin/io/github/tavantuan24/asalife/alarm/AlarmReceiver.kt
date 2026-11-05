package io.github.tavantuan24.asalife.alarm

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.content.ContextCompat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class AlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action ?: return
        if (action !in ALLOWED) return
        val alarmId = intent.getStringExtra(AlarmIntents.EXTRA_ALARM_ID) ?: return
        val scheduledAt = intent.getLongExtra(AlarmIntents.EXTRA_SCHEDULED_AT, 0L)
        if (scheduledAt <= 0L) return
        AlarmProcessStart.markBackground(alarmId, scheduledAt)
        val service = Intent(context, AlarmRingService::class.java).apply {
            this.action = action
            putExtra(AlarmIntents.EXTRA_ALARM_ID, alarmId)
            putExtra(AlarmIntents.EXTRA_SCHEDULED_AT, scheduledAt)
        }
        try {
            ContextCompat.startForegroundService(context, service)
        } catch (error: IllegalStateException) {
            val blocked = Build.VERSION.SDK_INT >= 31 &&
                error is android.app.ForegroundServiceStartNotAllowedException
            if (!blocked) throw error
            val pending = goAsync()
            CoroutineScope(Dispatchers.IO).launch {
                try {
                    runCatching { fallback(context, action, alarmId, scheduledAt) }
                } finally {
                    pending.finish()
                }
            }
        }
    }

    private suspend fun fallback(context: Context, action: String, alarmId: String, scheduledAt: Long) {
        val notifier = AlarmNotifier(context)
        when (action) {
            AlarmIntents.ACTION_DISMISS -> {
                AlarmActions.dismiss(context, alarmId, scheduledAt)
                notifier.cancel(alarmId)
            }
            AlarmIntents.ACTION_SNOOZE -> {
                AlarmActions.snooze(context, alarmId, scheduledAt)
                notifier.cancel(alarmId)
            }
            AlarmIntents.ACTION_TIMEOUT -> {
                AlarmActions.timeout(context, alarmId, scheduledAt)
                notifier.cancel(alarmId)
                notifier.notifyTimeout(alarmId, notifier.timedOut(AlarmActions.GENERIC_TITLE))
            }
            else -> {
                val started = AlarmActions.beginRing(
                    context,
                    alarmId,
                    scheduledAt,
                    resume = action == AlarmIntents.ACTION_SNOOZE_FIRE,
                )
                notifier.postFallback(
                    alarmId,
                    scheduledAt,
                    started?.label ?: AlarmActions.GENERIC_TITLE,
                    started?.clock.orEmpty(),
                    started?.showLabel ?: context.deviceUserUnlocked(),
                )
            }
        }
    }

    private companion object {
        val ALLOWED = setOf(
            AlarmIntents.ACTION_FIRE,
            AlarmIntents.ACTION_SNOOZE_FIRE,
            AlarmIntents.ACTION_DISMISS,
            AlarmIntents.ACTION_SNOOZE,
            AlarmIntents.ACTION_TIMEOUT,
        )
    }
}
