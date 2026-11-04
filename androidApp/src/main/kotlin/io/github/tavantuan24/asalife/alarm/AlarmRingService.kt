package io.github.tavantuan24.asalife.alarm

import android.app.Notification
import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.PowerManager
import android.os.IBinder
import io.github.tavantuan24.asalife.AsaLifeApplication
import io.github.tavantuan24.asalife.domain.alarm.AlarmPhase
import io.github.tavantuan24.asalife.domain.alarm.AlarmSessionStateMachine
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Plays the alarm and owns the foreground notification. The activity is UI
 * only. A timeout is an in-process delay of 10 minutes: if the process dies
 * first, the ring stops and no reward is written.
 */
class AlarmRingService : Service() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val jobs = mutableMapOf<String, Job>()
    private var ringer: AlarmRinger? = null
    private var wakeLock: PowerManager.WakeLock? = null
    private lateinit var notifier: AlarmNotifier

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        notifier = AlarmNotifier(this)
        notifier.ensureChannels()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val alarmId = intent?.getStringExtra(AlarmIntents.EXTRA_ALARM_ID)
        val scheduledAt = intent?.getLongExtra(AlarmIntents.EXTRA_SCHEDULED_AT, 0L) ?: 0L
        val action = intent?.action ?: AlarmIntents.ACTION_FIRE
        val placeholder = notifier.ringing(
            alarmId = alarmId ?: "pending",
            scheduledAt = scheduledAt,
            label = "Báo thức",
            fullScreen = notifier.fullScreenAllowed(),
            snoozeAllowed = true,
            silent = true,
        )
        if (!enterForeground(alarmId ?: "pending", placeholder)) {
            if (alarmId != null && scheduledAt > 0L) {
                notifier.postFallback(alarmId, scheduledAt, "Báo thức")
            }
            stopSelf(startId)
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
                    AlarmIntents.ACTION_SNOOZE_FIRE -> ring(alarmId, scheduledAt, resume = true)
                    else -> ring(alarmId, scheduledAt, resume = false)
                }
            } finally {
                if (jobs[alarmId] === coroutineContext[Job]) {
                    jobs.remove(alarmId)
                }
                if (jobs.isEmpty()) {
                    releaseWakeLock()
                    stopForeground(STOP_FOREGROUND_REMOVE)
                    stopSelf()
                }
            }
        }
        jobs[alarmId] = job
        previous?.cancel()
        job.start()
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        jobs.values.forEach { it.cancel() }
        jobs.clear()
        scope.cancel()
        ringer?.stop()
        ringer = null
        releaseWakeLock()
        super.onDestroy()
    }

    private suspend fun ring(alarmId: String, scheduledAt: Long, resume: Boolean) {
        val app = application as? AsaLifeApplication ?: return
        val container = app.appContainer
        val repository = container.alarmRepository ?: return
        val now = container.timeEnvironment.snapshot().instant
        val origin = Instant.fromEpochMilliseconds(scheduledAt)
        val sessionId = AlarmSessionStateMachine.sessionId(alarmId, origin)
        val session = if (resume) {
            repository.resumeSnooze(sessionId, now)
        } else {
            repository.beginRinging(
                alarmId = alarmId,
                scheduledAt = origin,
                ringStartedAt = now,
                systemTriggered = true,
            )
        } ?: return
        if (session.phase != AlarmPhase.RINGING) return
        val label = repository.find(alarmId)?.label ?: "Báo thức"
        val notification = notifier.ringing(
            alarmId = alarmId,
            scheduledAt = scheduledAt,
            label = label,
            fullScreen = notifier.fullScreenAllowed(),
            snoozeAllowed = AlarmSessionStateMachine.canSnooze(session),
            silent = true,
        )
        enterForeground(alarmId, notification)
        acquireWakeLock()
        if (ringer == null) ringer = AlarmRinger(this)
        ringer?.start()
        val deadline = session.ringStartedAt + AlarmSessionStateMachine.RING_TIMEOUT_MINUTES.minutes
        val wait = deadline - container.timeEnvironment.snapshot().instant
        if (wait.isPositive()) delay(wait)
        val timedOutAt = container.timeEnvironment.snapshot().instant
        container.claimAlarmReward?.timeout(session.sessionId, timedOutAt)
        notifier.cancel(alarmId)
        notifier.notifyRinging(alarmId, notifier.timedOut(label))
        ringer?.stop()
        ringer = null
    }

    private suspend fun dismiss(alarmId: String, scheduledAt: Long) {
        val app = application as? AsaLifeApplication ?: return
        val sessionId = AlarmSessionStateMachine.sessionId(alarmId, Instant.fromEpochMilliseconds(scheduledAt))
        app.appContainer.claimAlarmReward?.dismiss(sessionId)
        notifier.cancel(alarmId)
        ringer?.stop()
        ringer = null
    }

    private suspend fun snooze(alarmId: String, scheduledAt: Long) {
        val app = application as? AsaLifeApplication ?: return
        val container = app.appContainer
        val origin = Instant.fromEpochMilliseconds(scheduledAt)
        val sessionId = AlarmSessionStateMachine.sessionId(alarmId, origin)
        val now = container.timeEnvironment.snapshot().instant
        container.claimAlarmReward?.snooze(sessionId, now)
        val session = container.alarmRepository?.findSession(sessionId)
        if (session?.phase == AlarmPhase.SNOOZED) {
            val until = session.snoozeUntil
            if (until != null) {
                container.alarmScheduler.scheduleSnooze(alarmId, until.toEpochMilliseconds(), scheduledAt)
            }
        }
        notifier.cancel(alarmId)
        ringer?.stop()
        ringer = null
    }

    private fun enterForeground(alarmId: String, notification: Notification): Boolean {
        return try {
            val id = notifier.idFor(alarmId)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                startForeground(id, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK)
            } else {
                startForeground(id, notification)
            }
            true
        } catch (error: IllegalStateException) {
            val blocked = Build.VERSION.SDK_INT >= 31 && error is android.app.ForegroundServiceStartNotAllowedException
            if (!blocked) throw error
            false
        }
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
