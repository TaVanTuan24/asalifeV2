package io.github.tavantuan24.asalife.alarm

import android.content.Context
import io.github.tavantuan24.asalife.domain.alarm.AlarmSessionStateMachine
import io.github.tavantuan24.asalife.domain.alarm.DirectBootMutations
import io.github.tavantuan24.asalife.domain.alarm.DirectBootPlanner
import io.github.tavantuan24.asalife.domain.alarm.formatClock
import io.github.tavantuan24.asalife.domain.time.createAndroidTimeEnvironment
import io.github.tavantuan24.asalife.platform.AlarmRule
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant
import kotlinx.datetime.toLocalDateTime

/**
 * Re-arms and journals alarms before the first unlock. Room stays closed.
 * The alarm label stays in the journal file and is not shown: the lock
 * screen and the notification use only the time and [AlarmActions.GENERIC_TITLE].
 * Reward rows are written later by [reconcileDirectBoot].
 */
object AlarmDirectBoot {
    suspend fun onLockedBoot(context: Context) {
        val time = createAndroidTimeEnvironment().snapshot()
        val store = DirectBootStore(context)
        val snapshot = store.read()
        val plan = DirectBootPlanner.plan(snapshot, time.instant, time.zone)
        val scheduler = context.standaloneScheduler()
        plan.arm.forEach { alarm ->
            scheduler.schedule(alarm.toRule())
        }
        plan.snoozes.forEach { alarm ->
            val until = alarm.snoozeUntilEpochMillis ?: return@forEach
            val origin = alarm.snoozeOriginEpochMillis ?: until
            scheduler.scheduleSnooze(alarm.id, until, origin)
        }
        val notifier = AlarmNotifier(context)
        plan.misses.forEach { miss ->
            val local = miss.scheduledAt.toLocalDateTime(time.zone)
            notifier.missed(
                formatClock(local.hour, local.minute),
                miss.alarmId + ":" + miss.scheduledAt.toEpochMilliseconds(),
            )
        }
        store.update { latest ->
            if (latest == snapshot) {
                plan.schedule
            } else {
                DirectBootPlanner.plan(latest, time.instant, time.zone).schedule
            }
        }
    }

    suspend fun beginRing(context: Context, alarmId: String, scheduledAt: Long, resume: Boolean): RingStart? {
        val time = createAndroidTimeEnvironment().snapshot()
        val store = DirectBootStore(context)
        var missing = false
        var earlyUntil: Long? = null
        var earlyOrigin = scheduledAt
        var cancelFire = false
        var nextRule: AlarmRule? = null
        var snoozeCount = 0
        var challenge = false
        var asaWakeUp = false
        store.update { current ->
            val alarm = current.alarms.firstOrNull { it.id == alarmId }
            if (alarm == null) {
                missing = true
                return@update current
            }
            val until = alarm.snoozeUntilEpochMillis
            if (resume && until != null && until > time.instant.toEpochMilliseconds()) {
                earlyUntil = until
                earlyOrigin = alarm.snoozeOriginEpochMillis ?: scheduledAt
                return@update current
            }
            snoozeCount = alarm.snoozeCount
            challenge = alarm.dismissChallenge
            asaWakeUp = alarm.asaWakeUp
            val updated = DirectBootMutations.fire(current, alarmId, scheduledAt, time.instant, time.zone, resume)
            val row = updated.alarms.firstOrNull { it.id == alarmId }
            if (row == null || !row.enabled) cancelFire = true else nextRule = row.toRule()
            updated
        }
        val scheduler = context.standaloneScheduler()
        val pendingUntil = earlyUntil
        if (pendingUntil != null) {
            scheduler.scheduleSnooze(alarmId, pendingUntil, earlyOrigin)
            return null
        }
        if (missing) return null
        if (cancelFire) scheduler.cancelFireOnly(alarmId) else nextRule?.let { scheduler.schedule(it) }
        val timeoutAt = time.instant + AlarmSessionStateMachine.RING_TIMEOUT_MINUTES.minutes
        scheduler.scheduleTimeout(alarmId, timeoutAt.toEpochMilliseconds(), scheduledAt)
        val local = Instant.fromEpochMilliseconds(scheduledAt).toLocalDateTime(time.zone)
        val wait = (timeoutAt - time.instant).inWholeMilliseconds
        return RingStart(
            label = AlarmActions.GENERIC_TITLE,
            clock = formatClock(local.hour, local.minute),
            showLabel = false,
            snoozeAllowed = snoozeCount < AlarmSessionStateMachine.MAX_SNOOZES,
            waitMillis = wait.coerceAtLeast(0L),
            dismissChallenge = challenge,
            asaWakeUp = asaWakeUp,
            snoozeCount = snoozeCount,
        )
    }

    suspend fun dismiss(context: Context, alarmId: String, scheduledAt: Long) {
        val time = createAndroidTimeEnvironment().snapshot()
        val store = DirectBootStore(context)
        store.update { DirectBootMutations.dismiss(it, alarmId, scheduledAt, time.instant) }
        val scheduler = context.standaloneScheduler()
        scheduler.cancelSnooze(alarmId)
        scheduler.cancelTimeout(alarmId)
    }

    suspend fun snooze(context: Context, alarmId: String, scheduledAt: Long) {
        val time = createAndroidTimeEnvironment().snapshot()
        val store = DirectBootStore(context)
        val updated = store.update { DirectBootMutations.snooze(it, alarmId, scheduledAt, time.instant) }
        val row = updated.alarms.firstOrNull { it.id == alarmId } ?: return
        val until = row.snoozeUntilEpochMillis ?: return
        val scheduler = context.standaloneScheduler()
        scheduler.cancelTimeout(alarmId)
        scheduler.scheduleSnooze(alarmId, until, scheduledAt)
    }

    suspend fun timeout(context: Context, alarmId: String, scheduledAt: Long) {
        val time = createAndroidTimeEnvironment().snapshot()
        val store = DirectBootStore(context)
        val updated = store.update { DirectBootMutations.timeout(it, alarmId, scheduledAt, time.instant, time.zone) }
        val row = updated.alarms.firstOrNull { it.id == alarmId }
        val scheduler = context.standaloneScheduler()
        scheduler.cancelTimeout(alarmId)
        if (row == null || !row.enabled) scheduler.cancelFireOnly(alarmId)
        else scheduler.schedule(row.toRule())
    }
}

private fun io.github.tavantuan24.asalife.domain.alarm.DirectBootAlarm.toRule(): AlarmRule = AlarmRule(
    id = id,
    hour = hour,
    minute = minute,
    weekdays = weekdays,
    enabled = enabled,
    speechAssetKey = speechAssetKey,
    asaWakeUp = asaWakeUp,
)
