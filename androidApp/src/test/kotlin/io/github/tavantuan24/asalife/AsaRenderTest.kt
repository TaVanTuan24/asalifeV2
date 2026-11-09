package io.github.tavantuan24.asalife

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.activity.compose.setContent
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import com.github.takahirom.roborazzi.captureRoboImage
import io.github.tavantuan24.asalife.app.theme.AsaTheme
import io.github.tavantuan24.asalife.art.AsaCharacter
import io.github.tavantuan24.asalife.art.AsaExpression
import io.github.tavantuan24.asalife.app.App
import io.github.tavantuan24.asalife.app.AppContainer
import io.github.tavantuan24.asalife.domain.model.HomeSnapshot
import io.github.tavantuan24.asalife.domain.model.UserProfile
import io.github.tavantuan24.asalife.domain.repository.ProfileRepository
import io.github.tavantuan24.asalife.domain.time.TimeEnvironment
import io.github.tavantuan24.asalife.domain.time.TimeZoneProvider
import io.github.tavantuan24.asalife.platform.UnsupportedAlarmScheduler
import io.github.tavantuan24.asalife.platform.UnsupportedCompanionChatGateway
import io.github.tavantuan24.asalife.platform.UnsupportedOverlayController
import io.github.tavantuan24.asalife.platform.UnsupportedReason
import io.github.tavantuan24.asalife.platform.UnsupportedSpeechEngine
import io.github.tavantuan24.asalife.feature.home.asaDescription
import io.github.tavantuan24.asalife.fixtures.RenderHostApplication
import java.util.Locale
import kotlin.time.Clock
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.datetime.TimeZone
import org.junit.After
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
@Config(sdk = [36], application = RenderHostApplication::class, qualifiers = "w411dp-h1200dp-xxhdpi")
class AsaRenderTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    @Before
    fun setLocale() {
        Locale.setDefault(Locale.forLanguageTag("vi-VN"))
    }

    @After
    fun tearDown() {
        runCatching { composeRule.activityRule.scenario.close() }
    }

    @Test
    fun home_light_matchesGolden() {
        showDeterministicHome()
        composeRule.onNodeWithContentDescription("Asa đang mỉm cười nhẹ.", substring = true).assertIsDisplayed()
        org.junit.Assert.assertTrue(composeRule.onAllNodesWithTag("coin_balance").fetchSemanticsNodes().isEmpty())
        composeRule.onNodeWithTag("home_menu").performClick()
        val density = composeRule.density.density
        val bounds = composeRule.onNodeWithTag("open_alarms").getUnclippedBoundsInRoot()
        assertTrue(bounds.bottom - bounds.top >= 48.dp)
        assertTrue(bounds.right - bounds.left >= 48.dp)
        val schedule = composeRule.onNodeWithTag("open_schedule").getUnclippedBoundsInRoot()
        val inventory = composeRule.onNodeWithTag("open_inventory").getUnclippedBoundsInRoot()
        val settings = composeRule.onNodeWithTag("open_settings").getUnclippedBoundsInRoot()
        assertTrue(schedule.bottom - schedule.top >= 48.dp)
        assertTrue(schedule.right - schedule.left >= 48.dp)
        assertTrue(inventory.bottom - inventory.top >= 48.dp)
        assertTrue(settings.bottom - settings.top >= 48.dp)
        assertTrue(settings.right - settings.left >= 48.dp)
        assertEquals(bounds.bottom - bounds.top, schedule.bottom - schedule.top)
        assertEquals(bounds.bottom - bounds.top, inventory.bottom - inventory.top)
        assertEquals(bounds.bottom - bounds.top, settings.bottom - settings.top)
        assertTrue(density > 0f)
        composeRule.onRoot().captureRoboImage("src/test/screenshots/home_light.png")
    }

    @Test
    @Config(sdk = [36], qualifiers = "w411dp-h1600dp-xxhdpi", fontScale = 2.0f)
    fun home_lightLargeFont_matchesGolden() {
        showDeterministicHome()
        assertHomeLabelsFit()
        composeRule.onRoot().captureRoboImage("src/test/screenshots/home_light_large_font.png")
    }

    @Test
    @Config(sdk = [36], qualifiers = "w411dp-h1600dp-night-xxhdpi", fontScale = 2.0f)
    fun home_darkLargeFont_matchesGolden() {
        showDeterministicHome()
        org.junit.Assert.assertTrue(composeRule.onAllNodesWithText("Xin chào, Bạn!").fetchSemanticsNodes().isEmpty())
        org.junit.Assert.assertTrue(composeRule.onAllNodesWithTag("coin_balance").fetchSemanticsNodes().isEmpty())
        composeRule.onNodeWithContentDescription("Asa đang mỉm cười nhẹ.", substring = true).assertIsDisplayed()
        assertHomeLabelsFit()
        composeRule.onRoot().captureRoboImage("src/test/screenshots/home_dark_large_font.png")
    }

    @Test
    fun fiveExpressions_lightAndDark_matchGoldens() {
        composeRule.activity.setContent { ExpressionSheet(darkTheme = false) }
        composeRule.waitForIdle()
        AsaExpression.entries.forEach { expression ->
            composeRule.onNodeWithContentDescription(description(expression)).assertIsDisplayed()
        }
        composeRule.onRoot().captureRoboImage("src/test/screenshots/asa_expressions_light.png")
        composeRule.activity.setContent { ExpressionSheet(darkTheme = true) }
        composeRule.waitForIdle()
        AsaExpression.entries.forEach { expression ->
            composeRule.onNodeWithContentDescription(description(expression)).assertIsDisplayed()
        }
        composeRule.onRoot().captureRoboImage("src/test/screenshots/asa_expressions_dark.png")
    }

    private fun assertHomeLabelsFit() {
        composeRule.onNodeWithTag("home_menu").performClick()
        val heights = listOf("open_schedule", "open_inventory", "open_alarms", "open_settings").map { tag ->
            val node = composeRule.onNodeWithTag(tag)
            node.assertIsDisplayed()
            val bounds = node.getUnclippedBoundsInRoot()
            assertTrue(bounds.bottom - bounds.top >= 48.dp)
            assertTrue(bounds.right - bounds.left >= 48.dp)
            bounds.bottom - bounds.top
        }
        assertEquals(heights[0], heights[1])
        assertEquals(heights[0], heights[2])
        assertEquals(heights[0], heights[3])
    }

    private fun waitForHome() {
        composeRule.waitUntil(timeoutMillis = 15_000) {
            runCatching { composeRule.onNodeWithTag("asa_character").assertIsDisplayed() }.isSuccess
        }
    }

    private fun showDeterministicHome() {
        val profile = UserProfile("profile", "Bạn", "UNSET", 0L)
        composeRule.activity.setContent {
            AsaTheme {
                io.github.tavantuan24.asalife.feature.home.HomeScreen(
                    state = io.github.tavantuan24.asalife.feature.home.HomeUiState.Content(profile, 50L),
                    onRetry = {},
                    onOpenAlarms = {},
                    onOpenSettings = {},
                    character = io.github.tavantuan24.asalife.feature.home.AsaPresentationState(
                        io.github.tavantuan24.asalife.art.AsaAnimationState(
                            AsaExpression.IDLE,
                            io.github.tavantuan24.asalife.art.AsaReactionPhase.REST,
                            kotlin.time.Instant.parse("2026-11-03T12:00:00Z"),
                            kotlin.time.Instant.parse("2026-11-03T12:00:00Z"),
                            null,
                            kotlin.time.Instant.parse("2026-11-03T12:00:00Z"),
                            kotlin.time.Instant.parse("2026-11-03T12:00:00Z"),
                            null,
                            kotlin.time.Instant.parse("2026-11-03T13:00:00Z"),
                        ),
                        null,
                    ),
                    motionAllowed = false,
                )
            }
        }
        composeRule.waitForIdle()
    }

    private fun description(expression: AsaExpression): String = when (expression) {
        AsaExpression.IDLE -> "Asa đang mỉm cười nhẹ."
        AsaExpression.HAPPY -> "Asa đang vui vẻ."
        AsaExpression.SLEEPY -> "Asa đang buồn ngủ."
        AsaExpression.TALKING -> "Asa đang trò chuyện."
        AsaExpression.CELEBRATING -> "Asa đang ăn mừng."
    }
}

@Composable
private fun ExpressionSheet(darkTheme: Boolean) {
    AsaTheme(darkTheme = darkTheme) {
        Column(
            Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.background)
                .padding(8.dp),
        ) {
            AsaExpression.entries.forEach { expression ->
                Row(Modifier.padding(vertical = 4.dp)) {
                    AsaCharacter(
                        expression = expression,
                        modifier = Modifier.size(width = 120.dp, height = 150.dp),
                        contentDescription = asaDescription(expression),
                    )
                    Text(
                        text = asaDescription(expression),
                        color = MaterialTheme.colorScheme.onBackground,
                        modifier = Modifier.padding(start = 8.dp),
                    )
                }
            }
        }
    }
}
