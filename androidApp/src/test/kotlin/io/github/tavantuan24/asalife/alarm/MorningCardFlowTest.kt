package io.github.tavantuan24.asalife.alarm

import android.content.Intent
import android.os.Looper
import androidx.compose.ui.platform.ViewRootForTest
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import io.github.tavantuan24.asalife.domain.model.AlarmDraft
import io.github.tavantuan24.asalife.domain.model.SaveAlarmResult
import io.github.tavantuan24.asalife.fixtures.TestAsaLifeApplication
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue
import kotlin.time.Instant
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.android.controller.ActivityController
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = TestAsaLifeApplication::class, qualifiers = "w411dp-h891dp-mdpi")
class MorningCardFlowTest {
    private val app get() = RuntimeEnvironment.getApplication() as TestAsaLifeApplication

    /**
     * These tests drive the real ringing activity outside a Compose test rule, where nothing pauses
     * its endless breathing glow; reduced motion keeps the frame pump finite. Motion is not under test here.
     */
    @Before
    fun calmMotion() {
        android.provider.Settings.Global.putFloat(app.contentResolver, android.provider.Settings.Global.ANIMATOR_DURATION_SCALE, 0f)
    }

    @After
    fun tearDown() {
        android.provider.Settings.Global.putFloat(app.contentResolver, android.provider.Settings.Global.ANIMATOR_DURATION_SCALE, 1f)
        AlarmRingingNow.clearAll()
        app.deleteDatabaseDir()
    }

    /** Thursday 06:30 in Saigon. */
    private val morning = "2026-11-25T23:30:00Z"

    /** Thursday 23:30 in Saigon. */
    private val night = "2026-11-26T16:30:00Z"

    /** Starts a real ring due now (unlocked) and returns the activity's intent for it. */
    private fun ring(minute: Int = 30): Intent = runBlocking {
        app.ownedContainer.profileRepository.initialize()
        // Rewards need the alarm set at least 5 minutes before it rings.
        app.epochMillis -= 10 * 60_000L
        val saved = app.ownedContainer.alarmRepository.upsert(AlarmDraft(hour = 6, minute = minute, weekdays = 127)) as SaveAlarmResult.Saved
        app.epochMillis += 10 * 60_000L
        val at = app.epochMillis
        assertNotNull(AlarmActions.beginRing(app, saved.alarm.id, at, resume = false))
        Intent(app, AlarmRingingActivity::class.java).apply {
            putExtra(AlarmIntents.EXTRA_ALARM_ID, saved.alarm.id)
            putExtra(AlarmIntents.EXTRA_SCHEDULED_AT, at)
        }
    }

    private fun ringAt(utc: String): ActivityController<AlarmRingingActivity> {
        app.zoneId = "Asia/Saigon"
        app.epochMillis = Instant.parse(utc).toEpochMilliseconds()
        val screen = Robolectric.buildActivity(AlarmRingingActivity::class.java, ring()).setup()
        pumpUntil { tags(screen.get()).contains("dismiss_alarm") }
        return screen
    }

    private fun stopToCard(): ActivityController<AlarmRingingActivity> {
        val screen = ringAt(morning)
        clickTag(screen.get(), "dismiss_alarm")
        pumpUntil { tags(screen.get()).contains("morning_card") }
        return screen
    }

    @Test
    fun stopInTheMorning_showsCard_andSendsDismissFirst() {
        val screen = ringAt(morning)
        clickTag(screen.get(), "dismiss_alarm")
        assertEquals(listOf(AlarmIntents.ACTION_DISMISS), startedServices(screen.get()).map { it.action }.filter { it == AlarmIntents.ACTION_DISMISS })
        pumpUntil { tags(screen.get()).contains("morning_card") }
        assertFalse(screen.get().isFinishing)
        screen.pause().stop().destroy()
    }

    @Test
    fun stopAtNight_finishes() {
        val screen = ringAt(night)
        clickTag(screen.get(), "dismiss_alarm")
        assertTrue(screen.get().isFinishing)
        assertFalse(tags(screen.get()).contains("morning_card"))
    }

    @Test
    fun snooze_finishesWithoutCard() {
        val screen = ringAt(morning)
        clickTag(screen.get(), "snooze_alarm")
        assertTrue(screen.get().isFinishing)
        assertFalse(tags(screen.get()).contains("morning_card"))
    }

    @Test
    fun later_finishes() {
        val screen = stopToCard()
        clickTag(screen.get(), "morning_later")
        assertTrue(screen.get().isFinishing)
    }

    @Test
    fun cardShowing_onStop_finishes() {
        val screen = stopToCard()
        screen.pause().stop()
        assertTrue(screen.get().isFinishing)
    }

    @Test
    fun newRingWhileCardShows_showsTheRing() {
        val screen = stopToCard()
        screen.newIntent(ring(minute = 31))
        pumpUntil { !tags(screen.get()).contains("morning_card") && tags(screen.get()).contains("dismiss_alarm") }
        assertFalse(screen.get().isFinishing)
        screen.pause().stop().destroy()
    }

    @Test
    fun unlock_withAPin_keepsTheCardWhileAsking_thenOpensHome() {
        val screen = stopToCard()
        val keyguard = shadowOf(app.getSystemService(android.app.KeyguardManager::class.java))
        keyguard.setKeyguardLocked(true)
        keyguard.setIsKeyguardSecure(true)
        clickTag(screen.get(), "morning_unlock")
        // The PIN screen covers the card; that stop must not close it mid-unlock.
        screen.pause().stop()
        assertFalse(screen.get().isFinishing)
        // Unlocking runs the pending dismiss callback's onDismissSucceeded.
        keyguard.setKeyguardLocked(false)
        shadowOf(Looper.getMainLooper()).idle()
        val opened = assertNotNull(shadowOf(screen.get()).nextStartedActivity)
        assertEquals(io.github.tavantuan24.asalife.MainActivity::class.java.name, opened.component?.className)
        assertEquals(io.github.tavantuan24.asalife.domain.overlay.BubbleRoutes.HOME, opened.getStringExtra(io.github.tavantuan24.asalife.domain.overlay.BubbleRoutes.EXTRA))
        // Without CLEAR_TOP a running app's task just comes to the front and the Home route is dropped.
        assertTrue(opened.flags and Intent.FLAG_ACTIVITY_CLEAR_TOP != 0)
        assertTrue(screen.get().isFinishing)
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
}
