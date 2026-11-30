package io.github.tavantuan24.asalife.alarm

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import io.github.tavantuan24.asalife.AsaLifeApplication
import io.github.tavantuan24.asalife.app.AppContainer
import java.util.concurrent.TimeUnit
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

class AsaWakeUpWorker(context: Context, parameters: WorkerParameters) : CoroutineWorker(context, parameters) {
    override suspend fun doWork(): Result {
        val app = applicationContext as? AsaLifeApplication ?: return Result.success()
        val alarmId = inputData.getString(ALARM_ID) ?: return Result.failure()
        if (!app.deviceUserUnlocked()) return Result.success()
        val container = withContext(Dispatchers.Main.immediate) { app.appContainer }
        val snoozeAt = inputData.getLong(SNOOZE_AT, 0L).takeIf { it > 0L }?.let(Instant::fromEpochMilliseconds)
        app.asaWakeUpBriefing.prepare(container, alarmId, snoozeAt)
        return Result.success()
    }

    companion object {
        private const val ALARM_ID = "alarmId"
        private const val SNOOZE_AT = "snoozeAt"

        internal fun schedule(context: Context, alarmId: String, trigger: Long, now: Long) {
            if (!context.deviceUserUnlocked() || !WorkManager.isInitialized()) return
            val request = OneTimeWorkRequestBuilder<AsaWakeUpWorker>()
                .setInputData(workDataOf(ALARM_ID to alarmId))
                .setInitialDelay((trigger - now - 30.minutes.inWholeMilliseconds).coerceAtLeast(0), TimeUnit.MILLISECONDS)
                .build()
            runCatching {
                WorkManager.getInstance(context).enqueueUniqueWork(workName(alarmId), ExistingWorkPolicy.REPLACE, request)
            }
        }

        /** Right away: a snooze leaves five minutes to make the greeting with the new time. */
        internal fun scheduleSnooze(context: Context, alarmId: String, trigger: Long) {
            if (!context.deviceUserUnlocked() || !WorkManager.isInitialized()) return
            val request = OneTimeWorkRequestBuilder<AsaWakeUpWorker>()
                .setInputData(workDataOf(ALARM_ID to alarmId, SNOOZE_AT to trigger))
                .build()
            runCatching {
                WorkManager.getInstance(context)
                    .enqueueUniqueWork("${workName(alarmId)}:snooze", ExistingWorkPolicy.REPLACE, request)
            }
        }

        internal fun cancel(context: Context, alarmId: String) {
            if (context.deviceUserUnlocked() && WorkManager.isInitialized()) {
                runCatching { WorkManager.getInstance(context).cancelUniqueWork(workName(alarmId)) }
            }
        }

        private fun workName(alarmId: String) = "asa-wake-up:$alarmId"
    }
}

@OptIn(ExperimentalCoroutinesApi::class)
internal suspend fun AsaWakeUpBriefing.observeAsaWakeUpInputs(container: AppContainer) {
    val alarms = container.alarmRepository ?: return
    val voice = container.amiVoice ?: return
    val schedules = container.scheduleRepository
    val activeAlarms = alarms.observe().map { rows ->
        rows.filter { it.enabled && it.asaWakeUp.enabled }
    }.distinctUntilChanged()
    val rules = container.profileRepository.observeProfile().flatMapLatest { profile ->
        if (profile == null) flowOf(emptyList()) else schedules.observe(profile.id)
    }.distinctUntilChanged()
    combine(activeAlarms, rules, voice.state) { active, schedule, state ->
        Triple(active, schedule, state.packReady || state.fast.ready)
    }.distinctUntilChanged().collectLatest { (active) ->
        active.forEach { prepare(container, it.id) }
    }
}
