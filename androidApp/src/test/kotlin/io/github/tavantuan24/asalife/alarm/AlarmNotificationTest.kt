package io.github.tavantuan24.asalife.alarm

import android.app.ForegroundServiceStartNotAllowedException
import android.app.Notification
import android.content.Intent
import android.Manifest
import android.content.pm.ServiceInfo
import android.os.Looper
import io.github.tavantuan24.asalife.domain.alarm.AlarmPhase
import io.github.tavantuan24.asalife.domain.alarm.AlarmSessionStateMachine
import io.github.tavantuan24.asalife.domain.model.AlarmDraft
import io.github.tavantuan24.asalife.domain.model.SaveAlarmResult
import io.github.tavantuan24.asalife.fixtures.TestAsaLifeApplication
import java.time.Duration
import kotlin.time.Instant
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.runBlocking
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(org.robolectric.RobolectricTestRunner::class)
@Config(sdk = [36], application = TestAsaLifeApplication::class)
class AlarmNotificationTest {
    @Test
    fun fullScreenNotification_andHeadsUpFallback_followTheFlag() {
        val context = RuntimeEnvironment.getApplication()
        val notifier = AlarmNotifier(context)
        val shown = notifier.ringing("alarm-1", 1_700_000_000_000L, "Báo thức", true, true, true)
        assertNotNull(shown.fullScreenIntent)
        assertEquals(Notification.CATEGORY_ALARM, shown.category)
        val fallback = notifier.ringing("alarm-1", 1_700_000_000_000L, "Báo thức", false, true, false)
        assertNull(fallback.fullScreenIntent)
        assertTrue(fallback.extras.getCharSequence(Notification.EXTRA_TEXT).toString().contains("màn khóa"))
    }

    @Test
    fun service_startsInTheMediaPlaybackForeground_andDismissStopsIt() = runBlocking {
        val app = RuntimeEnvironment.getApplication() as TestAsaLifeApplication
        app.ownedContainer.profileRepository.initialize()
        val saved = app.ownedContainer.alarmRepository.upsert(AlarmDraft(hour = 7, minute = 0)) as SaveAlarmResult.Saved
        val scheduledAt = app.epochMillis + 60 * 60 * 1000L
        val sessionId = AlarmSessionStateMachine.sessionId(saved.alarm.id, Instant.fromEpochMilliseconds(scheduledAt))
        val start = Intent(app, AlarmRingService::class.java).apply {
            action = AlarmIntents.ACTION_FIRE
            putExtra(AlarmIntents.EXTRA_ALARM_ID, saved.alarm.id)
            putExtra(AlarmIntents.EXTRA_SCHEDULED_AT, scheduledAt)
        }
        val controller = Robolectric.buildService(AlarmRingService::class.java, start).create()
        controller.startCommand(0, 1)
        val service = controller.get()
        assertEquals(ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK, service.foregroundServiceType)
        pumpMainUntil {
            app.ownedContainer.alarmRepository.findSession(sessionId)?.phase == AlarmPhase.RINGING
        }
        val shown = shadowOf(service).lastForegroundNotification
        assertNotNull(shown)
        assertEquals(Notification.CATEGORY_ALARM, shown.category)
        val dismiss = Intent(app, AlarmRingService::class.java).apply {
            action = AlarmIntents.ACTION_DISMISS
            putExtra(AlarmIntents.EXTRA_ALARM_ID, saved.alarm.id)
            putExtra(AlarmIntents.EXTRA_SCHEDULED_AT, scheduledAt)
        }
        service.onStartCommand(dismiss, 0, 2)
        pumpMainUntil { shadowOf(service).isStoppedBySelf }
        assertTrue(shadowOf(service).isStoppedBySelf)
        assertEquals(AlarmPhase.DISMISSED, app.ownedContainer.alarmRepository.findSession(sessionId)?.phase)
        val notifier = AlarmNotifier(app)
        assertNull(shadowOf(app.getSystemService(android.app.NotificationManager::class.java)).getNotification(notifier.idFor(saved.alarm.id)))
    }

    @Test
    fun blockedForegroundStart_postsAHeadsUpWithoutFullScreenIntent() = runBlocking {
        val app = RuntimeEnvironment.getApplication() as TestAsaLifeApplication
        val start = Intent(app, AlarmRingService::class.java).apply {
            action = AlarmIntents.ACTION_FIRE
            putExtra(AlarmIntents.EXTRA_ALARM_ID, "alarm-blocked")
            putExtra(AlarmIntents.EXTRA_SCHEDULED_AT, 1_800_000_000_000L)
        }
        val controller = Robolectric.buildService(AlarmRingService::class.java, start).create()
        shadowOf(controller.get()).setThrowInStartForeground(ForegroundServiceStartNotAllowedException("blocked"))
        controller.startCommand(0, 1)
        val notifier = AlarmNotifier(app)
        pumpMainUntil {
            shadowOf(app.getSystemService(android.app.NotificationManager::class.java))
                .getNotification(notifier.fallbackId("alarm-blocked")) != null
        }
        val posted = shadowOf(app.getSystemService(android.app.NotificationManager::class.java))
            .getNotification(notifier.fallbackId("alarm-blocked"))
        assertNotNull(posted)
        assertNull(posted.fullScreenIntent)
        assertTrue(posted.flags and Notification.FLAG_INSISTENT != 0)
        assertTrue(posted.extras.getCharSequence(Notification.EXTRA_TEXT).toString().contains("màn khóa"))
        assertTrue(posted.extras.getCharSequence(Notification.EXTRA_TEXT).toString().contains("thông báo"))
        val dismiss = Intent(app, AlarmRingService::class.java).apply {
            action = AlarmIntents.ACTION_DISMISS
            putExtra(AlarmIntents.EXTRA_ALARM_ID, "alarm-blocked")
            putExtra(AlarmIntents.EXTRA_SCHEDULED_AT, 1_800_000_000_000L)
        }
        controller.get().onStartCommand(dismiss, 0, 2)
        pumpMainUntil {
            shadowOf(app.getSystemService(android.app.NotificationManager::class.java))
                .getNotification(notifier.fallbackId("alarm-blocked")) == null
        }
        assertNull(
            shadowOf(app.getSystemService(android.app.NotificationManager::class.java))
                .getNotification(notifier.fallbackId("alarm-blocked")),
        )
    }

    @Test
    fun lockedCopy_hidesTheLabel_andInsistentFallbackCancels() {
        val context = RuntimeEnvironment.getApplication()
        val notifier = AlarmNotifier(context)
        val hidden = notifier.ringing(
            "alarm-1",
            1_700_000_000_000L,
            "Dậy đi học",
            true,
            true,
            true,
            clock = "07:00",
            showLabel = false,
        )
        assertEquals(AlarmActions.GENERIC_TITLE, hidden.extras.getCharSequence(Notification.EXTRA_TITLE).toString())
        val text = hidden.extras.getCharSequence(Notification.EXTRA_TEXT).toString()
        assertTrue(text.contains("07:00"))
        assertTrue(!text.contains("Dậy"))
        notifier.postFallback("alarm-1", 1_700_000_000_000L, "Dậy đi học", "07:00", false)
        val manager = shadowOf(context.getSystemService(android.app.NotificationManager::class.java))
        val posted = manager.getNotification(notifier.fallbackId("alarm-1"))
        assertNotNull(posted)
        assertTrue(posted.flags and Notification.FLAG_INSISTENT != 0)
        assertEquals(AlarmActions.GENERIC_TITLE, posted.extras.getCharSequence(Notification.EXTRA_TITLE).toString())
        assertTrue(!posted.extras.getCharSequence(Notification.EXTRA_TEXT).toString().contains("Dậy"))
        notifier.cancel("alarm-1")
        assertNull(manager.getNotification(notifier.fallbackId("alarm-1")))
    }

    @Test
    fun notificationPermissionDenied_doesNotPost_andSchedulingStillWorks() = runBlocking {
        val app = RuntimeEnvironment.getApplication() as TestAsaLifeApplication
        shadowOf(app).denyPermissions(Manifest.permission.POST_NOTIFICATIONS)
        val notifications = app.getSystemService(android.app.NotificationManager::class.java)
        shadowOf(notifications).setNotificationsEnabled(false)
        val notifier = AlarmNotifier(app)
        notifier.postFallback("alarm-1", 1_800_000_000_000L, "Báo thức")
        notifier.missed("07:00", "alarm-1:1")
        val manager = shadowOf(notifications)
        assertNull(manager.getNotification(notifier.fallbackId("alarm-1")))
        assertNull(manager.getNotification(io.github.tavantuan24.asalife.domain.alarm.AlarmIds.missedNotificationId("alarm-1:1")))
        val scheduler = AndroidAlarmScheduler(app, app.controlledTime, object : ExactAlarmAccess {
            override fun canScheduleExact(): Boolean = false
        })
        val result = scheduler.schedule(
            io.github.tavantuan24.asalife.platform.AlarmRule("alarm-1", 7, 0, 0, true, "voice"),
        )
        assertTrue(result is io.github.tavantuan24.asalife.platform.ScheduleResult.Success)
    }

    @Test
    fun ringingNotice_isNotMarkedSilent_soTheSystemOpensTheRingScreen_andTheChannelStaysQuiet() {
        val context = RuntimeEnvironment.getApplication()
        val notifier = AlarmNotifier(context)
        notifier.ensureChannels()
        // SystemUI logs "FSI suppressed: suppressive setSilent notification" for setSilent(true),
        // which AndroidX applies as GROUP_ALERT_SUMMARY.
        val shown = notifier.ringing("alarm-1", 1_700_000_000_000L, "Báo thức", true, true, true)
        assertNotNull(shown.fullScreenIntent)
        assertEquals(Notification.GROUP_ALERT_ALL, shown.groupAlertBehavior)
        assertEquals(AlarmIntents.CHANNEL_ALARM, shown.channelId)
        val channel = context.getSystemService(android.app.NotificationManager::class.java).getNotificationChannel(AlarmIntents.CHANNEL_ALARM)
        assertNull(channel.sound)
        assertFalse(channel.shouldVibrate())
    }

    @Test
    fun challengeAlarm_ringingNoticeHasNoStopAction_butKeepsSnooze() {
        val notifier = AlarmNotifier(RuntimeEnvironment.getApplication())
        val usual = notifier.ringing("alarm-1", 1_700_000_000_000L, "Báo thức", true, true, true)
        assertEquals(listOf("Tắt báo thức", "Báo lại 5 phút"), usual.actions.map { it.title.toString() })
        val challenge = notifier.ringing("alarm-1", 1_700_000_000_000L, "Báo thức", true, true, true, dismissAction = false)
        assertEquals(listOf("Báo lại 5 phút"), challenge.actions.map { it.title.toString() })
        assertNotNull(challenge.contentIntent)
    }
}

private suspend fun pumpMainUntil(condition: suspend () -> Boolean) {
    val looper = shadowOf(Looper.getMainLooper())
    val deadline = System.nanoTime() + 20_000_000_000L
    while (!condition() && System.nanoTime() < deadline) {
        looper.idleFor(Duration.ofMillis(50))
        if (!condition()) Thread.sleep(20)
    }
}

@RunWith(org.robolectric.RobolectricTestRunner::class)
@Config(sdk = [33], application = TestAsaLifeApplication::class)
class AlarmFullScreenBefore34Test {
    @Test
    fun fullScreenAllowed_isTrueBeforeAndroid14() {
        assertTrue(AlarmNotifier(RuntimeEnvironment.getApplication()).fullScreenAllowed())
    }
}
