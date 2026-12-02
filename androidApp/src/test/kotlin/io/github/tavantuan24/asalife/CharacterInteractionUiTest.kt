package io.github.tavantuan24.asalife

import android.provider.Settings
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.ui.MotionDurationScale
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.runComposeUiTest
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.lifecycle.Lifecycle
import androidx.room.immediateTransaction
import androidx.room.useWriterConnection
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import io.github.tavantuan24.asalife.art.AsaMotionFrame
import io.github.tavantuan24.asalife.feature.home.encodedSample
import io.github.tavantuan24.asalife.feature.home.AsaMotionSampleKey
import io.github.tavantuan24.asalife.fixtures.TestAsaLifeApplication
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicReference
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue
import kotlin.time.Instant
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowLooper

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = TestAsaLifeApplication::class, qualifiers = "w411dp-h1200dp-xxhdpi")
class CharacterInteractionUiTest {
    @get:Rule
    val composeRule = createEmptyComposeRule()

    private lateinit var scenario: ActivityScenario<MainActivity>

    @Before
    fun launch() {
        val app = app()
        app.epochMillis = Instant.parse("2026-11-03T12:00:00Z").toEpochMilliseconds()
        app.zoneId = "UTC"
        setDurationScale(1f)
        scenario = ActivityScenario.launch(MainActivity::class.java)
    }

    @After
    fun tearDown() {
        setDurationScale(1f)
        runCatching { scenario.close() }
        app().deleteDatabaseDir()
    }

    @Test
    fun tapAsa_showsVietnameseBubbleByNextFrameWhileWriterIsHeld() {
        waitForHome()
        val app = app()
        val before = runBlocking {
            val db = app.ownedContainer.database
            val userId = db.profileDao().findProfile()!!.id
            db.walletDao().history(userId).size to db.itemConsumptionDao().count()
        }
        val release = CountDownLatch(1)
        val entered = CountDownLatch(1)
        val failure = AtomicReference<Throwable>()
        val writer = Thread {
            try {
                runBlocking {
                    app.ownedContainer.database.useWriterConnection { connection ->
                        connection.immediateTransaction {
                            entered.countDown()
                            check(release.await(20, TimeUnit.SECONDS))
                        }
                    }
                }
            } catch (error: Throwable) {
                failure.set(error)
                entered.countDown()
            }
        }
        writer.isDaemon = true
        writer.start()
        check(entered.await(20, TimeUnit.SECONDS))
        composeRule.onNodeWithTag("asa_character").performClick()
        composeRule.mainClock.advanceTimeByFrame()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("asa_bubble").assertIsDisplayed()
        composeRule.onNodeWithText("Mình ở đây, cùng bạn nhé!").assertIsDisplayed()
        composeRule.onNodeWithTag("asa_state_HAPPY", useUnmergedTree = true).assertIsDisplayed()
        release.countDown()
        writer.join(20_000)
        failure.get()?.let { throw it }
        val after = runBlocking {
            val db = app.ownedContainer.database
            val userId = db.profileDao().findProfile()!!.id
            db.walletDao().history(userId).size to db.itemConsumptionDao().count()
        }
        assertEquals(before, after)
    }

    @Test
    fun successiveTaps_rotateVisibleLinesWithoutImmediateRepeat() {
        waitForHome()
        val lines = listOf(
            "Mình ở đây, cùng bạn nhé!",
            "Hôm nay mình cùng cố gắng từng chút nhé!",
            "Rất vui được gặp bạn!",
        )
        var previous = ""
        repeat(6) { index ->
            composeRule.onNodeWithTag("asa_character").performClick()
            composeRule.mainClock.advanceTimeByFrame()
            composeRule.waitForIdle()
            val line = lines[index % lines.size]
            composeRule.onNodeWithText(line).assertIsDisplayed()
            assertNotEquals(previous, line)
            previous = line
        }
        kotlin.test.assertTrue(composeRule.onAllNodesWithTag("coin_balance").fetchSemanticsNodes().isEmpty())
    }

    @Test
    fun zeroScaleAndReducedMotion_keepStaticArtAndImmediateBubble() {
        waitForHome()
        setDurationScale(0f)
        val frozen = sampleAfter(400)
        assertEquals(AsaMotionFrame.Still.encodedSample(), frozen.first)
        assertEquals(frozen.first, frozen.second)
        composeRule.onNodeWithTag("asa_character").performClick()
        composeRule.mainClock.advanceTimeByFrame()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Mình ở đây, cùng bạn nhé!").assertIsDisplayed()
        val talking = sampleAfter(400)
        assertEquals(talking.first, talking.second)
    }

    @Test
    fun leavingCharacterSurface_stopsMotionAndResumeUsesCurrentTime() {
        waitForHome()
        composeRule.onNodeWithContentDescription("Asa đang mỉm cười nhẹ.", substring = true).assertIsDisplayed()
        composeRule.onNodeWithTag("asa_character").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Mình ở đây, cùng bạn nhé!").assertIsDisplayed()
        composeRule.onNodeWithTag("tab_quests").performClick()
        waitForText("Việc nhỏ hôm nay")
        if (composeRule.onAllNodes(hasTestTag("asa_motion"), useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()) {
            val hidden = sampleAfter(600)
            assertEquals(hidden.first, hidden.second)
        }
        app().zoneId = "America/Los_Angeles"
        app().epochMillis = Instant.parse("2026-11-04T07:00:00Z").toEpochMilliseconds()
        app().appContainer.notifyTimeChanged()
        composeRule.onNodeWithTag("tab_home").performClick()
        waitForHome()
        composeRule.onNodeWithContentDescription("Asa đang buồn ngủ.", substring = true).assertIsDisplayed()
        assertTrue(composeRule.onAllNodesWithText("Mình ở đây, cùng bạn nhé!").fetchSemanticsNodes().isEmpty())
        assertTrue(composeRule.onAllNodesWithText("Bạn đã hoàn thành một việc rồi, giỏi lắm!").fetchSemanticsNodes().isEmpty())
        assertTrue(composeRule.onAllNodesWithText("Món đồ mới đáng yêu quá!").fetchSemanticsNodes().isEmpty())
    }


    private fun pump(text: String) {
        val deadline = System.nanoTime() + 20_000_000_000L
        while (System.nanoTime() < deadline) {
            composeRule.mainClock.advanceTimeBy(50)
            if (composeRule.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty()) return
        }
        error("Missing text: " + text)
    }

    private fun sampleAfter(millis: Long): Pair<String, String> {
        ShadowLooper.idleMainLooper()
        composeRule.waitForIdle()
        val first = motionSample()
        ShadowLooper.idleMainLooper(millis, TimeUnit.MILLISECONDS)
        composeRule.mainClock.advanceTimeBy(millis)
        composeRule.waitForIdle()
        return first to motionSample()
    }

    private fun motionSample(): String {
        val node = composeRule.onNodeWithTag("asa_motion", useUnmergedTree = true).fetchSemanticsNode()
        return node.config[AsaMotionSampleKey]
    }

    private fun setDurationScale(scale: Float) {
        val app = app()
        Settings.Global.putFloat(app.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, scale)
        app.contentResolver.notifyChange(
            Settings.Global.getUriFor(Settings.Global.ANIMATOR_DURATION_SCALE),
            null,
        )
    }

    private fun waitForHome() {
        val deadline = System.nanoTime() + 20_000_000_000L
        while (System.nanoTime() < deadline) {
            ShadowLooper.idleMainLooper(50, TimeUnit.MILLISECONDS)
            composeRule.waitForIdle()
            if (composeRule.onAllNodesWithTag("asa_character").fetchSemanticsNodes().isNotEmpty()) return
        }
        error("Home was not shown")
    }

    private fun waitForText(text: String) {
        val deadline = System.nanoTime() + 20_000_000_000L
        while (System.nanoTime() < deadline) {
            ShadowLooper.idleMainLooper(50, TimeUnit.MILLISECONDS)
            composeRule.waitForIdle()
            val merged = composeRule.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty()
            val unmerged = composeRule.onAllNodesWithText(text, useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()
            if (merged || unmerged) return
        }
        error("Missing text: " + text)
    }

    private fun app() = ApplicationProvider.getApplicationContext<TestAsaLifeApplication>()
}
