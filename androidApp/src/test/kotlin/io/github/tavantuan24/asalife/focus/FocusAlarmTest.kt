package io.github.tavantuan24.asalife.focus

import android.app.AlarmManager
import android.app.NotificationManager
import io.github.tavantuan24.asalife.domain.focus.FocusPolicy
import io.github.tavantuan24.asalife.fixtures.TestAsaLifeApplication
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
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
        val end = alarms.scheduledAlarms.single()
        assertTrue(end.triggerAtMs in (before + FocusPolicy.DURATION_MILLIS)..(System.currentTimeMillis() + FocusPolicy.DURATION_MILLIS))
        app.epochMillis += 10 * 60_000L
        focus.pause()
        assertTrue(alarms.scheduledAlarms.isEmpty())
        focus.resume()
        alarms.scheduledAlarms.clear()
        // A reboot drops alarms; the reschedule path sets the remaining 15 minutes again.
        val rebootAt = System.currentTimeMillis()
        focus.reschedule()
        val again = alarms.scheduledAlarms.single()
        assertTrue(again.triggerAtMs - rebootAt in (15 * 60_000L - 1_000L)..(15 * 60_000L + 1_000L))
    }

    @Test
    fun alarmFiring_claimsXuAndNotifiesOnce_butNotBeforeTheEnd() = runBlocking {
        val focus = assertNotNull(app.ownedContainer.container.focus)
        app.ownedContainer.profileRepository.initialize()
        focus.start()
        app.epochMillis += 24 * 60_000L
        assertFalse(FocusDoneReceiver.handle(app))
        assertTrue(notices.allNotifications.isEmpty())
        app.epochMillis += 60_000L
        assertTrue(FocusDoneReceiver.handle(app))
        assertEquals("Xong 25 phút tập trung rồi!", notices.allNotifications.single().extras.getString("android.title"))
        assertFalse(FocusDoneReceiver.handle(app))
        assertEquals(1, notices.allNotifications.size)
    }
}
