package io.github.tavantuan24.asalife.alarm

import android.app.Notification
import android.app.Service
import android.content.Intent
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import io.github.tavantuan24.asalife.AsaLifeApplication
import io.github.tavantuan24.asalife.app.AppContainer
import java.io.File
import io.github.tavantuan24.asalife.domain.alarm.AlarmSessionStateMachine
import io.github.tavantuan24.asalife.domain.alarm.AsaRingKind
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.cancel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.coroutines.launch

/**
 * Plays one ringer per alarm and owns the foreground notification. Dismiss
 * and snooze enter the foreground with a silent notification. The 10 minute
 * stop is both this delay and an AlarmManager timeout, so a dead process
 * still ends the session.
 */
class AlarmRingService : Service() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val jobs = mutableMapOf<String, Job>()
    private val ringers = mutableMapOf<String, AlarmRinger>()
    private val generations = mutableMapOf<String, Int>()
    /** Asa's wake-up talk; a stop lets it finish, a snooze or a timeout ends it. */
    private val briefings = mutableMapOf<String, Job>()
    /** Scheduled time of the occurrence whose ring job owns this alarm's job and audio. */
    private val owners = mutableMapOf<String, Long>()
    /** That occurrence's ringing notification, so a stale command does not replace it. */
    private val shown = mutableMapOf<String, Notification>()
    private var wakeLock: PowerManager.WakeLock? = null
    private lateinit var notifier: AlarmNotifier

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        AlarmProcessStart.markBackground()
        notifier = AlarmNotifier(this)
        notifier.ensureChannels()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val alarmId = intent?.getStringExtra(AlarmIntents.EXTRA_ALARM_ID)
        val scheduledAt = intent?.getLongExtra(AlarmIntents.EXTRA_SCHEDULED_AT, 0L) ?: 0L
        val action = intent?.action ?: AlarmIntents.ACTION_FIRE
        val quiet = action == AlarmIntents.ACTION_DISMISS ||
            action == AlarmIntents.ACTION_SNOOZE ||
            action == AlarmIntents.ACTION_TIMEOUT
        val owner = alarmId?.let { owners[it] }
        if (!quiet && alarmId != null && owner == scheduledAt && jobs.containsKey(alarmId)) return START_NOT_STICKY
        // Stop/snooze/timeout for an older occurrence must not touch the newer ring's job, audio or schedules.
        val stale = quiet && owner != null && owner != scheduledAt
        AlarmProcessStart.markBackground(if (stale) null else alarmId, scheduledAt)
        val placeholder = when {
            stale -> shown[alarmId] ?: notifier.quiet("Báo thức")
            quiet -> notifier.quiet("Báo thức")
            else -> notifier.ringing(
                alarmId = alarmId ?: "pending",
                scheduledAt = scheduledAt,
                label = "Báo thức",
                fullScreen = notifier.fullScreenAllowed(),
                snoozeAllowed = true,
                silent = true,
            )
        }
        val foreground = enterForeground(alarmId ?: "pending", placeholder)
        // The newer ring's job keeps the service alive and stops it when it ends.
        if (stale) return START_NOT_STICKY
        if (!foreground) {
            if (alarmId != null && scheduledAt > 0L) {
                scope.launch {
                    when (action) {
                        AlarmIntents.ACTION_DISMISS -> {
                            AlarmActions.dismiss(this@AlarmRingService, alarmId, scheduledAt)
                            notifier.cancel(alarmId)
                        }
                        AlarmIntents.ACTION_SNOOZE -> {
                            AlarmActions.snooze(this@AlarmRingService, alarmId, scheduledAt)
                            notifier.cancel(alarmId)
                        }
                        AlarmIntents.ACTION_TIMEOUT -> finishTimeout(alarmId, scheduledAt)
                        else -> {
                            val started = AlarmActions.beginRing(
                                this@AlarmRingService,
                                alarmId,
                                scheduledAt,
                                resume = action == AlarmIntents.ACTION_SNOOZE_FIRE,
                            )
                            notifier.postFallback(
                                alarmId,
                                scheduledAt,
                                started?.label ?: AlarmActions.GENERIC_TITLE,
                                started?.clock.orEmpty(),
                                started?.showLabel ?: false,
                            )
                        }
                    }
                    stopSelf(startId)
                }
            } else {
                stopSelf(startId)
            }
            return START_NOT_STICKY
        }
        if (alarmId == null || scheduledAt <= 0L) {
            stopSelf(startId)
            return START_NOT_STICKY
        }
        val previous = jobs[alarmId]
        val job = scope.launch(start = CoroutineStart.LAZY) {
            try {
                when (action) {
                    AlarmIntents.ACTION_DISMISS -> dismiss(alarmId, scheduledAt)
                    AlarmIntents.ACTION_SNOOZE -> snooze(alarmId, scheduledAt)
                    AlarmIntents.ACTION_TIMEOUT -> finishTimeout(alarmId, scheduledAt)
                    AlarmIntents.ACTION_SNOOZE_FIRE -> ring(alarmId, scheduledAt, resume = true)
                    else -> ring(alarmId, scheduledAt, resume = false)
                }
            } finally {
                if (jobs[alarmId] === coroutineContext[Job]) {
                    jobs.remove(alarmId)
                    if (owners[alarmId] == scheduledAt) {
                        owners.remove(alarmId)
                        shown.remove(alarmId)
                    }
                }
                if (jobs.isEmpty()) {
                    releaseWakeLock()
                    stopForeground(STOP_FOREGROUND_REMOVE)
                    stopSelf()
                }
            }
        }
        jobs[alarmId] = job
        if (!quiet) owners[alarmId] = scheduledAt
        previous?.cancel()
        job.start()
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        briefings.values.forEach { it.cancel() }
        briefings.clear()
        jobs.values.forEach { it.cancel() }
        jobs.clear()
        scope.cancel()
        ringers.values.forEach { it.stop() }
        ringers.clear()
        AlarmRingingNow.clearAll()
        releaseWakeLock()
        super.onDestroy()
    }

    private suspend fun ring(alarmId: String, scheduledAt: Long, resume: Boolean) {
        val started = AlarmActions.beginRing(this, alarmId, scheduledAt, resume) ?: return
        val notification = notifier.ringing(
            alarmId = alarmId,
            scheduledAt = scheduledAt,
            label = started.label,
            fullScreen = notifier.fullScreenAllowed(),
            snoozeAllowed = started.snoozeAllowed,
            silent = true,
            clock = started.clock,
            showLabel = started.showLabel,
            dismissAction = !started.dismissChallenge,
        )
        if (!enterForeground(alarmId, notification)) {
            notifier.postFallback(alarmId, scheduledAt, started.label, started.clock, started.showLabel)
            return
        }
        shown[alarmId] = notification
        acquireWakeLock()
        AlarmRingingNow.set(alarmId, scheduledAt)
        val app = applicationContext as? AsaLifeApplication
        val snoozed = resume || started.snoozeCount > 0
        // Without a clip from the Ami voice the bundled greeting plays, as with Asa off.
        val voiced = started.asaWakeUp && app != null &&
            runCatching { app.asaWakeUpBriefing.genericGreeting(snoozed) }.getOrNull() != null
        // The schedule turns a ring during the day into a gentle reminder; the chime never waits long for it.
        val kind = if (voiced && app != null) {
            withTimeoutOrNull(1_000) {
                runCatching {
                    app.asaWakeUpBriefing.ringKind(
                        if (deviceUserUnlocked()) app.appContainer else null,
                        alarmId,
                        Instant.fromEpochMilliseconds(scheduledAt),
                    )
                }.getOrNull()
            } ?: AsaRingKind.WAKE
        } else AsaRingKind.WAKE
        AsaBriefingNow.ringingAs(alarmId, scheduledAt, kind)
        try {
            val ringer = play(alarmId, usePlaceholder = !voiced, gentle = kind == AsaRingKind.REMIND)
            if (voiced && app != null) {
                briefings[alarmId] = scope.launch { brief(app, ringer, alarmId, scheduledAt, snoozed, kind) }
            }
            if (started.waitMillis > 0L) delay(started.waitMillis)
        } finally {
            stopRinger(alarmId, scheduledAt, keepVoice = true)
        }
        finishTimeout(alarmId, scheduledAt)
    }

    /** Greeting with the time first; a wake-up then adds today's schedule, the weather and what to wear. */
    private suspend fun brief(
        app: AsaLifeApplication,
        ringer: AlarmRinger,
        alarmId: String,
        scheduledAt: Long,
        snoozed: Boolean,
        kind: AsaRingKind,
    ) {
        val self = currentCoroutineContext()[Job]
        self?.let(AsaBriefingNow::track)
        try {
            delay(2_000)
            val briefing = app.asaWakeUpBriefing
            val container = if (deviceUserUnlocked()) app.appContainer else null
            val ringAt = Instant.fromEpochMilliseconds(if (snoozed) System.currentTimeMillis() else scheduledAt)
            coroutineScope {
                val sections = container?.takeIf { kind == AsaRingKind.WAKE }?.let {
                    async { withTimeoutOrNull(1_500) { safeSections(briefing, it, alarmId) }.orEmpty() }
                }
                val greeting = briefing.greeting(container, alarmId, ringAt, snoozed, kind)
                // One call, so the chime stays ducked between the greeting, the schedule and the weather.
                ringer.speak(listOfNotNull(greeting) + sections?.await().orEmpty())
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            // The alarm keeps ringing if speech is unavailable.
        } finally {
            if (briefings[alarmId] === self) briefings.remove(alarmId)
            // Still ringing: the ringer stays. After a stop it was only silenced for Asa, so release it now.
            if (ringers[alarmId] !== ringer) ringer.stop()
        }
    }

    private suspend fun safeSections(briefing: AsaWakeUpBriefing, container: AppContainer, alarmId: String): List<File> =
        try {
            briefing.sections(container, alarmId)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            emptyList()
        }

    private suspend fun finishTimeout(alarmId: String, scheduledAt: Long) {
        stopRinger(alarmId, scheduledAt)
        AlarmActions.timeout(this, alarmId, scheduledAt)
        notifier.cancel(alarmId)
        notifier.notifyTimeout(alarmId, notifier.timedOut(AlarmActions.GENERIC_TITLE))
    }

    private suspend fun dismiss(alarmId: String, scheduledAt: Long) {
        stopRinger(alarmId, scheduledAt, keepVoice = true)
        AlarmActions.dismiss(this, alarmId, scheduledAt)
        notifier.cancel(alarmId)
        // The user is awake now: Asa finishes the schedule and weather while the service stays up.
        briefings[alarmId]?.let { talk -> withTimeoutOrNull(BRIEFING_AFTER_STOP_MILLIS) { talk.join() } ?: talk.cancel() }
    }

    private suspend fun snooze(alarmId: String, scheduledAt: Long) {
        stopRinger(alarmId, scheduledAt)
        AlarmActions.snooze(this, alarmId, scheduledAt)
        notifier.cancel(alarmId)
    }

    private suspend fun play(alarmId: String, usePlaceholder: Boolean, gentle: Boolean = false): AlarmRinger {
        val generation = (generations[alarmId] ?: 0) + 1
        generations[alarmId] = generation
        ringers.remove(alarmId)?.stop()
        briefings.remove(alarmId)?.cancel()
        val created = AlarmRinger(this)
        ringers[alarmId] = created
        created.start(usePlaceholder, gentle)
        if (generations[alarmId] != generation) created.stop()
        return created
    }

    /** Test seam: the occurrence whose ringer is playing for [alarmId], or null. */
    internal fun playingOccurrence(alarmId: String): Long? =
        owners[alarmId]?.takeIf { ringers.containsKey(alarmId) }

    /** [keepVoice]: a stop, or the ring job ending, lets Asa's briefing go on without the chime. */
    private fun stopRinger(alarmId: String, scheduledAt: Long, keepVoice: Boolean = false) {
        AlarmRingingNow.clear(alarmId, scheduledAt)
        val owner = owners[alarmId]
        if (owner != null && owner != scheduledAt) return
        generations[alarmId] = (generations[alarmId] ?: 0) + 1
        if (!keepVoice) briefings.remove(alarmId)?.cancel()
        val ringer = ringers.remove(alarmId) ?: return
        if (briefings[alarmId]?.isActive == true) ringer.silence() else ringer.stop()
    }

    private fun enterForeground(alarmId: String, notification: Notification): Boolean {
        val id = notifier.idFor(alarmId)
        for (type in AlarmForegroundTypes.ATTEMPTS) {
            try {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    startForeground(id, notification, type)
                } else {
                    startForeground(id, notification)
                }
                return true
            } catch (error: SecurityException) {
                continue
            } catch (error: IllegalStateException) {
                val blocked = Build.VERSION.SDK_INT >= 31 &&
                    error is android.app.ForegroundServiceStartNotAllowedException
                if (blocked) return false
                continue
            }
        }
        return false
    }

    private fun acquireWakeLock() {
        val lock = wakeLock ?: (getSystemService(PowerManager::class.java)
            .newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "asalife:alarm")
            .also { created ->
                created.setReferenceCounted(false)
                wakeLock = created
            })
        lock.acquire(AlarmSessionStateMachine.RING_TIMEOUT_MINUTES.minutes.inWholeMilliseconds)
    }

    private companion object {
        /** Long enough for the greeting, three schedule items and the weather. */
        const val BRIEFING_AFTER_STOP_MILLIS = 3L * 60 * 1000
    }

    private fun releaseWakeLock() {
        val lock = wakeLock ?: return
        if (lock.isHeld) lock.release()
        wakeLock = null
    }
}
