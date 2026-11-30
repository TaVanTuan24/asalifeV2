package io.github.tavantuan24.asalife.alarm

import android.app.AlarmManager
import android.content.Context
import android.os.UserManager
import io.github.tavantuan24.asalife.AsaLifeApplication
import io.github.tavantuan24.asalife.app.AppContainer
import io.github.tavantuan24.asalife.domain.alarm.AlarmPhase
import io.github.tavantuan24.asalife.domain.alarm.AlarmSessionStateMachine
import io.github.tavantuan24.asalife.domain.alarm.formatClock
import io.github.tavantuan24.asalife.domain.time.createAndroidTimeEnvironment
import io.github.tavantuan24.asalife.domain.usecase.ArmNextOccurrenceUseCase
import io.github.tavantuan24.asalife.platform.AlarmScheduler
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant
import kotlinx.coroutines.sync.withLock
import kotlinx.datetime.toLocalDateTime

data class RingStart(
    val label: String,
    val clock: String,
    val showLabel: Boolean,
    val snoozeAllowed: Boolean,
    val waitMillis: Long,
    val dismissChallenge: Boolean = false,
    val asaWakeUp: Boolean = false,
    val snoozeCount: Int = 0,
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
 * writes the device-protected journal and does not open Room. After unlock,
 * every call applies that journal before touching the session, on the same
 * lock as [AsaLifeApplication.publishReschedule].
 */
object AlarmActions {
    suspend fun beginRing(context: Context, alarmId: String, scheduledAt: Long, resume: Boolean): RingStart? {
        AlarmProcessStart.markBackground(alarmId, scheduledAt)
        if (!context.deviceUserUnlocked()) return AlarmDirectBoot.beginRing(context, alarmId, scheduledAt, resume)
        return withUnlockedRoom(context) { container ->
            val repository = container.alarmRepository ?: return@withUnlockedRoom null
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
                return@withUnlockedRoom null
            }
            if (session.phase != AlarmPhase.RINGING) {
                val until = session.snoozeUntil
                if (session.phase == AlarmPhase.SNOOZED && until != null && until > now) {
                    scheduler.scheduleSnooze(alarmId, until.toEpochMilliseconds(), scheduledAt)
                } else {
                    arm(context, alarmId, scheduler, repository)
                }
                return@withUnlockedRoom null
            }
            if (!resume) arm(context, alarmId, scheduler, repository)
            val timeoutAt = session.ringStartedAt + AlarmSessionStateMachine.RING_TIMEOUT_MINUTES.minutes
            scheduler.scheduleTimeout(alarmId, timeoutAt.toEpochMilliseconds(), scheduledAt)
            val zone = container.timeEnvironment.snapshot().zone
            val local = origin.toLocalDateTime(zone)
            val alarm = repository.find(alarmId)
            val label = alarm?.label ?: GENERIC_TITLE
            val wait = (timeoutAt - container.timeEnvironment.snapshot().instant).inWholeMilliseconds
            RingStart(
                label = label,
                clock = formatClock(local.hour, local.minute),
                showLabel = true,
                snoozeAllowed = AlarmSessionStateMachine.canSnooze(session),
                waitMillis = wait.coerceAtLeast(0L),
                dismissChallenge = alarm?.dismissChallenge == true,
                asaWakeUp = alarm?.asaWakeUp?.enabled == true,
                snoozeCount = session.snoozeCount,
            )
        }
    }

    suspend fun dismiss(context: Context, alarmId: String, scheduledAt: Long) {
        AlarmProcessStart.clearFiring(alarmId)
        if (!context.deviceUserUnlocked()) {
            AlarmDirectBoot.dismiss(context, alarmId, scheduledAt)
            return
        }
        withUnlockedRoom(context) { container ->
            val origin = Instant.fromEpochMilliseconds(scheduledAt)
            val sessionId = AlarmSessionStateMachine.sessionId(alarmId, origin)
            if (!ownsSchedules(container, sessionId)) return@withUnlockedRoom
            container.alarmScheduler.cancelSnooze(alarmId)
            container.alarmScheduler.cancelTimeout(alarmId)
            container.claimAlarmReward?.dismiss(sessionId)
            val repository = container.alarmRepository ?: return@withUnlockedRoom
            arm(context, alarmId, container.alarmScheduler, repository)
        }
    }

    suspend fun snooze(context: Context, alarmId: String, scheduledAt: Long) {
        AlarmProcessStart.clearFiring(alarmId)
        if (!context.deviceUserUnlocked()) {
            AlarmDirectBoot.snooze(context, alarmId, scheduledAt)
            return
        }
        withUnlockedRoom(context) { container ->
            val repository = container.alarmRepository ?: return@withUnlockedRoom
            val origin = Instant.fromEpochMilliseconds(scheduledAt)
            val sessionId = AlarmSessionStateMachine.sessionId(alarmId, origin)
            val now = container.timeEnvironment.snapshot().instant
            if (!ownsSchedules(container, sessionId)) return@withUnlockedRoom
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
    }

    suspend fun timeout(context: Context, alarmId: String, scheduledAt: Long) {
        AlarmProcessStart.clearFiring(alarmId)
        if (!context.deviceUserUnlocked()) {
            AlarmDirectBoot.timeout(context, alarmId, scheduledAt)
            return
        }
        withUnlockedRoom(context) { container ->
            val repository = container.alarmRepository ?: return@withUnlockedRoom
            val origin = Instant.fromEpochMilliseconds(scheduledAt)
            val sessionId = AlarmSessionStateMachine.sessionId(alarmId, origin)
            val now = container.timeEnvironment.snapshot().instant
            if (!ownsSchedules(container, sessionId)) return@withUnlockedRoom
            container.alarmScheduler.cancelTimeout(alarmId)
            container.claimAlarmReward?.timeout(sessionId, now)
            arm(context, alarmId, container.alarmScheduler, repository)
        }
    }

    /**
     * Snooze and timeout alarms are keyed by alarm id. Only a ringing or snoozed
     * session may cancel them, so a command for an older occurrence leaves the
     * newer occurrence's schedules alone.
     */
    private suspend fun ownsSchedules(container: AppContainer, sessionId: String): Boolean {
        val phase = container.alarmRepository?.findSession(sessionId)?.phase ?: return false
        return phase == AlarmPhase.RINGING || phase == AlarmPhase.SNOOZED
    }

    private suspend fun <T> withUnlockedRoom(context: Context, block: suspend (AppContainer) -> T): T? {
        val app = context.applicationContext as? AsaLifeApplication ?: return null
        return AlarmCoordination.mutex.withLock {
            if (!context.deviceUserUnlocked()) return@withLock null
            val container = app.appContainer
            reconcileHoldingLock(context, container)
            block(container)
        }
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

    const val GENERIC_TITLE = "Báo thức"
}
