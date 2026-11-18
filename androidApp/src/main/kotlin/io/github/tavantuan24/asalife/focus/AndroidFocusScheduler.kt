package io.github.tavantuan24.asalife.focus

import android.content.Context
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import io.github.tavantuan24.asalife.platform.FocusScheduler
import java.util.concurrent.TimeUnit

/** One WorkManager job that settles the session and says it is done. Best effort: the timer works without it. */
class AndroidFocusScheduler(private val context: Context) : FocusScheduler {
    override fun schedule(delayMillis: Long) {
        runCatching {
            val request = OneTimeWorkRequestBuilder<FocusWorker>()
                .setInitialDelay(delayMillis.coerceAtLeast(0L), TimeUnit.MILLISECONDS)
                .build()
            WorkManager.getInstance(context).enqueueUniqueWork(UNIQUE_WORK, ExistingWorkPolicy.REPLACE, request)
        }
    }

    override fun cancel() {
        runCatching { WorkManager.getInstance(context).cancelUniqueWork(UNIQUE_WORK) }
    }

    companion object {
        const val UNIQUE_WORK = "asa_focus_done"
    }
}
