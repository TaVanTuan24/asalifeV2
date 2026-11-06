package io.github.tavantuan24.asalife

import android.app.Application
import android.os.Handler
import android.os.Looper
import io.github.tavantuan24.asalife.alarm.AlarmCoordination
import io.github.tavantuan24.asalife.alarm.AlarmMissAnnouncer
import io.github.tavantuan24.asalife.alarm.AlarmProcessStart
import io.github.tavantuan24.asalife.alarm.deviceUserUnlocked
import io.github.tavantuan24.asalife.alarm.mirrorDirectBoot
import io.github.tavantuan24.asalife.alarm.reconcileHoldingLock
import io.github.tavantuan24.asalife.app.AppContainer
import io.github.tavantuan24.asalife.di.AndroidAppContainer
import io.github.tavantuan24.asalife.overlay.FloatingAsaHub
import io.github.tavantuan24.asalife.domain.alarm.AlarmSessionStateMachine
import kotlin.time.Duration.Companion.minutes
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancelChildren
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.withLock

open class AsaLifeApplication : Application() {
    val floatingAsaHub: FloatingAsaHub = FloatingAsaHub()
    private var owned: AndroidAppContainer? = null
    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    @Volatile
    private var unlockedWorkStarted = false

    val ownedContainer: AndroidAppContainer
        get() = owned ?: createContainer().also { owned = it }

    open val appContainer: AppContainer
        get() = ownedContainer.container

    protected open fun createContainer(): AndroidAppContainer = AndroidAppContainer(this)

    override fun onCreate() {
        super.onCreate()
        if (!deviceUserUnlocked()) return
        Handler(Looper.getMainLooper()).post { startUnlockedWork() }
    }

    /**
     * Opens Room and watches time changes. The first reschedule is skipped
     * when a receiver or the ringing service started this process, because
     * that component is the one owner of miss detection for this start.
     * USER_UNLOCKED calls this too: the process is not recreated on unlock.
     */
    fun startUnlockedWork() {
        if (!deviceUserUnlocked() || unlockedWorkStarted) return
        unlockedWorkStarted = true
        val container = appContainer
        appScope.launch {
            container.timeChanges.collect {
                runCatching { publishReschedule() }
            }
        }
        if (AlarmProcessStart.backgroundComponent) return
        appScope.launch { runCatching { publishReschedule() } }
        appScope.launch { runCatching { ownedContainer.nudgeSettings.ensureScheduled() } }
    }

    suspend fun publishReschedule() {
        AlarmCoordination.mutex.withLock {
            if (!deviceUserUnlocked()) return
            val container = appContainer
            val reconciled = runCatching { reconcileHoldingLock(this, container) }.getOrDefault(false)
            val (alarmId, scheduledAt) = AlarmProcessStart.firing()
            val report = container.rescheduleAlarms?.invoke(alarmId, scheduledAt) ?: return
            AlarmMissAnnouncer.post(this, report, container.timeEnvironment.snapshot().zone)
            val now = container.timeEnvironment.snapshot().instant
            container.alarmRepository?.ringingSessions()?.forEach { session ->
                if (session.alarmId == alarmId && session.scheduledAt == scheduledAt) return@forEach
                val deadline = session.ringStartedAt + AlarmSessionStateMachine.RING_TIMEOUT_MINUTES.minutes
                if (deadline > now) {
                    container.alarmScheduler.scheduleTimeout(
                        session.alarmId,
                        deadline.toEpochMilliseconds(),
                        session.scheduledAt.toEpochMilliseconds(),
                    )
                }
            }
            runCatching { mirrorDirectBoot(this, container, keepEvents = !reconciled) }
        }
    }

    fun closeContainer() {
        appScope.coroutineContext.cancelChildren()
        owned?.close()
        owned = null
    }
}
