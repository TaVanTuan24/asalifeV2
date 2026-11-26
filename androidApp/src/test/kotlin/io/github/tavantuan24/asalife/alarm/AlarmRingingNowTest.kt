package io.github.tavantuan24.asalife.alarm

import android.content.Intent
import android.os.Looper
import android.os.UserManager
import androidx.compose.ui.platform.ViewRootForTest
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import io.github.tavantuan24.asalife.domain.alarm.DirectBootAlarm
import io.github.tavantuan24.asalife.domain.alarm.DirectBootSchedule
import io.github.tavantuan24.asalife.domain.alarm.formatClock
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
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import kotlin.time.Instant
import kotlinx.coroutines.runBlocking
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime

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
        // The real control: Tắt on the opened ringing screen, not a direct tracker clear.
        lockWithAlarms(directAlarm("earlier", earlierAt), directAlarm("latest", laterAt))
        val screen = Robolectric.buildActivity(AlarmRingingActivity::class.java, openedLatest.single()).setup()
        pumpUntil { tags(screen.get()).contains("dismiss_alarm") }
        clickTag(screen.get(), "dismiss_alarm")
        val sent = startedServices(screen.get())
        assertEquals(listOf(AlarmIntents.ACTION_DISMISS), sent.map { it.action })
        assertEquals("latest", sent.single().getStringExtra(AlarmIntents.EXTRA_ALARM_ID))
        assertEquals(laterAt, sent.single().getLongExtra(AlarmIntents.EXTRA_SCHEDULED_AT, 0L))
        // By day the stop turns this screen into the Asa card; at night it closes.
        assertTrue(screen.get().isFinishing || tags(screen.get()).contains("morning_card"))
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
    fun queuedAThenBThenA_launchesCurrentOnce() {
        val at = 1_794_538_260_000L
        val controller = Robolectric.buildActivity(MainActivity::class.java).setup()
        val looper = shadowOf(Looper.getMainLooper())
        looper.idle()
        assertTrue(ringingLaunches(controller.get()).isEmpty())
        // Three offers are posted before any of them runs.
        AlarmRingingNow.set("a", at)
        AlarmRingingNow.set("b", at + 60_000L)
        AlarmRingingNow.set("a", at)
        looper.idle()
        val opened = ringingLaunches(controller.get())
        assertEquals(1, opened.size)
        assertEquals("a", opened.single().getStringExtra(AlarmIntents.EXTRA_ALARM_ID))
        assertEquals(at, opened.single().getLongExtra(AlarmIntents.EXTRA_SCHEDULED_AT, 0L))
        controller.pause().stop().destroy()
    }

    @Test
    fun queuedOfferAcrossPauseResume_doesNotReviveOldCallback() {
        val at = 1_794_538_260_000L
        val controller = Robolectric.buildActivity(MainActivity::class.java).setup()
        val looper = shadowOf(Looper.getMainLooper())
        looper.idle()
        // Posted while resumed, still queued across pause and resume: the resume offer opens it once.
        AlarmRingingNow.set("wake", at)
        controller.pause()
        controller.resume()
        looper.idle()
        val opened = ringingLaunches(controller.get())
        assertEquals(1, opened.size)
        assertEquals("wake", opened.single().getStringExtra(AlarmIntents.EXTRA_ALARM_ID))
        // Posted, then paused and the ring ended: nothing opens on the next resume.
        AlarmRingingNow.set("later", at + 60_000L)
        controller.pause()
        AlarmRingingNow.clear("later", at + 60_000L)
        AlarmRingingNow.clear("wake", at)
        controller.resume()
        looper.idle()
        assertTrue(ringingLaunches(controller.get()).isEmpty())
        controller.pause().stop().destroy()
    }

    @Test
    fun reusedActivity_newIntentRetargetsDisplayAndDismiss() {
        val aAt = 1_794_538_260_000L
        val bAt = aAt + 90 * 60_000L
        lockWithAlarms(directAlarm("a", aAt), directAlarm("b", bAt))
        AlarmRingingNow.set("a", aAt)
        AlarmRingingNow.set("b", bAt)
        val screen = Robolectric.buildActivity(AlarmRingingActivity::class.java, ringIntent("a", aAt)).setup()
        pumpUntil { text(screen.get(), "ringing_clock") == clockOf(aAt) }
        // singleInstance: B's full-screen or notification intent arrives on the same activity.
        screen.newIntent(ringIntent("b", bAt))
        pumpUntil { text(screen.get(), "ringing_clock") == clockOf(bAt) }
        clickTag(screen.get(), "dismiss_alarm")
        val sent = startedServices(screen.get())
        assertEquals(listOf(AlarmIntents.ACTION_DISMISS), sent.map { it.action })
        assertEquals("b", sent.single().getStringExtra(AlarmIntents.EXTRA_ALARM_ID))
        assertEquals(bAt, sent.single().getLongExtra(AlarmIntents.EXTRA_SCHEDULED_AT, 0L))
        assertEquals(AlarmRingingNow.Ring("a", aAt), AlarmRingingNow.current())
        screen.pause().stop().destroy()
    }

    @Test
    fun reusedActivity_newOccurrenceResetsChallengeProgress() {
        val aAt = 1_794_538_260_000L
        val bAt = aAt + 90 * 60_000L
        lockWithAlarms(directAlarm("a", aAt, challenge = true), directAlarm("b", bAt, challenge = true))
        val screen = Robolectric.buildActivity(AlarmRingingActivity::class.java, ringIntent("a", aAt)).setup()
        pumpUntil { tags(screen.get()).contains("challenge_stop") }
        val full = text(screen.get(), "challenge_left")
        clickTag(screen.get(), "challenge_stop")
        pumpUntil { text(screen.get(), "challenge_left") != full }
        val afterOneTap = text(screen.get(), "challenge_left")
        // The same occurrence again (tapping its notification) keeps the taps already made.
        screen.newIntent(ringIntent("a", aAt))
        shadowOf(Looper.getMainLooper()).idle()
        assertEquals(afterOneTap, text(screen.get(), "challenge_left"))
        // A different occurrence starts from the full count.
        screen.newIntent(ringIntent("b", bAt))
        pumpUntil { text(screen.get(), "ringing_clock") == clockOf(bAt) }
        assertEquals(full, text(screen.get(), "challenge_left"))
        assertTrue(startedServices(screen.get()).isEmpty())
        screen.pause().stop().destroy()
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

    private fun ringIntent(id: String, at: Long) =
        Intent(RuntimeEnvironment.getApplication(), AlarmRingingActivity::class.java).apply {
            putExtra(AlarmIntents.EXTRA_ALARM_ID, id)
            putExtra(AlarmIntents.EXTRA_SCHEDULED_AT, at)
        }

    private fun directAlarm(id: String, at: Long, challenge: Boolean = false): DirectBootAlarm {
        val local = Instant.fromEpochMilliseconds(at).toLocalDateTime(TimeZone.currentSystemDefault())
        return DirectBootAlarm(
            id = id,
            label = "Dậy",
            hour = local.hour,
            minute = local.minute,
            weekdays = 127,
            enabled = true,
            triggerEpochMillis = at,
            speechAssetKey = "voice_wakeup_greeting",
            editedEpochMillis = 0L,
            snoozeUntilEpochMillis = null,
            snoozeOriginEpochMillis = null,
            snoozeCount = 0,
            dismissChallenge = challenge,
        )
    }

    /** Locked device: the ringing screen reads only the device-protected copy, never Room. */
    private fun lockWithAlarms(vararg alarms: DirectBootAlarm) {
        val app = RuntimeEnvironment.getApplication()
        shadowOf(app.getSystemService(UserManager::class.java)).setUserUnlocked(false)
        runBlocking { DirectBootStore(app).write(DirectBootSchedule(alarms = alarms.toList(), events = emptyList())) }
    }

    private fun clockOf(at: Long): String {
        val local = Instant.fromEpochMilliseconds(at).toLocalDateTime(TimeZone.currentSystemDefault())
        return formatClock(local.hour, local.minute)
    }

    private fun startedServices(activity: AlarmRingingActivity): List<Intent> =
        generateSequence { shadowOf(activity).nextStartedService }.toList() +
            generateSequence { shadowOf(RuntimeEnvironment.getApplication()).nextStartedService }.toList()

    private fun pumpUntil(condition: () -> Boolean) {
        val looper = shadowOf(Looper.getMainLooper())
        val deadline = System.nanoTime() + 5_000_000_000L
        while (!condition() && System.nanoTime() < deadline) {
            looper.idleFor(java.time.Duration.ofMillis(50))
            if (!condition()) Thread.sleep(20)
        }
        assertTrue(condition())
    }

    private fun nodes(activity: AlarmRingingActivity): List<SemanticsNode> {
        val content = activity.findViewById<android.view.ViewGroup>(android.R.id.content)
        val root = findComposeRoot(content) ?: return emptyList()
        val found = mutableListOf<SemanticsNode>()
        fun walk(node: SemanticsNode) {
            found += node
            node.children.forEach { walk(it) }
        }
        walk(root.semanticsOwner.unmergedRootSemanticsNode)
        return found
    }

    private fun tags(activity: AlarmRingingActivity): Set<String> =
        nodes(activity).mapNotNull { it.config.getOrNull(SemanticsProperties.TestTag) }.toSet()

    private fun text(activity: AlarmRingingActivity, tag: String): String? =
        nodes(activity).firstOrNull { it.config.getOrNull(SemanticsProperties.TestTag) == tag }
            ?.config?.getOrNull(SemanticsProperties.Text)?.joinToString("") { it.text }

    private fun clickTag(activity: AlarmRingingActivity, tag: String) {
        val node = nodes(activity).firstOrNull { it.config.getOrNull(SemanticsProperties.TestTag) == tag }
            ?: error("missing " + tag)
        val click = node.config.getOrNull(SemanticsActions.OnClick)?.action ?: error("missing click on " + tag)
        assertTrue(click.invoke())
        shadowOf(Looper.getMainLooper()).idle()
    }

    private fun findComposeRoot(view: android.view.View): ViewRootForTest? {
        if (view is ViewRootForTest) return view
        if (view is android.view.ViewGroup) {
            for (index in 0 until view.childCount) {
                findComposeRoot(view.getChildAt(index))?.let { return it }
            }
        }
        return null
    }

    private fun ringingLaunches(activity: MainActivity): List<Intent> {
        return generateSequence { shadowOf(activity).nextStartedActivity }
            .filter { it.component?.className == AlarmRingingActivity::class.java.name }
            .toList()
    }
}
