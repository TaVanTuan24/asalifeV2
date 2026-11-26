package io.github.tavantuan24.asalife.focus

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import io.github.tavantuan24.asalife.AsaLifeApplication
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/** Claims the focus task when 25 minutes are up and posts "Xong 25 phút tập trung rồi!". */
class FocusDoneReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val app = context.applicationContext as? AsaLifeApplication ?: return
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                handle(app)
            } finally {
                pending.finish()
            }
        }
    }

    companion object {
        const val CHANNEL_ID = "asa_focus"
        const val NOTIFICATION_ID = 8_300

        /** True when a session finished and the notice was offered. A paused or cancelled session does nothing. */
        internal suspend fun handle(app: AsaLifeApplication): Boolean {
            val focus = app.ownedContainer.container.focus ?: return false
            val settled = runCatching { focus.settle() }.getOrNull() ?: return false
            AndroidFocusNotice.postDone(app, settled.paidXu)
            return true
        }
    }
}
