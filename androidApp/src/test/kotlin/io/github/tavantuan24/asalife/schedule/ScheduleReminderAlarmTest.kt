package io.github.tavantuan24.asalife.schedule

import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationManager
import android.content.Intent
import io.github.tavantuan24.asalife.domain.schedule.ScheduleCategory
import io.github.tavantuan24.asalife.domain.schedule.ScheduleInterval
import io.github.tavantuan24.asalife.fixtures.TestAsaLifeApplication
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue
import kotlin.time.Instant
import io.github.tavantuan24.asalife.alarm.AlarmProcessStart
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = TestAsaLifeApplication::class)
class ScheduleReminderAlarmTest {
    private val app get() = RuntimeEnvironment.getApplication() as TestAsaLifeApplication
    private val alarms get() = shadowOf(app.getSystemService(AlarmManager::class.java))
    private val notices get() = shadowOf(app.getSystemService(NotificationManager::class.java))

    @After
    fun tearDown() {
        // Process-start state is a static object: a receiver-style start must not leak into the next test.
        AlarmProcessStart.backgroundComponent = false
        AlarmProcessStart.clearFiring(AlarmProcessStart.firing().first ?: "")
        app.deleteDatabaseDir()
    }

    private suspend fun seedStudyAt8() {
        // Thursday 2026-11-19 07:00 in Saigon.
        app.zoneId = "Asia/Saigon"
        app.epochMillis = Instant.parse("2026-11-19T00:00:00Z").toEpochMilliseconds()
        val userId = app.ownedContainer.profileRepository.initialize().id
        app.ownedContainer.container.scheduleRepository.save(
            userId,
            ScheduleInterval(title = "Học", category = ScheduleCategory.entries.first(), weekdaysMask = 31, startMinute = 8 * 60, endMinute = 11 * 60),
        )
    }

    @Test
    fun backgroundColdStart_thenForegroundRuleEdit_replacesPendingReminder() = runBlocking {
        val userId = startedByReceiverWithStudyAt8()
        // Main opens later in the same process; the receiver-owned start must already be watching rules.
        app.startUnlockedWork()
        val rule = app.ownedContainer.container.scheduleRepository.observe(userId).first().single()
        app.ownedContainer.container.scheduleRepository.save(userId, rule.copy(title = "Học Toán", startMinute = 9 * 60))
        val moved = Instant.parse("2026-11-19T01:50:00Z").toEpochMilliseconds()
        pumpUntil { alarms.scheduledAlarms.singleOrNull()?.triggerAtMs == moved }
        val pending = alarms.scheduledAlarms.single()
        assertEquals(moved, pending.triggerAtMs)
        val payload = shadowOf(pending.operation).savedIntent
        assertEquals(listOf("Học Toán"), payload.getStringArrayExtra(ScheduleReminderReceiver.EXTRA_TITLES)?.toList())
        assertEquals(moved + 10 * 60_000L, payload.getLongExtra(ScheduleReminderReceiver.EXTRA_START, 0L))
    }

    @Test
    fun backgroundColdStart_thenRuleDelete_cancelsOldReminder() = runBlocking {
        val userId = startedByReceiverWithStudyAt8()
        val rule = app.ownedContainer.container.scheduleRepository.observe(userId).first().single()
        app.ownedContainer.container.scheduleRepository.delete(userId, rule.id)
        pumpUntil { alarms.scheduledAlarms.isEmpty() }
        assertTrue(alarms.scheduledAlarms.isEmpty())
    }

    @Test
    fun repeatedUnlockedStartup_installsOneRuleObserver() = runBlocking {
        startedByReceiverWithStudyAt8()
        val observer = assertNotNull(app.reminderObserver)
        assertTrue(observer.isActive)
        // Main entry and USER_UNLOCKED both call this again in the same process.
        app.startUnlockedWork()
        app.startUnlockedWork()
        shadowOf(app.mainLooper).idle()
        assertSame(observer, app.reminderObserver)
        assertTrue(observer.isActive)
    }

    /** Seeds Thursday 08:00 study with a 10-minute lead, then runs the app's unlocked start as a receiver would. */
    private suspend fun startedByReceiverWithStudyAt8(): String {
        AlarmProcessStart.markBackground()
        // The start posted by Application.onCreate has not run yet; it runs below as a receiver-owned start.
        assertNull(app.reminderObserver)
        seedStudyAt8()
        val reminders = assertNotNull(app.ownedContainer.container.scheduleReminders)
        reminders.setLead(10)
        assertEquals(Instant.parse("2026-11-19T00:50:00Z").toEpochMilliseconds(), alarms.scheduledAlarms.single().triggerAtMs)
        shadowOf(app.mainLooper).idle()
        assertNotNull(app.reminderObserver)
        return app.ownedContainer.profileRepository.initialize().id
    }

    private fun pumpUntil(done: () -> Boolean) {
        val deadline = System.nanoTime() + 20_000_000_000L
        while (!done() && System.nanoTime() < deadline) {
            shadowOf(app.mainLooper).idle()
            Thread.sleep(20)
        }
    }

    @Test
    fun choosingTenMinutes_setsOneAlarmBeforeTheBlock_andOffRemovesIt() = runBlocking {
        seedStudyAt8()
        val reminders = assertNotNull(app.ownedContainer.container.scheduleReminders)
        reminders.setLead(10)
        assertEquals(Instant.parse("2026-11-19T00:50:00Z").toEpochMilliseconds(), alarms.scheduledAlarms.single().triggerAtMs)
        reminders.setLead(0)
        assertTrue(alarms.scheduledAlarms.isEmpty())
    }

    @Test
    fun firing_showsTheBlockPrivately_dropsLateOnes_andArmsTheNextDay() = runBlocking {
        seedStudyAt8()
        val reminders = assertNotNull(app.ownedContainer.container.scheduleReminders)
        reminders.setLead(10)
        val at = Instant.parse("2026-11-19T00:50:00Z").toEpochMilliseconds()
        val fire = Intent(app, ScheduleReminderReceiver::class.java)
            .putExtra(ScheduleReminderReceiver.EXTRA_AT, at)
            .putExtra(ScheduleReminderReceiver.EXTRA_START, at + 10 * 60_000L)
            .putExtra(ScheduleReminderReceiver.EXTRA_TITLES, arrayOf("Học"))
        app.epochMillis = at + 2_000L
        assertTrue(ScheduleReminderReceiver.handle(app, fire))
        val shown = notices.allNotifications.single()
        assertEquals("Học", shown.extras.getString(Notification.EXTRA_TITLE))
        assertEquals("Bắt đầu lúc 08:00", shown.extras.getCharSequence(Notification.EXTRA_TEXT).toString())
        assertEquals(Notification.VISIBILITY_PRIVATE, shown.visibility)
        assertEquals("Sắp tới giờ lịch", shown.publicVersion.extras.getString(Notification.EXTRA_TITLE))
        // Friday's 07:50 notice is armed next.
        assertEquals(Instant.parse("2026-11-20T00:50:00Z").toEpochMilliseconds(), alarms.scheduledAlarms.last().triggerAtMs)
        app.getSystemService(NotificationManager::class.java).cancelAll()
        app.epochMillis = at + 6 * 60_000L
        assertFalse(ScheduleReminderReceiver.handle(app, fire))
        assertTrue(notices.allNotifications.isEmpty())
    }
}
