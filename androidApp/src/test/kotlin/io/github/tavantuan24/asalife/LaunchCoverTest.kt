package io.github.tavantuan24.asalife

import android.graphics.BitmapFactory
import android.provider.Settings
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import com.github.takahirom.roborazzi.captureRoboImage
import io.github.tavantuan24.asalife.app.LaunchCover
import io.github.tavantuan24.asalife.app.LaunchCoverHost
import io.github.tavantuan24.asalife.app.LaunchCoverState
import io.github.tavantuan24.asalife.fixtures.RenderHostApplication
import io.github.tavantuan24.asalife.fixtures.Wp2Compact
import io.github.tavantuan24.asalife.fixtures.Wp2Viewport
import io.github.tavantuan24.asalife.fixtures.Wp2Wide
import io.github.tavantuan24.asalife.fixtures.showWp2
import java.util.Locale
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], application = RenderHostApplication::class, qualifiers = "w360dp-h640dp-mdpi")
class LaunchCoverTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()
    private val savedLocale = Locale.getDefault()

    @Before fun setUp() {
        Locale.setDefault(Locale.forLanguageTag("vi-VN"))
        animator(0f)
    }

    @After fun restore() {
        Locale.setDefault(savedLocale)
        RuntimeEnvironment.setFontScale(1f)
        RuntimeEnvironment.setQualifiers("w360dp-h640dp-mdpi")
        animator(1f)
    }

    @Test fun state_waitsForTheFirstFrame_andNeverGoesBack() {
        val state = LaunchCoverState(needed = true)
        state.report(40)
        state.report(20)
        assertEquals(40, state.progress)
        assertTrue(state.showing)
        state.report(100)
        assertFalse(state.showing)
        // A later report from a reloaded stage must not bring the cover back.
        state.report(10)
        assertFalse(state.showing)
        assertFalse(LaunchCoverState(needed = false).showing)
    }

    @Test fun host_staysUntilAsaIsReady_thenLeaves() {
        val state = LaunchCoverState(needed = true)
        composeRule.showWp2(Wp2Wide, dark = false, fontScale = 1f) { LaunchCoverHost(state) }
        composeRule.onNodeWithTag("launch_cover").assertIsDisplayed()
        composeRule.onNodeWithTag("launch_cover_tip").assertIsDisplayed()
        composeRule.runOnIdle { state.report(100) }
        composeRule.waitForIdle()
        assertEquals(0, composeRule.onAllNodesWithTagCount("launch_cover"))
    }

    @Test fun slowLoad_offersToGoInFirst() {
        val state = LaunchCoverState(needed = true)
        composeRule.showWp2(Wp2Wide, dark = false, fontScale = 1f) { LaunchCoverHost(state) }
        assertEquals(0, composeRule.onAllNodesWithTagCount("launch_cover_skip"))
        composeRule.mainClock.advanceTimeBy(6_100)
        composeRule.onNodeWithTag("launch_cover_skip").performScrollTo().performClick()
        composeRule.waitForIdle()
        assertFalse(state.showing)
    }

    @Test fun neverStuck_opensTheAppAfterFifteenSeconds() {
        val state = LaunchCoverState(needed = true)
        composeRule.showWp2(Wp2Wide, dark = false, fontScale = 1f) { LaunchCoverHost(state) }
        composeRule.mainClock.advanceTimeBy(15_100)
        composeRule.waitForIdle()
        assertFalse(state.showing)
    }

    @Test fun goldens_lightAndDark() {
        listOf(Wp2Wide to 1f, Wp2Compact to 2f).forEach { (viewport, scale) ->
            listOf(false, true).forEach { dark ->
                composeRule.showWp2(viewport, dark, scale) { LaunchCover(progress = 64, onSkip = {}) }
                composeRule.onNodeWithTag("launch_cover_tip").performScrollTo().assertIsDisplayed()
                capture("launch_cover", viewport, dark, scale)
                composeRule.showWp2(viewport, dark, scale) { LaunchCover(progress = 82, onSkip = {}, slowAfterMillis = 0L) }
                composeRule.onNodeWithTag("launch_cover_skip").performScrollTo().assertIsDisplayed()
                assertInside("launch_cover_skip")
                capture("launch_cover_slow", viewport, dark, scale)
            }
        }
    }

    private fun androidx.compose.ui.test.junit4.ComposeTestRule.onAllNodesWithTagCount(tag: String): Int =
        onAllNodes(androidx.compose.ui.test.hasTestTag(tag)).fetchSemanticsNodes().size

    private fun assertInside(tag: String) {
        val node = composeRule.onNodeWithTag(tag).getUnclippedBoundsInRoot()
        val root = composeRule.onNodeWithTag("wp2_capture_root").getUnclippedBoundsInRoot()
        assertTrue(node.top >= root.top - 1.dp && node.bottom <= root.bottom + 1.dp, tag)
    }

    private fun capture(specimen: String, viewport: Wp2Viewport, dark: Boolean, scale: Float) {
        val fs = if (scale == 1f) "100" else "200"
        val name = specimen + "_" + viewport.widthDp + "x" + viewport.heightDp + "_" + (if (dark) "dark" else "light") + "_fs" + fs + ".png"
        val path = "src/test/screenshots/" + name
        composeRule.onNodeWithTag("wp2_capture_root").captureRoboImage(path)
        val bitmap = BitmapFactory.decodeFile(path) ?: error("missing " + path)
        assertEquals(viewport.widthDp, bitmap.width, name)
    }

    private fun animator(scale: Float) {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        Settings.Global.putFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, scale)
    }
}
