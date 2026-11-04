package io.github.tavantuan24.asalife.alarm

import android.app.AlarmManager
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import io.github.tavantuan24.asalife.domain.time.TimeEnvironment
import io.github.tavantuan24.asalife.domain.time.TimeZoneProvider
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
        access.allowed = false
        val inexact = assertIs<ScheduleResult.Success>(scheduler.schedule(rule))
        assertEquals(AlarmCapability.Inexact, inexact.capability)
        val window = shadow.scheduledAlarms.last { it.windowLengthMs == 10 * 60 * 1000L }
        assertEquals(inexact.triggerAtEpochMillis, window.triggerAtMs)
        scheduler.cancel(rule.id)
        assertTrue(shadow.scheduledAlarms.isEmpty())
        val snooze = assertIs<ScheduleResult.Success>(scheduler.scheduleSnooze(rule.id, 1_800_000_000_000L, 1_700_000_000_000L))
        assertEquals(AlarmCapability.Inexact, snooze.capability)
        scheduler.cancel(rule.id)
        assertTrue(shadow.scheduledAlarms.isEmpty())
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
