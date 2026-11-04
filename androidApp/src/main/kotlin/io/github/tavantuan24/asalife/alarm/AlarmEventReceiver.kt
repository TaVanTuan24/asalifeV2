package io.github.tavantuan24.asalife.alarm

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import io.github.tavantuan24.asalife.AsaLifeApplication
import io.github.tavantuan24.asalife.domain.alarm.formatClock
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.datetime.toLocalDateTime

class AlarmEventReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val pending = goAsync()
        val app = context.applicationContext as? AsaLifeApplication
        if (app == null) {
            pending.finish()
            return
        }
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val container = app.appContainer
                val report = container.rescheduleAlarms?.invoke() ?: return@launch
                val zone = container.timeEnvironment.snapshot().zone
                report.missed.forEach { miss ->
                    val local = miss.scheduledAt.toLocalDateTime(zone)
                    AlarmNotifier(context).missed(formatClock(local.hour, local.minute))
                }
            } finally {
                pending.finish()
            }
        }
    }
}
