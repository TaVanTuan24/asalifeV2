package io.github.tavantuan24.asalife.alarm

import android.content.Intent
import android.os.Looper
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.platform.ViewRootForTest
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import io.github.tavantuan24.asalife.domain.alarm.AlarmPhase
import io.github.tavantuan24.asalife.domain.alarm.AlarmSessionStateMachine
import io.github.tavantuan24.asalife.domain.model.AlarmDraft
import io.github.tavantuan24.asalife.domain.model.SaveAlarmResult
import io.github.tavantuan24.asalife.fixtures.TestAsaLifeApplication
import kotlin.time.Instant
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = TestAsaLifeApplication::class, qualifiers = "w411dp-h891dp-mdpi")
class AlarmOnboardingPriorityTest {
    /** It drives the real ringing activity, whose breathing glow never ends outside a Compose rule. */
    @get:org.junit.Rule
    val pausedMotion = io.github.tavantuan24.asalife.fixtures.PausedCharacterMotion()

    @Test
    fun ringingActivity_withIncompleteProfileAndUncompletedWelcome_canDismiss() {
        val app = ApplicationProvider.getApplicationContext<TestAsaLifeApplication>()
        val prepared = runBlocking {
            val profile = app.ownedContainer.profileRepository.initialize()
            app.ownedContainer.database.profileDao().updateDetails(
                id = profile.id,
                displayName = "Bạn",
                gender = null,
                ageYears = null,
                occupation = null,
                workSchedule = null,
                nameProvided = false,
            )
            app.ownedContainer.database.settingsDao().setOnboardingComplete(profile.id, false)
            app.ownedContainer.database.settingsDao().setProfileIncomplete(profile.id, true)
            val saved = app.ownedContainer.alarmRepository.upsert(
                AlarmDraft(label = "Dậy", hour = 7, minute = 0, weekdays = 127),
            ) as SaveAlarmResult.Saved
            val scheduledAt = app.epochMillis + 60L * 60L * 1000L
            assertNotNull(AlarmActions.beginRing(app, saved.alarm.id, scheduledAt, resume = false))
            saved.alarm.id to scheduledAt
        }
        shadowOf(Looper.getMainLooper()).idle()
        val intent = Intent(app, AlarmRingingActivity::class.java).apply {
            putExtra(AlarmIntents.EXTRA_ALARM_ID, prepared.first)
            putExtra(AlarmIntents.EXTRA_SCHEDULED_AT, prepared.second)
        }
        val scenario = ActivityScenario.launch<AlarmRingingActivity>(intent)
        var tags = emptySet<String>()
        // The ring loads off the main thread, so the controls can arrive a few frames after launch.
        val shownDeadline = System.nanoTime() + 20_000_000_000L
        while ("ringing_clock" !in tags && System.nanoTime() < shownDeadline) {
            shadowOf(Looper.getMainLooper()).idleFor(java.time.Duration.ofMillis(50))
            scenario.onActivity { activity -> tags = collectTags(activity) }
            if ("ringing_clock" !in tags) Thread.sleep(20)
        }
        assertTrue(tags.contains("ringing_clock"))
        assertTrue(tags.contains("dismiss_alarm"))
        assertFalse(tags.contains("welcome_root"))
        val ringing = runBlocking {
            app.ownedContainer.alarmRepository.findSession(
                AlarmSessionStateMachine.sessionId(prepared.first, Instant.fromEpochMilliseconds(prepared.second)),
            )?.phase
        }
        assertEquals(AlarmPhase.RINGING, ringing)
        AlarmRingingNow.set(prepared.first, prepared.second)
        val started = mutableListOf<Intent>()
        scenario.onActivity { activity ->
            clickTag(activity, "dismiss_alarm")
            // Tắt clears the open-ring marker at once, so going back to the app does not reopen this screen.
            assertEquals(null, AlarmRingingNow.current())
            started += generateSequence { shadowOf(activity).nextStartedService }.toList()
        }
        shadowOf(Looper.getMainLooper()).idle()
        started += generateSequence { shadowOf(app).nextStartedService }.toList()
        val dismiss = started.single { it.action == AlarmIntents.ACTION_DISMISS }
        assertEquals(prepared.first, dismiss.getStringExtra(AlarmIntents.EXTRA_ALARM_ID))
        assertEquals(prepared.second, dismiss.getLongExtra(AlarmIntents.EXTRA_SCHEDULED_AT, 0L))
        val controller = Robolectric.buildService(AlarmRingService::class.java, dismiss).create()
        controller.startCommand(0, 1)
        val deadline = System.nanoTime() + 20_000_000_000L
        var phase: AlarmPhase? = null
        while (System.nanoTime() < deadline) {
            shadowOf(Looper.getMainLooper()).idleFor(java.time.Duration.ofMillis(50))
            phase = runBlocking {
                app.ownedContainer.alarmRepository.findSession(
                    AlarmSessionStateMachine.sessionId(prepared.first, Instant.fromEpochMilliseconds(prepared.second)),
                )?.phase
            }
            if (phase == AlarmPhase.DISMISSED) break
        }
        val session = runBlocking {
            app.ownedContainer.alarmRepository.findSession(
                AlarmSessionStateMachine.sessionId(prepared.first, Instant.fromEpochMilliseconds(prepared.second)),
            )
        }
        assertEquals(AlarmPhase.DISMISSED, session?.phase)
        val stored = runBlocking { app.ownedContainer.database.profileDao().findProfile() }
        assertEquals(false, stored?.nameProvided)
        val complete = runBlocking {
            app.ownedContainer.database.settingsDao().onboardingComplete(stored!!.id)
        }
        assertEquals(false, complete)
        // DISMISSED is written mid-command; the re-arm after it still holds AlarmCoordination.mutex.
        // Deleting Room before that finishes strands the global lock for every later test.
        val service = controller.get()
        val finishDeadline = System.nanoTime() + 20_000_000_000L
        while (!shadowOf(service).isStoppedBySelf && System.nanoTime() < finishDeadline) {
            shadowOf(Looper.getMainLooper()).idleFor(java.time.Duration.ofMillis(50))
            if (!shadowOf(service).isStoppedBySelf) Thread.sleep(20)
        }
        assertTrue(shadowOf(service).isStoppedBySelf)
        assertFalse(AlarmCoordination.mutex.isLocked)
        controller.destroy()
        scenario.close()
        app.deleteDatabaseDir()
    }

    private fun collectTags(activity: AlarmRingingActivity): Set<String> {
        val content = activity.findViewById<android.view.ViewGroup>(android.R.id.content)
        val root = findComposeRoot(content) ?: error("missing compose root")
        val tags = mutableSetOf<String>()
        fun walk(node: SemanticsNode) {
            node.config.getOrNull(SemanticsProperties.TestTag)?.let { tags += it }
            node.children.forEach { walk(it) }
        }
        walk(root.semanticsOwner.rootSemanticsNode)
        return tags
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

    private fun clickTag(activity: AlarmRingingActivity, tag: String) {
        val content = activity.findViewById<android.view.ViewGroup>(android.R.id.content)
        val root = findComposeRoot(content) ?: error("missing compose root")
        var target: SemanticsNode? = null
        fun walk(node: SemanticsNode) {
            if (node.config.getOrNull(SemanticsProperties.TestTag) == tag) target = node
            node.children.forEach { walk(it) }
        }
        walk(root.semanticsOwner.rootSemanticsNode)
        val node = target ?: error("missing " + tag)
        val click = node.config.getOrNull(SemanticsActions.OnClick)?.action ?: error("missing click on " + tag)
        assertTrue(click.invoke())
    }
}
