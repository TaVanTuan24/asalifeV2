package io.github.tavantuan24.asalife.alarm

import android.content.Context
import io.github.tavantuan24.asalife.domain.alarm.AlarmSessionStateMachine
import io.github.tavantuan24.asalife.domain.alarm.DirectBootMutations
import io.github.tavantuan24.asalife.domain.alarm.DirectBootPlanner
import io.github.tavantuan24.asalife.domain.alarm.formatClock
import io.github.tavantuan24.asalife.domain.time.createAndroidTimeEnvironment
import io.github.tavantuan24.asalife.platform.AlarmRule
import kotlin.time.Duration.Companion.minutes
import kotlinx.datetime.toLocalDateTime

/**
 * Re-arms and journals alarms before the first unlock. Room stays closed.
 * Reward rows are written later by [reconcileDirectBoot].
 */
object AlarmDirectBoot {
    suspend fun onLockedBoot(context: Context) {
        val time = createAndroidTimeEnvironment().snapshot()
        val store = DirectBootStore(context)
        val plan = DirectBootPlanner.plan(store.read(), time.instant, time.zone)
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
        store.write(plan.schedule)
    }

    suspend fun beginRing(context: Context, alarmId: String, scheduledAt: Long, resume: Boolean): RingStart? {
        val time = createAndroidTimeEnvironment().snapshot()
        val store = DirectBootStore(context)
        val current = store.read()
        val alarm = current.alarms.firstOrNull { it.id == alarmId } ?: return null
        val until = alarm.snoozeUntilEpochMillis
        if (resume && until != null && until > time.instant.toEpochMilliseconds()) {
            val origin = alarm.snoozeOriginEpochMillis ?: scheduledAt
            context.standaloneScheduler().scheduleSnooze(alarmId, until, origin)
            return null
        }
        val updated = DirectBootMutations.fire(current, alarmId, scheduledAt, time.instant, time.zone, resume)
        store.write(updated)
        val row = updated.alarms.firstOrNull { it.id == alarmId }
        val scheduler = context.standaloneScheduler()
        if (row == null || !row.enabled) {
            scheduler.cancelFireOnly(alarmId)
        } else {
            scheduler.schedule(row.toRule())
        }
        val timeoutAt = time.instant + AlarmSessionStateMachine.RING_TIMEOUT_MINUTES.minutes
        scheduler.scheduleTimeout(alarmId, timeoutAt.toEpochMilliseconds(), scheduledAt)
        val wait = (timeoutAt - time.instant).inWholeMilliseconds
        return RingStart(
            label = alarm.label.ifBlank { "Báo thức" },
            snoozeAllowed = alarm.snoozeCount < AlarmSessionStateMachine.MAX_SNOOZES,
            waitMillis = wait.coerceAtLeast(0L),
        )
    }

    suspend fun dismiss(context: Context, alarmId: String, scheduledAt: Long) {
        val time = createAndroidTimeEnvironment().snapshot()
        val store = DirectBootStore(context)
        store.write(DirectBootMutations.dismiss(store.read(), alarmId, scheduledAt, time.instant))
        context.standaloneScheduler().cancelTimeout(alarmId)
    }

    suspend fun snooze(context: Context, alarmId: String, scheduledAt: Long) {
        val time = createAndroidTimeEnvironment().snapshot()
        val store = DirectBootStore(context)
        val updated = DirectBootMutations.snooze(store.read(), alarmId, scheduledAt, time.instant)
        store.write(updated)
        val row = updated.alarms.firstOrNull { it.id == alarmId } ?: return
        val until = row.snoozeUntilEpochMillis ?: return
        val scheduler = context.standaloneScheduler()
        scheduler.cancelTimeout(alarmId)
        scheduler.scheduleSnooze(alarmId, until, scheduledAt)
    }

    suspend fun timeout(context: Context, alarmId: String, scheduledAt: Long) {
        val time = createAndroidTimeEnvironment().snapshot()
        val store = DirectBootStore(context)
        val updated = DirectBootMutations.timeout(store.read(), alarmId, scheduledAt, time.instant, time.zone)
        store.write(updated)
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
)
