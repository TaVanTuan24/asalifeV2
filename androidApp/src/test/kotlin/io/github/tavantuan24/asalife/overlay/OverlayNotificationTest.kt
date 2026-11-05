package io.github.tavantuan24.asalife.overlay

import android.app.NotificationManager
import androidx.test.core.app.ApplicationProvider
import io.github.tavantuan24.asalife.fixtures.TestAsaLifeApplication
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = TestAsaLifeApplication::class)
class OverlayNotificationTest {
    @Test
    fun channel_isLowAndOngoing_withStopAndShowActions() {
        val context = ApplicationProvider.getApplicationContext<TestAsaLifeApplication>()
        val notifier = OverlayNotifier(context)
        val hidden = notifier.ongoing(hidden = true)
        val shown = notifier.ongoing(hidden = false)
        val channel = context.getSystemService(NotificationManager::class.java)
            .getNotificationChannel(OverlayIntents.CHANNEL_ID)
        assertNotNull(channel)
        assertEquals(NotificationManager.IMPORTANCE_LOW, channel.importance)
        assertTrue(hidden.flags and android.app.Notification.FLAG_ONGOING_EVENT != 0)
        assertTrue(shown.flags and android.app.Notification.FLAG_ONGOING_EVENT != 0)
        val hiddenTitles = hidden.actions.map { it.title.toString() }
        assertEquals(listOf("Tắt Asa nổi", "Hiện lại"), hiddenTitles)
        assertEquals(listOf("Tắt Asa nổi"), shown.actions.map { it.title.toString() })
        assertEquals(OverlayIntents.CHANNEL_ID, hidden.channelId)
    }
}
