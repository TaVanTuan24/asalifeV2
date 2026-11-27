package io.github.tavantuan24.asalife.schedule

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import io.github.tavantuan24.asalife.AsaLifeApplication
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/** A block boundary passed: draws the lock-screen schedule line again and sets the next refresh. */
class ScheduleNowReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val app = context.applicationContext as? AsaLifeApplication ?: return
        // Null only when onReceive is called directly (tests), not on a system delivery.
        val pending: PendingResult? = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                runCatching { app.ownedContainer.container.scheduleNow?.refresh() }
            } finally {
                pending?.finish()
            }
        }
    }
}
