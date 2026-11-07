package io.github.tavantuan24.asalife.nudge

import android.content.Context
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkInfo
import androidx.work.WorkManager
import androidx.work.workDataOf
import io.github.tavantuan24.asalife.domain.nudge.NudgeSchedule
import io.github.tavantuan24.asalife.platform.NudgeEnqueue
import io.github.tavantuan24.asalife.platform.NudgeScheduler
import java.util.concurrent.TimeUnit

class AndroidNudgeScheduler(
    private val context: Context,
) : NudgeScheduler {
    override fun enqueue(delayMillis: Long, kind: String, policy: NudgeEnqueue) {
        val request = OneTimeWorkRequestBuilder<NudgeWorker>()
            .setInitialDelay(delayMillis.coerceAtLeast(0L), TimeUnit.MILLISECONDS)
            .setInputData(workDataOf(NudgeWorker.KEY_KIND to kind))
            .build()
        WorkManager.getInstance(context).enqueueUniqueWork(
            NudgeSchedule.UNIQUE_WORK,
            when (policy) {
                NudgeEnqueue.REPLACE -> ExistingWorkPolicy.REPLACE
                NudgeEnqueue.APPEND -> ExistingWorkPolicy.APPEND
                NudgeEnqueue.KEEP -> ExistingWorkPolicy.KEEP
            },
            request,
        )
    }

    override fun cancel() {
        WorkManager.getInstance(context).cancelUniqueWork(NudgeSchedule.UNIQUE_WORK)
    }

    override fun hasPending(): Boolean {
        val infos = WorkManager.getInstance(context).getWorkInfosForUniqueWork(NudgeSchedule.UNIQUE_WORK).get()
        return infos.any { info ->
            info.state == WorkInfo.State.ENQUEUED ||
                info.state == WorkInfo.State.RUNNING ||
                info.state == WorkInfo.State.BLOCKED
        }
    }
}
