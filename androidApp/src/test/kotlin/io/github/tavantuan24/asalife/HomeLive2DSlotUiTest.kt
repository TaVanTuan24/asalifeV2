package io.github.tavantuan24.asalife

import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import io.github.tavantuan24.asalife.app.theme.AsaTheme
import io.github.tavantuan24.asalife.app.theme.AsaV2Theme
import io.github.tavantuan24.asalife.art.AsaAnimationState
import io.github.tavantuan24.asalife.art.AsaExpression
import io.github.tavantuan24.asalife.art.AsaReactionPhase
import io.github.tavantuan24.asalife.domain.model.UserProfile
import io.github.tavantuan24.asalife.feature.home.AsaPresentationState
import io.github.tavantuan24.asalife.feature.home.HomeScreen
import io.github.tavantuan24.asalife.feature.home.HomeUiState
import io.github.tavantuan24.asalife.fixtures.RenderHostApplication
import io.github.tavantuan24.asalife.live2d.Live2DStageHost
import io.github.tavantuan24.asalife.platform.CharacterRenderMode
import io.github.tavantuan24.asalife.platform.Live2DModelInfo
import java.util.Locale
import kotlin.test.assertEquals
import kotlin.time.Instant
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = RenderHostApplication::class, qualifiers = "w411dp-h1200dp-xxhdpi")
class HomeLive2DSlotUiTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    @Before
    fun locale() {
        Locale.setDefault(Locale.forLanguageTag("vi-VN"))
    }

    @Test
    fun live2dBranch_keepsLabelledActionsAndBoundedCharacter() {
        var taps = 0
        show(live2d = true, onTap = { taps += 1 })
        composeRule.onNodeWithTag("home_greeting").assertIsDisplayed()
        composeRule.onNodeWithTag("home_chat").assertIsDisplayed()
        composeRule.onNodeWithTag("live2d_stage").assertIsDisplayed()
        composeRule.onNodeWithTag("asa_character").assertIsDisplayed().performClick()
        composeRule.onNodeWithTag("home_chat").performClick()
        composeRule.onNodeWithText("Nhắn cho Asa").assertIsDisplayed()
        assertEquals(1, taps)
    }

    @Test
    fun returningToLive2d_showsTheStageAfterFailureClears() {
        var mode by mutableStateOf(CharacterRenderMode.LIVE2D)
        var failed by mutableStateOf(false)
        val now = Instant.parse("2026-11-05T08:00:00Z")
        composeRule.activity.setContent {
            AsaV2Theme {
                Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    HomeScreen(
                        state = HomeUiState.Content(UserProfile("p", "Bạn", "UNSET", 0L), 0L),
                        onRetry = {},
                        onOpenAlarms = {},
                        onOpenSettings = {},
                        character = presentation(now),
                        motionAllowed = false,
                        characterRenderMode = mode,
                        live2dAvailable = true,
                        live2dFailed = failed,
                        onLive2dFailed = { failed = true },
                        live2dContent = { _, _, onFailed ->
                            Box(
                                Modifier
                                    .fillMaxSize()
                                    .testTag("live2d_stage")
                                    .clickable(onClick = onFailed),
                            ) {
                                Text("Live2D")
                            }
                        },
                    )
                }
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("live2d_stage").assertIsDisplayed().performClick()
        composeRule.waitForIdle()
        composeRule.onAllNodesWithTag("live2d_stage").assertCountEquals(0)
        composeRule.runOnIdle { mode = CharacterRenderMode.SPRITE }
        composeRule.waitForIdle()
        composeRule.runOnIdle { mode = CharacterRenderMode.LIVE2D }
        composeRule.waitForIdle()
        composeRule.onAllNodesWithTag("live2d_stage").assertCountEquals(0)
        composeRule.runOnIdle { failed = false }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("live2d_stage").assertIsDisplayed()
    }

    @Test
    fun offThenOn_remountsLive2dSlot_andLaterFailureFallsBackToSprite() {
        var mode by mutableStateOf(CharacterRenderMode.LIVE2D)
        var failed by mutableStateOf(false)
        var mounts by mutableIntStateOf(0)
        val now = Instant.parse("2026-11-05T08:00:00Z")
        composeRule.activity.setContent {
            AsaV2Theme {
                Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    HomeScreen(
                        state = HomeUiState.Content(UserProfile("p", "Bạn", "UNSET", 0L), 0L),
                        onRetry = {},
                        onOpenAlarms = {},
                        onOpenSettings = {},
                        character = presentation(now),
                        motionAllowed = false,
                        characterRenderMode = mode,
                        live2dAvailable = true,
                        live2dFailed = failed,
                        onLive2dFailed = { failed = true },
                        live2dContent = { _, _, onFailed ->
                            DisposableEffect(Unit) {
                                mounts += 1
                                onDispose { }
                            }
                            Box(
                                Modifier
                                    .fillMaxSize()
                                    .testTag("live2d_stage")
                                    .clickable(onClick = onFailed),
                            ) {
                                Text("Live2D")
                            }
                        },
                    )
                }
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("live2d_stage").assertIsDisplayed()
        composeRule.onAllNodesWithTag("asa_motion", useUnmergedTree = true).assertCountEquals(0)
        assertEquals(1, mounts)
        composeRule.runOnIdle { mode = CharacterRenderMode.SPRITE }
        composeRule.waitForIdle()
        composeRule.onAllNodesWithTag("live2d_stage").assertCountEquals(0)
        composeRule.onAllNodesWithTag("asa_motion", useUnmergedTree = true).assertCountEquals(1)
        composeRule.onNodeWithTag("asa_character").assertIsDisplayed()
        composeRule.runOnIdle { mode = CharacterRenderMode.LIVE2D }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("live2d_stage").assertIsDisplayed()
        composeRule.onAllNodesWithTag("asa_motion", useUnmergedTree = true).assertCountEquals(0)
        assertEquals(2, mounts)
        composeRule.onNodeWithTag("live2d_stage").performClick()
        composeRule.waitForIdle()
        composeRule.onAllNodesWithTag("live2d_stage").assertCountEquals(0)
        composeRule.onAllNodesWithTag("asa_motion", useUnmergedTree = true).assertCountEquals(1)
        composeRule.onNodeWithTag("asa_character").assertIsDisplayed()
    }

    @Test
    fun stageFactoryFailure_fallsBackToSprite_andCanTryAgain() {
        var mode by mutableStateOf(CharacterRenderMode.LIVE2D)
        var failed by mutableStateOf(false)
        var mounts by mutableIntStateOf(0)
        val now = Instant.parse("2026-11-05T08:00:00Z")
        composeRule.activity.setContent {
            AsaV2Theme {
                Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    HomeScreen(
                        state = HomeUiState.Content(UserProfile("p", "Bạn", "UNSET", 0L), 0L),
                        onRetry = {},
                        onOpenAlarms = {},
                        onOpenSettings = {},
                        character = presentation(now),
                        motionAllowed = false,
                        characterRenderMode = mode,
                        live2dAvailable = true,
                        live2dFailed = failed,
                        onLive2dFailed = { failed = true },
                        live2dContent = { motionAllowed, onTap, onFailed ->
                            Live2DStageHost(
                                model = Live2DModelInfo("hiyori", "Hiyori", "live2d/hiyori/Hiyori.model3.json"),
                                motionAllowed = motionAllowed,
                                onTap = onTap,
                                onFailed = onFailed,
                                stageFactory = {
                                    mounts += 1
                                    error("TextureView")
                                },
                            )
                        },
                    )
                }
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("asa_character").assertIsDisplayed()
        composeRule.onAllNodesWithTag("live2d_stage").assertCountEquals(0)
        assertEquals(1, mounts)
        assertEquals(true, failed)
        composeRule.runOnIdle { mode = CharacterRenderMode.SPRITE }
        composeRule.waitForIdle()
        composeRule.runOnIdle {
            failed = false
            mode = CharacterRenderMode.LIVE2D
        }
        composeRule.waitForIdle()
        assertEquals(2, mounts)
        composeRule.onNodeWithTag("asa_character").assertIsDisplayed()
        composeRule.onAllNodesWithTag("live2d_stage").assertCountEquals(0)
    }

    @Test
    fun spriteBranch_hidesTheLive2dSlot() {
        show(live2d = false, onTap = {})
        composeRule.onNodeWithTag("asa_character").assertIsDisplayed()
        composeRule.onAllNodesWithTag("live2d_stage").assertCountEquals(0)
        composeRule.onNodeWithTag("home_greeting").assertIsDisplayed()
    }

    private fun show(live2d: Boolean, onTap: () -> Unit) {
        val now = Instant.parse("2026-11-05T08:00:00Z")
        composeRule.activity.setContent {
            AsaV2Theme {
                Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    HomeScreen(
                        state = HomeUiState.Content(UserProfile("p", "Bạn", "UNSET", 0L), 0L),
                        onRetry = {},
                        onOpenAlarms = {},
                        onOpenSettings = {},
                        onTapAsa = onTap,
                        character = presentation(now),
                        motionAllowed = false,
                        characterRenderMode = if (live2d) CharacterRenderMode.LIVE2D else CharacterRenderMode.SPRITE,
                        live2dAvailable = live2d,
                        live2dContent = { _, tap, _ ->
                            Box(
                                Modifier
                                    .fillMaxSize()
                                    .background(Color(0x5532A4FF))
                                    .testTag("live2d_stage")
                                    .clickable(onClick = tap),
                            ) {
                                Text("Live2D")
                            }
                        },
                    )
                }
            }
        }
        composeRule.waitForIdle()
    }

    private fun presentation(now: Instant) = AsaPresentationState(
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
    )
}
