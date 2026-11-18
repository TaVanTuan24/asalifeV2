package io.github.tavantuan24.asalife.alarm

import android.content.Intent
import android.os.Looper
import io.github.tavantuan24.asalife.MainActivity
import io.github.tavantuan24.asalife.fixtures.PausedCharacterMotion
import io.github.tavantuan24.asalife.fixtures.RenderHostApplication
import io.github.tavantuan24.asalife.fixtures.resetWp5Environment
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = RenderHostApplication::class, qualifiers = "w411dp-h891dp-mdpi")
class AlarmRingingNowTest {
    @get:Rule(order = -100)
    val pausedMotion = PausedCharacterMotion()

    @After
    fun reset() {
        AlarmRingingNow.clearAll()
        resetWp5Environment()
    }

    @Test
    fun clearingAnotherAlarm_keepsTheCurrentRing() {
        AlarmRingingNow.set("a", 1_000L)
        AlarmRingingNow.clear("b", 1_000L)
        assertEquals(AlarmRingingNow.Ring("a", 1_000L), AlarmRingingNow.current())
        AlarmRingingNow.clear("a", 1_000L)
        assertNull(AlarmRingingNow.current())
    }

    @Test
    fun clearingLatestRing_restoresEarlierActiveRing() {
        AlarmRingingNow.set("a", 5_000L)
        AlarmRingingNow.set("b", 1_000L)
        assertEquals(AlarmRingingNow.Ring("b", 1_000L), AlarmRingingNow.current())
        AlarmRingingNow.clear("b", 1_000L)
        assertEquals(AlarmRingingNow.Ring("a", 5_000L), AlarmRingingNow.current())
        AlarmRingingNow.clear("a", 5_000L)
        assertNull(AlarmRingingNow.current())
    }

    @Test
    fun clearingStaleOccurrence_keepsNewerSession() {
        AlarmRingingNow.set("a", 1_000L)
        AlarmRingingNow.set("b", 1_500L)
        AlarmRingingNow.set("a", 2_000L)
        AlarmRingingNow.clear("a", 1_000L)
        assertEquals(AlarmRingingNow.Ring("a", 2_000L), AlarmRingingNow.current())
        AlarmRingingNow.clear("a", 2_000L)
        assertEquals(AlarmRingingNow.Ring("b", 1_500L), AlarmRingingNow.current())
        AlarmRingingNow.clear("b", 1_500L)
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
    fun ringStartingAfterResume_opensRingingScreen() {
        val at = 1_794_538_260_000L
        val controller = Robolectric.buildActivity(MainActivity::class.java).setup()
        val looper = shadowOf(Looper.getMainLooper())
        looper.idle()
        assertTrue(ringingLaunches(controller.get()).isEmpty())
        AlarmRingingNow.set("wake", at)
        looper.idle()
        val opened = ringingLaunches(controller.get())
        assertEquals(1, opened.size)
        assertEquals("wake", opened.single().getStringExtra(AlarmIntents.EXTRA_ALARM_ID))
        assertEquals(at, opened.single().getLongExtra(AlarmIntents.EXTRA_SCHEDULED_AT, 0L))
        controller.pause().stop()
        looper.idle()
        assertTrue(ringingLaunches(controller.get()).isEmpty())
        AlarmRingingNow.set("later", at + 60_000L)
        looper.idle()
        assertTrue(ringingLaunches(controller.get()).isEmpty())
        controller.destroy()
    }

    @Test
    fun sameActiveSession_doesNotLaunchTwice() {
        val at = 1_794_538_260_000L
        AlarmRingingNow.set("wake", at)
        val controller = Robolectric.buildActivity(MainActivity::class.java).setup()
        val looper = shadowOf(Looper.getMainLooper())
        looper.idle()
        val opened = ringingLaunches(controller.get())
        assertEquals(1, opened.size)
        assertEquals("wake", opened.single().getStringExtra(AlarmIntents.EXTRA_ALARM_ID))
        assertEquals(at, opened.single().getLongExtra(AlarmIntents.EXTRA_SCHEDULED_AT, 0L))
        looper.idle()
        AlarmRingingNow.set("wake", at)
        looper.idle()
        assertTrue(ringingLaunches(controller.get()).isEmpty())
        controller.pause().stop().destroy()
    }

    @Test
    fun dismissingLatestOfTwoRings_keepsEarlierControlsReachable() {
        val earlierAt = 1_794_538_260_000L
        val laterAt = earlierAt + 60_000L
        AlarmRingingNow.set("earlier", earlierAt)
        AlarmRingingNow.set("latest", laterAt)
        val controller = Robolectric.buildActivity(MainActivity::class.java).setup()
        val looper = shadowOf(Looper.getMainLooper())
        looper.idle()
        val openedLatest = ringingLaunches(controller.get())
        assertEquals(1, openedLatest.size)
        assertEquals("latest", openedLatest.single().getStringExtra(AlarmIntents.EXTRA_ALARM_ID))
        assertEquals(laterAt, openedLatest.single().getLongExtra(AlarmIntents.EXTRA_SCHEDULED_AT, 0L))
        controller.pause()
        AlarmRingingNow.clear("latest", laterAt)
        assertEquals(AlarmRingingNow.Ring("earlier", earlierAt), AlarmRingingNow.current())
        looper.idle()
        assertTrue(ringingLaunches(controller.get()).isEmpty())
        controller.resume()
        looper.idle()
        val openedEarlier = ringingLaunches(controller.get())
        assertEquals(1, openedEarlier.size)
        assertEquals("earlier", openedEarlier.single().getStringExtra(AlarmIntents.EXTRA_ALARM_ID))
        assertEquals(earlierAt, openedEarlier.single().getLongExtra(AlarmIntents.EXTRA_SCHEDULED_AT, 0L))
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

    private fun ringingLaunches(activity: MainActivity): List<Intent> {
        return generateSequence { shadowOf(activity).nextStartedActivity }
            .filter { it.component?.className == AlarmRingingActivity::class.java.name }
            .toList()
    }
}
