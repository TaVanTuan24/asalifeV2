package io.github.tavantuan24.asalife

import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import com.github.takahirom.roborazzi.captureRoboImage
import io.github.tavantuan24.asalife.feature.settings.SettingsPage
import io.github.tavantuan24.asalife.app.theme.AsaTheme
import io.github.tavantuan24.asalife.domain.overlay.BubbleEdge
import io.github.tavantuan24.asalife.domain.overlay.BubbleSize
import io.github.tavantuan24.asalife.feature.home.DialogueLineId
import io.github.tavantuan24.asalife.feature.overlay.FloatingAsaBubble
import io.github.tavantuan24.asalife.feature.overlay.FloatingAsaUiState
import io.github.tavantuan24.asalife.feature.overlay.OverlayConsentScreen
import io.github.tavantuan24.asalife.feature.overlay.QuickActionsPanel
import io.github.tavantuan24.asalife.feature.settings.SettingsScreen
import io.github.tavantuan24.asalife.fixtures.RenderHostApplication
import java.util.Locale
import kotlin.test.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], application = RenderHostApplication::class, qualifiers = "w411dp-h1400dp-xxhdpi")
class FloatingAsaGoldenTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    @Before
    fun locale() {
        Locale.setDefault(Locale.forLanguageTag("vi-VN"))
    }

    @Test
    fun overlayConsent_lightAndDark_matchGoldens() {
        showConsent(false)
        composeRule.onNodeWithTag("overlay_consent_allow").assertIsDisplayed()
        composeRule.onRoot().captureRoboImage("src/test/screenshots/s4_overlay_consent_light.png")
        showConsent(true)
        composeRule.onRoot().captureRoboImage("src/test/screenshots/s4_overlay_consent_dark.png")
    }

    @Test
    @Config(sdk = [36], qualifiers = "w411dp-h1400dp-xxhdpi", fontScale = 2.0f)
    fun overlayConsent_largeFont_lightAndDark_matchGoldens() {
        showConsent(false)
        composeRule.onNodeWithTag("overlay_consent_later").assertIsDisplayed()
        composeRule.onRoot().captureRoboImage("src/test/screenshots/s4_overlay_consent_large_light.png")
        showConsent(true)
        composeRule.onRoot().captureRoboImage("src/test/screenshots/s4_overlay_consent_large_dark.png")
    }

    @Test
    fun settingsFloating_lightAndDark_matchGoldens() {
        showSettings(false)
        composeRule.onNodeWithTag("settings_floating_asa").assertIsDisplayed()
        composeRule.onRoot().captureRoboImage("src/test/screenshots/s4_settings_floating_light.png")
        showSettings(true)
        composeRule.onRoot().captureRoboImage("src/test/screenshots/s4_settings_floating_dark.png")
    }

    @Test
    fun bubblePanel_lightAndDark_matchGoldens() {
        showPanel(false)
        composeRule.onNodeWithTag("quick_stop").assertIsDisplayed()
        composeRule.onRoot().captureRoboImage("src/test/screenshots/s4_bubble_panel_light.png")
        showPanel(true)
        composeRule.onRoot().captureRoboImage("src/test/screenshots/s4_bubble_panel_dark.png")
    }

    @Test
    fun bubbleSizes_lightAndDark_matchGoldens() {
        showSizes(false)
        assertEquals(3, composeRule.onAllNodesWithTag("floating_asa_character").fetchSemanticsNodes().size)
        composeRule.onRoot().captureRoboImage("src/test/screenshots/s4_bubble_sizes_light.png")
        showSizes(true)
        composeRule.onRoot().captureRoboImage("src/test/screenshots/s4_bubble_sizes_dark.png")
    }

    private fun showConsent(dark: Boolean) {
        composeRule.activity.setContent {
            AsaTheme(darkTheme = dark) {
                Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    OverlayConsentScreen(onAllow = {}, onLater = {}, onBack = {})
                }
            }
        }
        composeRule.waitForIdle()
    }

    private fun showSettings(dark: Boolean) {
        composeRule.activity.setContent {
            io.github.tavantuan24.asalife.app.theme.AsaV2Theme(darkTheme = dark) {
                Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    SettingsScreen(
                        soundEnabled = true,
                        onSoundChange = {},
                        onBack = {},
                        startPage = SettingsPage.CHARACTER,
                        floating = FloatingAsaUiState(
                            enabled = true,
                            size = BubbleSize.M,
                            notificationsBlocked = true,
                        ),
                        onFloatingChange = {},
                        onBubbleSize = {},
                    )
                }
            }
        }
        composeRule.waitForIdle()
    }

    private fun showPanel(dark: Boolean) {
        composeRule.activity.setContent {
            AsaTheme(darkTheme = dark) {
                Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    FloatingAsaBubble(
                        size = BubbleSize.M,
                        edge = BubbleEdge.RIGHT,
                        panelOpen = true,
                        line = DialogueLineId.TAP_1,
                        motionAllowed = false,
                        onTap = {},
                        onDrag = { _, _ -> },
                        onDragEnd = {},
                        onAction = {},
                        onGreetingFinished = {},
                    )
                }
            }
        }
        composeRule.waitForIdle()
    }

    private fun showSizes(dark: Boolean) {
        composeRule.activity.setContent {
            AsaTheme(darkTheme = dark) {
                Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    Column {
                        Row {
                            BubbleSize.entries.forEach { size ->
                                FloatingAsaBubble(
                                    size = size,
                                    edge = BubbleEdge.LEFT,
                                    panelOpen = false,
                                    line = null,
                                    motionAllowed = false,
                                    onTap = {},
                                    onDrag = { _, _ -> },
                                    onDragEnd = {},
                                    onAction = {},
                                    onGreetingFinished = {},
                                )
                            }
                        }
                        QuickActionsPanel(onAction = {})
                    }
                }
            }
        }
        composeRule.waitForIdle()
    }
}
