package io.github.tavantuan24.asalife.alarm

import android.app.AlarmManager
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import io.github.tavantuan24.asalife.domain.time.TimeEnvironment
import io.github.tavantuan24.asalife.domain.time.TimeZoneProvider
import io.github.tavantuan24.asalife.domain.overlay.BubbleRoutes
import io.github.tavantuan24.asalife.platform.AlarmCapability
import io.github.tavantuan24.asalife.platform.AlarmRule
import io.github.tavantuan24.asalife.platform.ScheduleResult
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertTrue
import kotlin.time.Clock
import kotlin.time.Instant
import kotlinx.coroutines.runBlocking
import kotlinx.datetime.TimeZone
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], manifest = Config.NONE)
class AndroidAlarmSchedulerTest {
    @Test
    fun exactPermission_usesSetAlarmClock_andDenialUsesATenMinuteWindow() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val manager = context.getSystemService(AlarmManager::class.java)
        val access = FakeExactAccess(true)
        val scheduler = AndroidAlarmScheduler(context, fixedTime(), access)
        val rule = AlarmRule("alarm-1", 7, 30, 0, true, "voice_wakeup_greeting")
        val exact = assertIs<ScheduleResult.Success>(scheduler.schedule(rule))
        assertEquals(AlarmCapability.Exact, exact.capability)
        val shadow = shadowOf(manager)
        val clock = shadow.scheduledAlarms.last()
        assertEquals(AlarmManager.RTC_WAKEUP, clock.type)
        assertNotNull(clock.alarmClockInfo)
        assertEquals(exact.triggerAtEpochMillis, clock.triggerAtMs)
        val show = shadowOf(clock.alarmClockInfo!!.showIntent).savedIntent
        assertEquals(BubbleRoutes.ALARMS, show.getStringExtra(BubbleRoutes.EXTRA))
        assertEquals(rule.id, show.getStringExtra(AlarmIntents.EXTRA_ALARM_ID))
        access.allowed = false
        val inexact = assertIs<ScheduleResult.Success>(scheduler.schedule(rule))
        assertEquals(AlarmCapability.Inexact, inexact.capability)
        val window = shadow.scheduledAlarms.last()
        assertEquals(inexact.triggerAtEpochMillis, window.triggerAtMs)
        assertEquals(-1L, window.windowLengthMs)
        assertTrue(window.allowWhileIdle)
        assertEquals(null, window.alarmClockInfo)
        scheduler.cancel(rule.id)
        assertTrue(shadow.scheduledAlarms.isEmpty())
        val snooze = assertIs<ScheduleResult.Success>(scheduler.scheduleSnooze(rule.id, 1_800_000_000_000L, 1_700_000_000_000L))
        assertEquals(AlarmCapability.Inexact, snooze.capability)
        scheduler.cancel(rule.id)
        assertTrue(shadow.scheduledAlarms.isEmpty())
    }

    @Test
    fun timeChange_replacesAPendingInexactAlarm() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val manager = context.getSystemService(AlarmManager::class.java)
        var now = Instant.parse("2026-06-15T06:00:00Z")
        val scheduler = AndroidAlarmScheduler(
            context,
            TimeEnvironment(
                clock = object : Clock {
                    override fun now(): Instant = now
                },
                timeZoneProvider = TimeZoneProvider { TimeZone.UTC },
            ),
            FakeExactAccess(false),
        )
        val rule = AlarmRule("alarm-1", 7, 0, 127, true, "voice_wakeup_greeting")
        val first = assertIs<ScheduleResult.Success>(scheduler.schedule(rule))
        now = Instant.parse("2026-06-15T08:00:00Z")
        val second = assertIs<ScheduleResult.Success>(scheduler.schedule(rule))
        assertTrue(second.triggerAtEpochMillis!! > first.triggerAtEpochMillis!!)
        val pending = shadowOf(manager).scheduledAlarms.last()
        assertEquals(second.triggerAtEpochMillis, pending.triggerAtMs)
        assertTrue(pending.allowWhileIdle)
    }

    @Test
    fun exactPermissionRevoked_afterScheduling_fallsBackToWhileIdle() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val access = FakeExactAccess(true)
        val scheduler = AndroidAlarmScheduler(context, fixedTime(), access)
        val rule = AlarmRule("alarm-1", 7, 30, 0, true, "voice_wakeup_greeting")
        assertEquals(AlarmCapability.Exact, assertIs<ScheduleResult.Success>(scheduler.schedule(rule)).capability)
        access.allowed = false
        val fallback = assertIs<ScheduleResult.Success>(scheduler.schedule(rule))
        assertEquals(AlarmCapability.Inexact, fallback.capability)
        val pending = shadowOf(context.getSystemService(AlarmManager::class.java)).scheduledAlarms.last()
        assertTrue(pending.allowWhileIdle)
        assertEquals(null, pending.alarmClockInfo)
    }

    @Test
    fun timeout_usesExactWhileIdle_andNotAlarmClock() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val manager = context.getSystemService(AlarmManager::class.java)
        val access = FakeExactAccess(true)
        val scheduler = AndroidAlarmScheduler(context, fixedTime(), access)
        val exact = assertIs<ScheduleResult.Success>(
            scheduler.scheduleTimeout("alarm-1", 1_800_000_000_000L, 1_700_000_000_000L),
        )
        assertEquals(AlarmCapability.Exact, exact.capability)
        val shadow = shadowOf(manager)
        val timeout = shadow.scheduledAlarms.last()
        assertEquals(AlarmManager.RTC_WAKEUP, timeout.type)
        assertEquals(1_800_000_000_000L, timeout.triggerAtMs)
        assertEquals(null, timeout.alarmClockInfo)
        assertTrue(timeout.allowWhileIdle)
        access.allowed = false
        val inexact = assertIs<ScheduleResult.Success>(
            scheduler.scheduleTimeout("alarm-1", 1_900_000_000_000L, 1_700_000_000_000L),
        )
        assertEquals(AlarmCapability.Inexact, inexact.capability)
        val window = shadow.scheduledAlarms.last()
        assertEquals(1_900_000_000_000L, window.triggerAtMs)
        assertEquals(-1L, window.windowLengthMs)
        assertTrue(window.allowWhileIdle)
        assertEquals(null, window.alarmClockInfo)
    }

    private fun fixedTime(): TimeEnvironment = TimeEnvironment(
        clock = object : Clock {
            override fun now(): Instant = Instant.parse("2026-06-15T06:00:00Z")
        },
        timeZoneProvider = TimeZoneProvider { TimeZone.UTC },
    )
}

private class FakeExactAccess(var allowed: Boolean) : ExactAlarmAccess {
    override fun canScheduleExact(): Boolean = allowed
}
