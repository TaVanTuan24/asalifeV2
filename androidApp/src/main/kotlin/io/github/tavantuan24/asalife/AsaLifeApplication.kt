package io.github.tavantuan24.asalife

import android.app.Application
import android.os.Build
import android.os.Handler
import android.os.Looper
import androidx.work.Configuration
import androidx.work.WorkManager
import io.github.tavantuan24.asalife.alarm.AlarmCoordination
import io.github.tavantuan24.asalife.alarm.AlarmMissAnnouncer
import io.github.tavantuan24.asalife.alarm.AlarmProcessStart
import io.github.tavantuan24.asalife.alarm.AsaWakeUpBriefing
import io.github.tavantuan24.asalife.alarm.deviceUserUnlocked
import io.github.tavantuan24.asalife.alarm.mirrorDirectBoot
import io.github.tavantuan24.asalife.alarm.observeAsaWakeUpInputs
import io.github.tavantuan24.asalife.alarm.reconcileHoldingLock
import io.github.tavantuan24.asalife.app.AppContainer
import io.github.tavantuan24.asalife.backup.RestoreMarker
import io.github.tavantuan24.asalife.di.AndroidAppContainer
import io.github.tavantuan24.asalife.overlay.FloatingAsaHub
import io.github.tavantuan24.asalife.wallpaper.publishWallpaperOutfit
import io.github.tavantuan24.asalife.widget.TodayWidgetProvider
import io.github.tavantuan24.asalife.domain.alarm.AlarmSessionStateMachine
import java.io.File
import kotlin.time.Duration.Companion.minutes
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.joinAll
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.sync.withLock

open class AsaLifeApplication : Application() {
    val floatingAsaHub: FloatingAsaHub = FloatingAsaHub()
    internal val asaWakeUpBriefing by lazy { AsaWakeUpBriefing(this) }
    private var owned: AndroidAppContainer? = null
    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    @Volatile
    private var unlockedWorkStarted = false

    /** The one reminder-rule collector of this process; also read by tests. */
    internal var reminderObserver: Job? = null
        private set

    val ownedContainer: AndroidAppContainer
        get() = owned ?: createContainer().also { owned = it }

    /**
     * Screenshot hosts override this so activity startup does not open Room.
     * A second Robolectric sandbox cannot load the bundled SQLite library.
     */
    protected open fun usesRealDatabase(): Boolean = true

    fun realContainerOrNull(): AndroidAppContainer? = if (usesRealDatabase()) ownedContainer else null

    open val appContainer: AppContainer
        get() = ownedContainer.container

    protected open fun createContainer(): AndroidAppContainer = AndroidAppContainer(this)

    override fun onCreate() {
        super.onCreate()
        if (currentProcessName() == "$packageName:wallpaper") return
        installWorkManager()
        if (!deviceUserUnlocked()) return
        Handler(Looper.getMainLooper()).post { startUnlockedWork() }
    }

    /**
     * The library initializer is removed so tests can install a synchronous
     * WorkManager before any nudge work is scheduled.
     */
    protected open fun installWorkManager() {
        if (WorkManager.isInitialized()) return
        WorkManager.initialize(this, Configuration.Builder().build())
    }

    /**
     * Opens Room and watches time changes. The first reschedule is skipped
     * when a receiver or the ringing service started this process, because
     * that component is the one owner of miss detection for this start.
     * USER_UNLOCKED calls this too: the process is not recreated on unlock.
     */
    open fun startUnlockedWork() {
        if (!deviceUserUnlocked() || unlockedWorkStarted) return
        unlockedWorkStarted = true
        val container = appContainer
        if (BuildConfig.LIVE2D_ENABLED && usesRealDatabase()) {
            appScope.launch(Dispatchers.IO) { publishWallpaperOutfit(this@AsaLifeApplication, container.profileRepository) }
        }
        appScope.launch {
            container.timeChanges.collect {
                runCatching { publishReschedule() }
            }
        }
        // Any schedule edit moves the next notice; the first emission also arms it after a fresh start.
        // Installed before the receiver-owned early return: a process a boot or alarm receiver started
        // must still follow edits made after the app is opened.
        if (reminderObserver?.isActive != true) {
            reminderObserver = appScope.launch {
                val reminders = container.scheduleReminders ?: return@launch
                runCatching { reminders.observeRules().collect { reminders.reschedule() } }
            }
        }
        // Schedule edits redraw the lock-screen line at once, also in a process a receiver started
        // (the app may then be opened in it). One failed refresh must not end the collector.
        appScope.launch {
            val reminders = container.scheduleReminders ?: return@launch
            val scheduleNow = container.scheduleNow ?: return@launch
            runCatching { reminders.observeRules().collect { runCatching { scheduleNow.refresh() } } }
        }
        if (AlarmProcessStart.backgroundComponent) return
        // After the early return: a ringing alarm must not load the Ami model next to its ringer.
        // A process an alarm started relies on AsaWakeUpWorker, 30 minutes before each ring.
        appScope.launch { asaWakeUpBriefing.observeAsaWakeUpInputs(container) }
        appScope.launch { runCatching { publishReschedule() } }
        appScope.launch { runCatching { ownedContainer.nudgeSettings.ensureScheduled() } }
    }

    suspend fun publishReschedule() {
        AlarmCoordination.mutex.withLock {
            if (!deviceUserUnlocked()) return
            val container = appContainer
            // Alarms do not survive a reboot or a clock change; a running focus session sets its end again.
            runCatching { container.focus?.reschedule() }
            runCatching { container.scheduleReminders?.reschedule() }
            runCatching { container.scheduleNow?.refresh() }
            val reconciled = runCatching { reconcileHoldingLock(this, container) }.getOrDefault(false)
            val (alarmId, scheduledAt) = AlarmProcessStart.firing()
            val report = container.rescheduleAlarms?.invoke(alarmId, scheduledAt) ?: return
            // After a restore the repository still records these misses, so later runs stay quiet too.
            if (!RestoreMarker.consume(this)) {
                AlarmMissAnnouncer.post(this, report, container.timeEnvironment.snapshot().zone)
            }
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
            TodayWidgetProvider.refresh(this)
        }
    }

    /**
     * Cancels the app-owned collectors and waits for them before Room closes, so a query
     * already running finishes on an open pool instead of racing close. Only tests call this.
     */
    open fun closeContainer() {
        val jobs = appScope.coroutineContext[Job]?.children?.toList().orEmpty()
        jobs.forEach { it.cancel() }
        // The collectors run on Dispatchers.Default and never need the calling thread. A collector
        // that will not stop is a lifetime bug: fail loudly rather than hang or close under it.
        runBlocking { withTimeout(10_000) { jobs.joinAll() } }
        owned?.close()
        owned = null
    }

    private fun currentProcessName(): String? {
        if (Build.VERSION.SDK_INT >= 28) return Application.getProcessName()
        return runCatching {
            File("/proc/self/cmdline").inputStream().use { input ->
                val bytes = ByteArray(256)
                val count = input.read(bytes)
                if (count > 0) String(bytes, 0, count, Charsets.UTF_8).substringBefore('\u0000') else null
            }
        }.getOrNull()
    }
}
