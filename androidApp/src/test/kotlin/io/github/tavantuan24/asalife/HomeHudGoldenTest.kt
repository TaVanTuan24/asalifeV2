package io.github.tavantuan24.asalife

import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import com.dropbox.differ.SimpleImageComparator
import com.github.takahirom.roborazzi.RoborazziOptions
import com.github.takahirom.roborazzi.captureRoboImage
import io.github.tavantuan24.asalife.app.theme.AsaV2Theme
import io.github.tavantuan24.asalife.art.AsaAnimationState
import io.github.tavantuan24.asalife.art.AsaExpression
import io.github.tavantuan24.asalife.art.AsaReactionPhase
import io.github.tavantuan24.asalife.domain.model.UserProfile
import io.github.tavantuan24.asalife.feature.home.AsaPresentationState
import io.github.tavantuan24.asalife.feature.home.DialogueLineId
import io.github.tavantuan24.asalife.feature.home.HomeScreen
import io.github.tavantuan24.asalife.feature.home.HomeUiState
import io.github.tavantuan24.asalife.feature.home.TodayTasks
import io.github.tavantuan24.asalife.fixtures.RenderHostApplication
import java.util.Locale
import kotlin.time.Instant
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], application = RenderHostApplication::class, qualifiers = "w393dp-h851dp-xxhdpi")
class HomeHudGoldenTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    @Before
    fun locale() {
        Locale.setDefault(Locale.forLanguageTag("vi-VN"))
    }

    @Test
    fun hudWithBubble_lightAndDark_andChipsOpenTheirTabs() {
        var opened = ""
        show(TodayTasks(2, 5), dark = false, onTasks = { opened += "tasks;" }, onCorner = { opened += "corner;" })
        composeRule.onNodeWithTag("home_coins").assertIsDisplayed().performClick()
        composeRule.onNodeWithTag("home_tasks").assertIsDisplayed().performClick()
        assertEquals("corner;tasks;", opened)
        composeRule.onRoot().captureRoboImage("src/test/screenshots/home_hud_light.png")
        show(TodayTasks(2, 5), dark = true)
        // Native raster edges on this dark frame move by about 0.27 in color distance.
        // A shifted control is much farther, so the allowed pixel ratio stays at zero.
        composeRule.onRoot().captureRoboImage(
            "src/test/screenshots/home_hud_dark.png",
            roborazziOptions = RoborazziOptions(
                compareOptions = RoborazziOptions.CompareOptions(
                    imageComparator = SimpleImageComparator(maxDistance = 0.35f),
                ),
            ),
        )
    }

    @Test
    fun unknownOrEmptyTasks_showOnlyTheCoins() {
        show(null, dark = false)
        composeRule.onNodeWithTag("home_coins").assertIsDisplayed()
        composeRule.onNodeWithTag("home_tasks").assertDoesNotExist()
        show(TodayTasks(0, 0), dark = false)
        composeRule.onNodeWithTag("home_tasks").assertDoesNotExist()
    }

    @Test
    @Config(sdk = [36], application = RenderHostApplication::class, qualifiers = "w360dp-h640dp-xxhdpi", fontScale = 2f)
    fun largeText_bubbleStaysBelowTheHud() {
        show(TodayTasks(5, 5), dark = false)
        val hud = composeRule.onNodeWithTag("home_hud").getUnclippedBoundsInRoot()
        val bubble = composeRule.onNodeWithTag("asa_bubble").getUnclippedBoundsInRoot()
        assertTrue("bubble ${bubble.top} overlaps HUD ${hud.bottom}", bubble.top >= hud.bottom)
        composeRule.onRoot().captureRoboImage("src/test/screenshots/home_hud_large_light.png")
    }

    private fun show(tasks: TodayTasks?, dark: Boolean, onTasks: () -> Unit = {}, onCorner: () -> Unit = {}) {
        val at = Instant.parse("2026-11-03T12:00:00Z")
        composeRule.activity.setContent {
            AsaV2Theme(darkTheme = dark) {
                Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    HomeScreen(
                        state = HomeUiState.Content(profile = UserProfile("p", "Bạn", "UNSET", 0L), coinBalance = 1250L),
                        onRetry = {},
                        onOpenSettings = {},
                        character = AsaPresentationState(
                            AsaAnimationState(AsaExpression.HAPPY, AsaReactionPhase.REST, at, at, null, at, at, null, at),
                            DialogueLineId.TAP_1,
                        ),
                        motionAllowed = false,
                        modifier = Modifier.fillMaxSize(),
                        tasks = tasks,
                        onOpenTasks = onTasks,
                        onOpenCorner = onCorner,
                    )
                }
            }
        }
        composeRule.waitForIdle()
    }
}
