package io.github.tavantuan24.asalife.alarm

import android.os.Looper
import io.github.tavantuan24.asalife.MainActivity
import io.github.tavantuan24.asalife.fixtures.RenderHostApplication
import io.github.tavantuan24.asalife.fixtures.resetWp5Environment
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = RenderHostApplication::class, qualifiers = "w411dp-h891dp-mdpi")
class AlarmRingingNowTest {
    @After
    fun reset() {
        AlarmRingingNow.clearAll()
        resetWp5Environment()
    }

    @Test
    fun clearingAnotherAlarm_keepsTheCurrentRing() {
        AlarmRingingNow.set("a", 1_000L)
        AlarmRingingNow.clear("b")
        assertEquals(AlarmRingingNow.Ring("a", 1_000L), AlarmRingingNow.current())
        AlarmRingingNow.clear("a")
        assertNull(AlarmRingingNow.current())
    }

    @Test
    fun openingTheAppDuringARing_opensTheRingingScreen() {
        AlarmRingingNow.set("wake", 1_794_538_260_000L)
        val controller = Robolectric.buildActivity(MainActivity::class.java).setup()
        shadowOf(Looper.getMainLooper()).idle()
        val opened = shadowOf(controller.get()).nextStartedActivity
        assertEquals(AlarmRingingActivity::class.java.name, opened?.component?.className)
        assertEquals("wake", opened.getStringExtra(AlarmIntents.EXTRA_ALARM_ID))
        assertEquals(1_794_538_260_000L, opened.getLongExtra(AlarmIntents.EXTRA_SCHEDULED_AT, 0L))
        controller.pause().stop().destroy()
    }

    @Test
    fun openingTheAppWithoutARing_opensNothingExtra() {
        val controller = Robolectric.buildActivity(MainActivity::class.java).setup()
        shadowOf(Looper.getMainLooper()).idle()
        var opened = shadowOf(controller.get()).nextStartedActivity
        while (opened != null) {
            check(opened.component?.className != AlarmRingingActivity::class.java.name) { "ringing screen opened without a ring" }
            opened = shadowOf(controller.get()).nextStartedActivity
        }
        controller.pause().stop().destroy()
    }
}
