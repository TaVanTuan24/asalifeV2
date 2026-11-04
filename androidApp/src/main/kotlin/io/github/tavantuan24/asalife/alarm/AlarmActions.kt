package io.github.tavantuan24.asalife.alarm

import android.app.AlarmManager
import android.content.Context
import android.os.UserManager
import io.github.tavantuan24.asalife.AsaLifeApplication
import io.github.tavantuan24.asalife.domain.alarm.AlarmPhase
import io.github.tavantuan24.asalife.domain.alarm.AlarmSessionStateMachine
import io.github.tavantuan24.asalife.domain.time.createAndroidTimeEnvironment
import io.github.tavantuan24.asalife.domain.usecase.ArmNextOccurrenceUseCase
import io.github.tavantuan24.asalife.platform.AlarmScheduler
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant

data class RingStart(
    val label: String,
    val snoozeAllowed: Boolean,
    val waitMillis: Long,
)

fun Context.deviceUserUnlocked(): Boolean =
    getSystemService(UserManager::class.java)?.isUserUnlocked ?: true

fun Context.standaloneScheduler(): AndroidAlarmScheduler = AndroidAlarmScheduler(
    context = applicationContext,
    time = createAndroidTimeEnvironment(),
    exactAccess = SystemExactAlarmAccess(applicationContext.getSystemService(AlarmManager::class.java)),
)

/**
 * Session, reward, and re-arm for a ring. While the device is locked this
 * writes the device-protected journal and does not open Room. After unlock
 * the journal is applied once, using the dismiss instant's local date.
 */
object AlarmActions {
    suspend fun beginRing(context: Context, alarmId: String, scheduledAt: Long, resume: Boolean): RingStart? {
        AlarmProcessStart.markBackground(alarmId, scheduledAt)
        if (!context.deviceUserUnlocked()) return AlarmDirectBoot.beginRing(context, alarmId, scheduledAt, resume)
        val app = context.applicationContext as? AsaLifeApplication ?: return null
        val container = app.appContainer
        val repository = container.alarmRepository ?: return null
        val scheduler = container.alarmScheduler
        val now = container.timeEnvironment.snapshot().instant
        val origin = Instant.fromEpochMilliseconds(scheduledAt)
        val sessionId = AlarmSessionStateMachine.sessionId(alarmId, origin)
        val session = if (resume) {
            repository.resumeSnooze(sessionId, now)
        } else {
            repository.beginRinging(alarmId, origin, now, true)
        }
        if (session == null) {
            if (!resume) arm(context, alarmId, scheduler, repository)
            return null
        }
        if (session.phase != AlarmPhase.RINGING) {
            val until = session.snoozeUntil
            if (session.phase == AlarmPhase.SNOOZED && until != null && until > now) {
                scheduler.scheduleSnooze(alarmId, until.toEpochMilliseconds(), scheduledAt)
            } else {
                arm(context, alarmId, scheduler, repository)
            }
            return null
        }
        if (!resume) arm(context, alarmId, scheduler, repository)
        val timeoutAt = session.ringStartedAt + AlarmSessionStateMachine.RING_TIMEOUT_MINUTES.minutes
        scheduler.scheduleTimeout(alarmId, timeoutAt.toEpochMilliseconds(), scheduledAt)
        val label = repository.find(alarmId)?.label ?: "Báo thức"
        val wait = (timeoutAt - container.timeEnvironment.snapshot().instant).inWholeMilliseconds
        return RingStart(label, AlarmSessionStateMachine.canSnooze(session), wait.coerceAtLeast(0L))
    }

    suspend fun dismiss(context: Context, alarmId: String, scheduledAt: Long) {
        AlarmProcessStart.clearFiring(alarmId)
        if (!context.deviceUserUnlocked()) {
            AlarmDirectBoot.dismiss(context, alarmId, scheduledAt)
            return
        }
        val app = context.applicationContext as? AsaLifeApplication ?: return
        val container = app.appContainer
        val origin = Instant.fromEpochMilliseconds(scheduledAt)
        val sessionId = AlarmSessionStateMachine.sessionId(alarmId, origin)
        container.alarmScheduler.cancelTimeout(alarmId)
        container.claimAlarmReward?.dismiss(sessionId)
        arm(context, alarmId, container.alarmScheduler, container.alarmRepository ?: return)
    }

    suspend fun snooze(context: Context, alarmId: String, scheduledAt: Long) {
        AlarmProcessStart.clearFiring(alarmId)
        if (!context.deviceUserUnlocked()) {
            AlarmDirectBoot.snooze(context, alarmId, scheduledAt)
            return
        }
        val app = context.applicationContext as? AsaLifeApplication ?: return
        val container = app.appContainer
        val repository = container.alarmRepository ?: return
        val origin = Instant.fromEpochMilliseconds(scheduledAt)
        val sessionId = AlarmSessionStateMachine.sessionId(alarmId, origin)
        val now = container.timeEnvironment.snapshot().instant
        container.alarmScheduler.cancelTimeout(alarmId)
        container.claimAlarmReward?.snooze(sessionId, now)
        val session = repository.findSession(sessionId)
        if (session?.phase == AlarmPhase.SNOOZED) {
            val until = session.snoozeUntil
            if (until != null) {
                container.alarmScheduler.scheduleSnooze(alarmId, until.toEpochMilliseconds(), scheduledAt)
            }
        }
        mirrorDirectBoot(context, container, keepEvents = true)
    }

    suspend fun timeout(context: Context, alarmId: String, scheduledAt: Long) {
        AlarmProcessStart.clearFiring(alarmId)
        if (!context.deviceUserUnlocked()) {
            AlarmDirectBoot.timeout(context, alarmId, scheduledAt)
            return
        }
        val app = context.applicationContext as? AsaLifeApplication ?: return
        val container = app.appContainer
        val repository = container.alarmRepository ?: return
        val origin = Instant.fromEpochMilliseconds(scheduledAt)
        val sessionId = AlarmSessionStateMachine.sessionId(alarmId, origin)
        val now = container.timeEnvironment.snapshot().instant
        container.alarmScheduler.cancelTimeout(alarmId)
        container.claimAlarmReward?.timeout(sessionId, now)
        arm(context, alarmId, container.alarmScheduler, repository)
    }

    private suspend fun arm(
        context: Context,
        alarmId: String,
        scheduler: AlarmScheduler,
        repository: io.github.tavantuan24.asalife.domain.repository.AlarmRepository,
    ) {
        ArmNextOccurrenceUseCase(repository, scheduler).invoke(alarmId)
        val app = context.applicationContext as? AsaLifeApplication ?: return
        mirrorDirectBoot(context, app.appContainer, keepEvents = true)
    }
}
