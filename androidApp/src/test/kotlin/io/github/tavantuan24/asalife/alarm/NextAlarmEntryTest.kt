package io.github.tavantuan24.asalife.alarm

import android.content.Intent
import androidx.test.core.app.ApplicationProvider
import io.github.tavantuan24.asalife.MainActivity
import io.github.tavantuan24.asalife.domain.overlay.BubbleRoutes
import io.github.tavantuan24.asalife.fixtures.TestAsaLifeApplication
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = TestAsaLifeApplication::class)
class NextAlarmEntryTest {
    @Test fun coldStart_routesTheClockIntentToAlarms() {
        val app = ApplicationProvider.getApplicationContext<TestAsaLifeApplication>()
        val cold = Intent(app, MainActivity::class.java).apply {
            putExtra(BubbleRoutes.EXTRA, BubbleRoutes.ALARMS)
            putExtra(AlarmIntents.EXTRA_ALARM_ID, "cold-alarm")
        }
        val controller = Robolectric.buildActivity(MainActivity::class.java, cold).create()
        assertEquals(BubbleRoutes.ALARMS, app.appContainer.overlayRoutes.value)
        assertNull(cold.getStringExtra(BubbleRoutes.EXTRA))
        app.appContainer.overlayRoutes.value = null
        val warm = Intent(app, MainActivity::class.java).apply {
            putExtra(BubbleRoutes.EXTRA, BubbleRoutes.ALARMS)
            putExtra(AlarmIntents.EXTRA_ALARM_ID, "warm-alarm")
        }
        controller.newIntent(warm)
        assertEquals(BubbleRoutes.ALARMS, app.appContainer.overlayRoutes.value)
        assertNull(warm.getStringExtra(BubbleRoutes.EXTRA))
        controller.destroy()
    }
}
