package io.github.tavantuan24.asalife.alarm

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import io.github.tavantuan24.asalife.MainActivity
import io.github.tavantuan24.asalife.domain.alarm.AlarmIds
import io.github.tavantuan24.asalife.domain.alarm.NextTriggerCalculator
import io.github.tavantuan24.asalife.domain.time.TimeEnvironment
import io.github.tavantuan24.asalife.domain.overlay.BubbleRoutes
import io.github.tavantuan24.asalife.platform.AlarmCapability
import io.github.tavantuan24.asalife.platform.AlarmRule
import io.github.tavantuan24.asalife.platform.AlarmScheduler
import io.github.tavantuan24.asalife.platform.ScheduleResult

fun interface ExactAlarmAccess {
    fun canScheduleExact(): Boolean
}

class SystemExactAlarmAccess(
    private val alarmManager: AlarmManager,
) : ExactAlarmAccess {
    override fun canScheduleExact(): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return true
        return alarmManager.canScheduleExactAlarms()
    }
}

class AndroidAlarmScheduler(
    private val context: Context,
    private val time: TimeEnvironment,
    private val exactAccess: ExactAlarmAccess,
) : AlarmScheduler {
    private val alarmManager = context.getSystemService(AlarmManager::class.java)

    override fun capability(): AlarmCapability =
        if (exactAccess.canScheduleExact()) AlarmCapability.Exact else AlarmCapability.Inexact

    override suspend fun cancel(alarmId: String) {
        cancelFireOnly(alarmId)
        existingFire(alarmId, snooze = true)?.let { alarmManager.cancel(it) }
    }

    override suspend fun cancelFireOnly(alarmId: String) {
        existingFire(alarmId, snooze = false)?.let { alarmManager.cancel(it) }
        cancelTimeout(alarmId)
        AsaWakeUpWorker.cancel(context, alarmId)
    }

    override suspend fun cancelTimeout(alarmId: String) {
        existingTimeout(alarmId)?.let { alarmManager.cancel(it) }
    }

    override suspend fun cancelSnooze(alarmId: String) {
        existingFire(alarmId, snooze = true)?.let { alarmManager.cancel(it) }
    }

    /**
     * The 10-minute stop is not a user-facing alarm. setExactAndAllowWhileIdle
     * does not show an alarm-clock icon. When exact alarms are not allowed,
     * the same while-idle inexact path as a denied fire is used.
     */
    override suspend fun scheduleTimeout(
        alarmId: String,
        fireAtEpochMillis: Long,
        originEpochMillis: Long,
    ): ScheduleResult {
        val pending = timeoutIntent(alarmId, originEpochMillis)
        return try {
            if (exactAccess.canScheduleExact()) {
                alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, fireAtEpochMillis, pending)
                ScheduleResult.Success(alarmId, AlarmCapability.Exact, fireAtEpochMillis)
            } else {
                whileIdle(alarmId, fireAtEpochMillis, pending)
            }
        } catch (_: SecurityException) {
            whileIdle(alarmId, fireAtEpochMillis, pending)
        }
    }

    override suspend fun schedule(rule: AlarmRule): ScheduleResult {
        if (!rule.enabled) {
            cancel(rule.id)
            return ScheduleResult.Success(rule.id, capability(), null)
        }
        val snapshot = time.snapshot()
        val trigger = NextTriggerCalculator.nextTrigger(
            hour = rule.hour,
            minute = rule.minute,
            weekdays = rule.weekdays,
            enabled = true,
            now = snapshot.instant,
            zone = snapshot.zone,
        ) ?: return ScheduleResult.Failure("no upcoming trigger")
        val whenMillis = trigger.toEpochMilliseconds()
        val result = place(rule.id, whenMillis, snooze = false, originMillis = whenMillis)
        if (result is ScheduleResult.Success && rule.asaWakeUp) {
            AsaWakeUpWorker.schedule(context, rule.id, whenMillis, snapshot.instant.toEpochMilliseconds())
        } else {
            AsaWakeUpWorker.cancel(context, rule.id)
        }
        return result
    }

    override suspend fun scheduleSnooze(
        alarmId: String,
        triggerAtEpochMillis: Long,
        originEpochMillis: Long,
    ): ScheduleResult = place(alarmId, triggerAtEpochMillis, snooze = true, originMillis = originEpochMillis).also {
        if (it is ScheduleResult.Success) AsaWakeUpWorker.scheduleSnooze(context, alarmId, triggerAtEpochMillis)
    }

    private fun place(alarmId: String, whenMillis: Long, snooze: Boolean, originMillis: Long): ScheduleResult {
        val pending = fireIntent(alarmId, snooze, originMillis)
        return try {
            if (exactAccess.canScheduleExact()) {
                alarmManager.setAlarmClock(
                    AlarmManager.AlarmClockInfo(whenMillis, showIntent(alarmId)),
                    pending,
                )
                ScheduleResult.Success(alarmId, AlarmCapability.Exact, whenMillis)
            } else {
                inexact(alarmId, whenMillis, pending)
            }
        } catch (_: SecurityException) {
            inexact(alarmId, whenMillis, pending)
        }
    }

    private fun inexact(alarmId: String, whenMillis: Long, pending: PendingIntent): ScheduleResult =
        whileIdle(alarmId, whenMillis, pending)

    /**
     * setAndAllowWhileIdle still runs in Doze. setWindow does not, and on
     * API 31+ an inexact alarm is not allowed to start a foreground service,
     * so the fire path posts a heads-up when that start is refused.
     */
    private fun whileIdle(alarmId: String, whenMillis: Long, pending: PendingIntent): ScheduleResult {
        alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, whenMillis, pending)
        return ScheduleResult.Success(alarmId, AlarmCapability.Inexact, whenMillis)
    }

    private fun fireIntent(alarmId: String, snooze: Boolean, originMillis: Long): PendingIntent {
        val code = if (snooze) AlarmIds.snoozeRequestCode(alarmId) else AlarmIds.requestCode(alarmId)
        return PendingIntent.getBroadcast(
            context,
            code,
            broadcast(alarmId, snooze, originMillis),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    private fun existingFire(alarmId: String, snooze: Boolean): PendingIntent? {
        val code = if (snooze) AlarmIds.snoozeRequestCode(alarmId) else AlarmIds.requestCode(alarmId)
        return PendingIntent.getBroadcast(
            context,
            code,
            broadcast(alarmId, snooze, 0L),
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    private fun timeoutIntent(alarmId: String, originMillis: Long): PendingIntent =
        PendingIntent.getBroadcast(
            context,
            AlarmIds.timeoutRequestCode(alarmId),
            Intent(context, AlarmReceiver::class.java).apply {
                action = AlarmIntents.ACTION_TIMEOUT
                data = Uri.parse("asalife://alarm/$alarmId?timeout=true")
                putExtra(AlarmIntents.EXTRA_ALARM_ID, alarmId)
                putExtra(AlarmIntents.EXTRA_SCHEDULED_AT, originMillis)
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

    private fun existingTimeout(alarmId: String): PendingIntent? =
        PendingIntent.getBroadcast(
            context,
            AlarmIds.timeoutRequestCode(alarmId),
            Intent(context, AlarmReceiver::class.java).apply {
                action = AlarmIntents.ACTION_TIMEOUT
                data = Uri.parse("asalife://alarm/$alarmId?timeout=true")
            },
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE,
        )

    private fun broadcast(alarmId: String, snooze: Boolean, originMillis: Long): Intent =
        Intent(context, AlarmReceiver::class.java).apply {
            action = if (snooze) AlarmIntents.ACTION_SNOOZE_FIRE else AlarmIntents.ACTION_FIRE
            data = Uri.parse("asalife://alarm/$alarmId?snooze=$snooze")
            putExtra(AlarmIntents.EXTRA_ALARM_ID, alarmId)
            putExtra(AlarmIntents.EXTRA_SCHEDULED_AT, originMillis)
        }

    private fun showIntent(alarmId: String): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(AlarmIntents.EXTRA_ALARM_ID, alarmId)
            putExtra(BubbleRoutes.EXTRA, BubbleRoutes.ALARMS)
        }
        return PendingIntent.getActivity(
            context,
            AlarmIds.requestCode("show:$alarmId"),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }
}
