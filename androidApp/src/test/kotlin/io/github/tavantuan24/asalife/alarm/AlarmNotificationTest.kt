package io.github.tavantuan24.asalife.alarm

import android.app.ForegroundServiceStartNotAllowedException
import android.app.Notification
import android.content.Intent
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
    fun blockedForegroundStart_postsAHeadsUpWithoutFullScreenIntent() {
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
        val posted = shadowOf(app.getSystemService(android.app.NotificationManager::class.java))
            .getNotification(notifier.idFor("alarm-blocked"))
        assertNotNull(posted)
        assertNull(posted.fullScreenIntent)
        assertTrue(posted.extras.getCharSequence(Notification.EXTRA_TEXT).toString().contains("màn khóa"))
    }
}

private suspend fun pumpMainUntil(condition: suspend () -> Boolean) {
    val looper = shadowOf(Looper.getMainLooper())
    val deadline = System.nanoTime() + 5_000_000_000L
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
