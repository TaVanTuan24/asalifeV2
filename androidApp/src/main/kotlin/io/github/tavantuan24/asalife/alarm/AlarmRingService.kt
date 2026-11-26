package io.github.tavantuan24.asalife.alarm

import android.app.Notification
import android.app.Service
import android.content.Intent
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import io.github.tavantuan24.asalife.AsaLifeApplication
import io.github.tavantuan24.asalife.domain.alarm.AlarmSessionStateMachine
import kotlin.time.Duration.Companion.minutes
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.cancel
import kotlinx.coroutines.coroutineScope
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
        try {
            coroutineScope {
                val ringer = play(alarmId, usePlaceholder = !started.asaWakeUp)
                val speech = if (started.asaWakeUp) launch {
                    delay(2_000)
                    try {
                        val app = applicationContext as? AsaLifeApplication ?: return@launch
                        val briefing = app.asaWakeUpBriefing
                        val snoozed = resume || started.snoozeCount > 0
                        val sections = if (!snoozed && deviceUserUnlocked()) async {
                            try {
                                withTimeoutOrNull(1_500) { briefing.sections(app.appContainer, alarmId) }.orEmpty()
                            } catch (cancelled: CancellationException) {
                                throw cancelled
                            } catch (_: Exception) {
                                emptyList()
                            }
                        } else null
                        briefing.greeting(snoozed)?.let { ringer.speak(listOf(it)) }
                        ringer.speak(sections?.await().orEmpty())
                    } catch (cancelled: CancellationException) {
                        throw cancelled
                    } catch (_: Exception) {
                        // The alarm keeps ringing if speech is unavailable.
                    }
                } else null
                if (started.waitMillis > 0L) delay(started.waitMillis)
                speech?.cancel()
            }
        } finally {
            stopRinger(alarmId, scheduledAt)
        }
        finishTimeout(alarmId, scheduledAt)
    }

    private suspend fun finishTimeout(alarmId: String, scheduledAt: Long) {
        stopRinger(alarmId, scheduledAt)
        AlarmActions.timeout(this, alarmId, scheduledAt)
        notifier.cancel(alarmId)
        notifier.notifyTimeout(alarmId, notifier.timedOut(AlarmActions.GENERIC_TITLE))
    }

    private suspend fun dismiss(alarmId: String, scheduledAt: Long) {
        stopRinger(alarmId, scheduledAt)
        AlarmActions.dismiss(this, alarmId, scheduledAt)
        notifier.cancel(alarmId)
    }

    private suspend fun snooze(alarmId: String, scheduledAt: Long) {
        stopRinger(alarmId, scheduledAt)
        AlarmActions.snooze(this, alarmId, scheduledAt)
        notifier.cancel(alarmId)
    }

    private suspend fun play(alarmId: String, usePlaceholder: Boolean): AlarmRinger {
        val generation = (generations[alarmId] ?: 0) + 1
        generations[alarmId] = generation
        ringers.remove(alarmId)?.stop()
        val created = AlarmRinger(this)
        ringers[alarmId] = created
        created.start(usePlaceholder)
        if (generations[alarmId] != generation) created.stop()
        return created
    }

    /** Test seam: the occurrence whose ringer is playing for [alarmId], or null. */
    internal fun playingOccurrence(alarmId: String): Long? =
        owners[alarmId]?.takeIf { ringers.containsKey(alarmId) }

    private fun stopRinger(alarmId: String, scheduledAt: Long) {
        AlarmRingingNow.clear(alarmId, scheduledAt)
        val owner = owners[alarmId]
        if (owner != null && owner != scheduledAt) return
        generations[alarmId] = (generations[alarmId] ?: 0) + 1
        ringers.remove(alarmId)?.stop()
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

    private fun releaseWakeLock() {
        val lock = wakeLock ?: return
        if (lock.isHeld) lock.release()
        wakeLock = null
    }
}
