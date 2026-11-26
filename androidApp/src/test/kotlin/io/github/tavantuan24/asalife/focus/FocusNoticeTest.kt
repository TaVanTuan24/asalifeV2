package io.github.tavantuan24.asalife.focus

import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationManager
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
class FocusNoticeTest {
    private val app get() = RuntimeEnvironment.getApplication() as TestAsaLifeApplication
    private val alarms get() = shadowOf(app.getSystemService(AlarmManager::class.java))
    private val notices get() = shadowOf(app.getSystemService(NotificationManager::class.java))
    private val ticking get() = alarms.scheduledAlarms.any { it.type == AlarmManager.RTC && it.intervalMs == 60_000L }

    @After
    fun tearDown() = app.deleteDatabaseDir()

    @Test
    fun formatRemaining_mmss() {
        assertEquals("18:24", AndroidFocusNotice.formatRemaining(1_104_000))
        assertEquals("18:24", AndroidFocusNotice.formatRemaining(1_104_999))
        assertEquals("00:00", AndroidFocusNotice.formatRemaining(0))
    }

    @Test
    fun start_postsOngoingPublicSilentNotice_withTick() = runBlocking<Unit> {
        val focus = assertNotNull(app.ownedContainer.container.focus)
        app.ownedContainer.profileRepository.initialize()
        focus.start()
        val n = assertNotNull(notices.getNotification(FocusDoneReceiver.NOTIFICATION_ID))
        assertEquals(AndroidFocusNotice.CHANNEL_ID, n.channelId)
        assertTrue(n.flags and Notification.FLAG_ONGOING_EVENT != 0)
        assertEquals(Notification.VISIBILITY_PUBLIC, n.visibility)
        assertEquals("Đang tập trung", n.extras.getString(Notification.EXTRA_TITLE))
        assertNotNull(n.contentView)
        assertNotNull(n.bigContentView)
        assertTrue(ticking)
        // Silent (LOW) channels are hidden from the lock screen by default, which is the whole point here.
        assertEquals(NotificationManager.IMPORTANCE_DEFAULT, app.getSystemService(NotificationManager::class.java).getNotificationChannel(AndroidFocusNotice.CHANNEL_ID).importance)
        assertNull(n.sound)
    }

    @Test
    fun pause_stopsTicking_cancel_clears() = runBlocking<Unit> {
        val focus = assertNotNull(app.ownedContainer.container.focus)
        app.ownedContainer.profileRepository.initialize()
        focus.start()
        app.epochMillis += 5 * 60_000L
        focus.pause()
        val paused = assertNotNull(notices.getNotification(FocusDoneReceiver.NOTIFICATION_ID))
        assertEquals("Đang tạm dừng · còn 20:00", paused.extras.getString(Notification.EXTRA_TITLE))
        assertEquals(0, paused.flags and Notification.FLAG_ONGOING_EVENT)
        assertFalse(ticking)
        focus.cancel()
        assertNull(notices.getNotification(FocusDoneReceiver.NOTIFICATION_ID))
        assertFalse(ticking)
    }

    @Test
    fun notificationsOff_postsNothingAndSetsNoTick() = runBlocking<Unit> {
        notices.setNotificationsEnabled(false)
        val focus = assertNotNull(app.ownedContainer.container.focus)
        app.ownedContainer.profileRepository.initialize()
        focus.start()
        assertTrue(notices.allNotifications.isEmpty())
        assertFalse(ticking)
    }

    @Test
    fun tick_refreshesTheRunningNotice() = runBlocking<Unit> {
        val focus = assertNotNull(app.ownedContainer.container.focus)
        app.ownedContainer.profileRepository.initialize()
        focus.start()
        app.getSystemService(NotificationManager::class.java).cancelAll()
        focus.refreshNotice()
        assertNotNull(notices.getNotification(FocusDoneReceiver.NOTIFICATION_ID))
    }

    @Test
    fun running_timesOutAtTheEnd_pausedDoesNot() = runBlocking<Unit> {
        val focus = assertNotNull(app.ownedContainer.container.focus)
        app.ownedContainer.profileRepository.initialize()
        focus.start()
        assertEquals(FocusPolicy.DURATION_MILLIS, assertNotNull(notices.getNotification(FocusDoneReceiver.NOTIFICATION_ID)).timeoutAfter)
        app.epochMillis += 5 * 60_000L
        focus.pause()
        assertEquals(0L, assertNotNull(notices.getNotification(FocusDoneReceiver.NOTIFICATION_ID)).timeoutAfter)
    }

    @Test
    fun pastTheEnd_tickPostsNothingAndStops() = runBlocking<Unit> {
        val focus = assertNotNull(app.ownedContainer.container.focus)
        app.ownedContainer.profileRepository.initialize()
        focus.start()
        app.getSystemService(NotificationManager::class.java).cancelAll()
        app.epochMillis += 26 * 60_000L
        focus.refreshNotice()
        assertNull(notices.getNotification(FocusDoneReceiver.NOTIFICATION_ID))
        assertFalse(ticking)
    }

    @Test
    fun swipingTheNotice_stopsTheTick() = runBlocking<Unit> {
        val focus = assertNotNull(app.ownedContainer.container.focus)
        app.ownedContainer.profileRepository.initialize()
        focus.start()
        val swipe = assertNotNull(assertNotNull(notices.getNotification(FocusDoneReceiver.NOTIFICATION_ID)).deleteIntent)
        FocusTickReceiver().onReceive(app, shadowOf(swipe).savedIntent)
        assertFalse(ticking)
    }
}
