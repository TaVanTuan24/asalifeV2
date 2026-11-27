package io.github.tavantuan24.asalife.focus

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import io.github.tavantuan24.asalife.AsaLifeApplication
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/** The minute tick of a running session: posts the focus notice again with fresh progress; a swipe stops it. */
class FocusTickReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == AndroidFocusNotice.ACTION_DISMISSED) {
            AndroidFocusNotice(context.applicationContext).stopTick()
            return
        }
        val app = context.applicationContext as? AsaLifeApplication ?: return
        // Null only when onReceive is called directly (tests), not on a system delivery.
        val pending: PendingResult? = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                runCatching { app.ownedContainer.container.focus?.refreshNotice() }
            } finally {
                pending?.finish()
            }
        }
    }
}
