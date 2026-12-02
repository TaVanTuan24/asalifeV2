package io.github.tavantuan24.asalife

import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import com.github.takahirom.roborazzi.captureRoboImage
import io.github.tavantuan24.asalife.feature.settings.SettingsPage
import io.github.tavantuan24.asalife.app.theme.AsaTheme
import io.github.tavantuan24.asalife.app.theme.AsaV2Theme
import io.github.tavantuan24.asalife.art.AsaAnimationState
import io.github.tavantuan24.asalife.art.AsaExpression
import io.github.tavantuan24.asalife.art.AsaReactionPhase
import io.github.tavantuan24.asalife.domain.model.UserProfile
import io.github.tavantuan24.asalife.feature.home.AsaPresentationState
import io.github.tavantuan24.asalife.feature.home.HomeScreen
import io.github.tavantuan24.asalife.feature.home.HomeUiState
import io.github.tavantuan24.asalife.feature.settings.SettingsScreen
import io.github.tavantuan24.asalife.fixtures.RenderHostApplication
import io.github.tavantuan24.asalife.platform.CharacterRenderMode
import java.util.Locale
import kotlin.time.Instant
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
class Sprint6GoldenTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    @Before
    fun locale() {
        Locale.setDefault(Locale.forLanguageTag("vi-VN"))
    }

    @Test
    fun homeLive2dPlaceholder_matchesGolden() {
        val now = Instant.parse("2026-11-05T08:00:00Z")
        composeRule.activity.setContent {
            AsaV2Theme {
                Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    HomeScreen(
                        state = HomeUiState.Content(UserProfile("p", "Bạn", "UNSET", 0L), 0L),
                        onRetry = {},
                        onOpenSettings = {},
                        character = AsaPresentationState(
                            AsaAnimationState(
                                AsaExpression.IDLE,
                                AsaReactionPhase.REST,
                                now,
                                now,
                                null,
                                now,
                                now,
                                null,
                                now,
                            ),
                            null,
                        ),
                        motionAllowed = false,
                        characterRenderMode = CharacterRenderMode.LIVE2D,
                        live2dAvailable = true,
                        live2dContent = { _, _, _ ->
                            Box(
                                Modifier
                                    .fillMaxSize()
                                    .background(Color(0xFF8EC7FF))
                                    .testTag("live2d_stage"),
                            ) {
                                Text("Live2D")
                            }
                        },
                    )
                }
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Live2D").assertIsDisplayed()
        composeRule.onRoot().captureRoboImage("src/test/screenshots/s6_home_live2d_placeholder.png")
    }

    @Test
    @Config(sdk = [36], qualifiers = "w411dp-h1400dp-xxhdpi")
    fun settingsCharacterToggle_matchesGolden() {
        composeRule.activity.setContent {
            io.github.tavantuan24.asalife.app.theme.AsaV2Theme {
                Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    SettingsScreen(
                        soundEnabled = true,
                        onSoundChange = {},
                        onBack = {},
                        startPage = SettingsPage.CHARACTER,
                        characterRenderMode = CharacterRenderMode.LIVE2D,
                        live2dModelName = "Hiyori",
                        live2dAvailable = true,
                        onCharacterRenderMode = {},
                    )
                }
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("settings_character_render").assertIsDisplayed()
        composeRule.onRoot().captureRoboImage("src/test/screenshots/s6_settings_character_toggle.png")
    }
}
