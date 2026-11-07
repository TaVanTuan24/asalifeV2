package io.github.tavantuan24.asalife.nudge

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import io.github.tavantuan24.asalife.AsaLifeApplication

class NudgeWorker(
    context: Context,
    params: WorkerParameters,
) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val app = applicationContext as? AsaLifeApplication ?: return Result.success()
        val owned = app.ownedContainer
        val controller = owned.container.nudgeSettings ?: return Result.success()
        val userId = runCatching { owned.profileRepository.initialize().id }.getOrNull() ?: return Result.success()
        val kindName = inputData.getString(KEY_KIND) ?: return Result.success()
        val notifier = NudgeNotifier(applicationContext)
        controller.onFired(userId, kindName) { kind -> notifier.post(kind) }
        return Result.success()
    }

    companion object {
        const val KEY_KIND = "kind"
    }
}
