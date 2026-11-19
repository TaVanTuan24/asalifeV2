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
    fun tearDown() = app.deleteDatabaseDir()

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
