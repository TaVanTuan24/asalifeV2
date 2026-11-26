package io.github.tavantuan24.asalife.focus

import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationManager
import android.os.Looper
import io.github.tavantuan24.asalife.feature.focus.FocusAction
import io.github.tavantuan24.asalife.feature.focus.FocusViewModel
import io.github.tavantuan24.asalife.platform.NotificationConsent
import io.github.tavantuan24.asalife.domain.focus.FocusPolicy
import io.github.tavantuan24.asalife.fixtures.TestAsaLifeApplication
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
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
class FocusAlarmTest {
    private val app get() = RuntimeEnvironment.getApplication() as TestAsaLifeApplication
    private val alarms get() = shadowOf(app.getSystemService(AlarmManager::class.java))
    private val notices get() = shadowOf(app.getSystemService(NotificationManager::class.java))

    @After
    fun tearDown() = app.deleteDatabaseDir()

    @Test
    fun start_setsOneAlarmAt25Minutes_pauseRemovesIt_rebootSetsTheRestAgain() = runBlocking {
        val focus = assertNotNull(app.ownedContainer.container.focus)
        val before = System.currentTimeMillis()
        focus.start()
        val end = alarms.scheduledAlarms.single { it.type == AlarmManager.RTC_WAKEUP }
        assertTrue(end.triggerAtMs in (before + FocusPolicy.DURATION_MILLIS)..(System.currentTimeMillis() + FocusPolicy.DURATION_MILLIS))
        app.epochMillis += 10 * 60_000L
        focus.pause()
        assertTrue(alarms.scheduledAlarms.isEmpty())
        focus.resume()
        alarms.scheduledAlarms.clear()
        // A reboot drops alarms; the reschedule path sets the remaining 15 minutes again.
        val rebootAt = System.currentTimeMillis()
        focus.reschedule()
        val again = alarms.scheduledAlarms.single { it.type == AlarmManager.RTC_WAKEUP }
        assertTrue(again.triggerAtMs - rebootAt in (15 * 60_000L - 1_000L)..(15 * 60_000L + 1_000L))
    }

    @Test
    fun alarmFiring_claimsXuAndNotifiesOnce_butNotBeforeTheEnd() = runBlocking {
        val focus = assertNotNull(app.ownedContainer.container.focus)
        app.ownedContainer.profileRepository.initialize()
        focus.start()
        app.epochMillis += 24 * 60_000L
        assertFalse(FocusDoneReceiver.handle(app))
        assertTrue(notices.allNotifications.none { it.channelId == FocusDoneReceiver.CHANNEL_ID })
        app.epochMillis += 60_000L
        assertTrue(FocusDoneReceiver.handle(app))
        assertEquals("Xong 25 phút tập trung rồi!", notices.allNotifications.single().extras.getString("android.title"))
        assertFalse(FocusDoneReceiver.handle(app))
        assertEquals(1, notices.allNotifications.size)
    }

    @Test
    fun start_asksForNotificationsOnlyWhenMissingAndPromptable_andStartsAnyway() = runBlocking {
        val focus = assertNotNull(app.ownedContainer.container.focus)
        app.ownedContainer.profileRepository.initialize()
        class Consent(val granted: Boolean, val prompt: Boolean) : NotificationConsent {
            var asked = 0
            override fun granted() = granted
            override fun canPrompt() = prompt
            override fun request(onResult: (Boolean) -> Unit) {
                asked += 1
                onResult(false)
            }
        }
        listOf(Consent(false, true) to 1, Consent(true, true) to 0, Consent(false, false) to 0).forEach { (consent, asks) ->
            focus.cancel()
            FocusViewModel(focus, consent).onAction(FocusAction.START)
            repeat(50) {
                shadowOf(Looper.getMainLooper()).idle()
                if (app.ownedContainer.container.settingsRepository?.focusSession(app.ownedContainer.profileRepository.initialize().id) != null) return@repeat
                Thread.sleep(20)
            }
            assertEquals(asks, consent.asked)
            assertNotNull(app.ownedContainer.container.settingsRepository?.focusSession(app.ownedContainer.profileRepository.initialize().id))
        }
    }

    private suspend fun fullSession() {
        val focus = assertNotNull(app.ownedContainer.container.focus)
        focus.start()
        app.epochMillis += 25 * 60_000L
    }

    @Test
    fun done_replacesTheRunningNotice_withPaidXu() = runBlocking<Unit> {
        app.ownedContainer.profileRepository.initialize()
        fullSession()
        assertTrue(FocusDoneReceiver.handle(app))
        val n = assertNotNull(notices.getNotification(FocusDoneReceiver.NOTIFICATION_ID))
        assertEquals(FocusDoneReceiver.CHANNEL_ID, n.channelId)
        assertEquals("Xong 25 phút tập trung rồi!", n.extras.getString(Notification.EXTRA_TITLE))
        assertEquals("+40 xu đã vào ví. Nghỉ chút đi nè.", n.extras.getString(Notification.EXTRA_TEXT))
        assertEquals(Notification.VISIBILITY_PUBLIC, n.visibility)
        assertEquals(1, notices.allNotifications.size)
        assertFalse(alarms.scheduledAlarms.any { it.type == AlarmManager.RTC })
    }

    @Test
    fun done_secondSessionSameDay_saysAlreadyClaimed() = runBlocking<Unit> {
        app.ownedContainer.profileRepository.initialize()
        fullSession()
        assertTrue(FocusDoneReceiver.handle(app))
        fullSession()
        assertTrue(FocusDoneReceiver.handle(app))
        val n = assertNotNull(notices.getNotification(FocusDoneReceiver.NOTIFICATION_ID))
        assertEquals("Hôm nay đã nhận xu tập trung rồi. Nghỉ chút đi nè.", n.extras.getString(Notification.EXTRA_TEXT))
    }

    @Test
    fun settledInApp_endAlarmPostsNothing() = runBlocking<Unit> {
        app.ownedContainer.profileRepository.initialize()
        fullSession()
        assertNotNull(assertNotNull(app.ownedContainer.container.focus).settle())
        assertNull(notices.getNotification(FocusDoneReceiver.NOTIFICATION_ID))
        assertFalse(FocusDoneReceiver.handle(app))
        assertNull(notices.getNotification(FocusDoneReceiver.NOTIFICATION_ID))
    }

    @Test
    fun doneNotice_survivesALateTickAndAReschedule() = runBlocking<Unit> {
        app.ownedContainer.profileRepository.initialize()
        fullSession()
        assertTrue(FocusDoneReceiver.handle(app))
        val focus = assertNotNull(app.ownedContainer.container.focus)
        focus.refreshNotice()
        focus.reschedule()
        assertEquals(FocusDoneReceiver.CHANNEL_ID, assertNotNull(notices.getNotification(FocusDoneReceiver.NOTIFICATION_ID)).channelId)
    }
}
