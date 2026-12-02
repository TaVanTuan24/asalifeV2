package io.github.tavantuan24.asalife

import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import io.github.tavantuan24.asalife.feature.settings.SettingsPage
import io.github.tavantuan24.asalife.app.theme.AsaTheme
import io.github.tavantuan24.asalife.feature.settings.SettingsScreen
import io.github.tavantuan24.asalife.fixtures.RenderHostApplication
import io.github.tavantuan24.asalife.platform.CharacterRenderMode
import java.util.Locale
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import androidx.compose.ui.test.performScrollTo
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = RenderHostApplication::class, qualifiers = "w411dp-h1400dp-xxhdpi")
class SettingsCharacterToggleUiTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    @Before
    fun locale() {
        Locale.setDefault(Locale.forLanguageTag("vi-VN"))
    }

    @Test
    fun toggle_reportsSpriteThenLive2d() {
        val modes = mutableListOf<CharacterRenderMode>()
        var mode by mutableStateOf(CharacterRenderMode.LIVE2D)
        composeRule.activity.setContent {
            io.github.tavantuan24.asalife.app.theme.AsaV2Theme {
                Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    SettingsScreen(
                        soundEnabled = true,
                        onSoundChange = {},
                        onBack = {},
                        startPage = SettingsPage.CHARACTER,
                        characterRenderMode = mode,
                        live2dModelName = "Hiyori",
                        live2dAvailable = true,
                        onCharacterRenderMode = {
                            modes += it
                            mode = it
                        },
                    )
                }
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("settings_character_render").assertIsOn().performClick()
        composeRule.onNodeWithTag("settings_character_render").assertIsOff()
        composeRule.onNodeWithTag("settings_character_render").performClick()
        composeRule.onNodeWithTag("settings_character_render").assertIsOn()
        assertEquals(listOf(CharacterRenderMode.SPRITE, CharacterRenderMode.LIVE2D), modes)
    }

    @Test
    fun licenseNotice_isShownWithTheToggle() {
        show(CharacterRenderMode.LIVE2D, onMode = {})
        composeRule.onNodeWithTag("settings_character_model").performScrollTo().assertIsDisplayed()
        // The Live2D licence sits in Giới thiệu, one tap back and down.
        composeRule.onNodeWithTag("settings_back").performClick()
        composeRule.onNodeWithTag("settings_open_about").performScrollTo().performClick()
        composeRule.onNodeWithTag("settings_live2d_license").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("© Live2D Inc.", substring = true).performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("settings_back").performClick()
        composeRule.onNodeWithTag("settings_open_character").performScrollTo().performClick()
        composeRule.onNodeWithText("chưa chạy được Live2D", substring = true).performScrollTo().assertIsDisplayed()
    }

    @Test
    fun toggleRowHint_tapShowsBubble_doesNotToggle() {
        val body = "Tắt để dùng hình 2D nhẹ hơn. Một số trang phục luôn hiển thị bằng hình 2D."
        var changes = 0
        show(CharacterRenderMode.SPRITE, onMode = { changes++ })
        assertTrue(composeRule.onAllNodesWithText(body).fetchSemanticsNodes().isEmpty())
        composeRule.onNodeWithTag("settings_character_render").performScrollTo()
            .assertTextContains("Nhân vật chuyển động (Live2D)").assertIsOff()
        composeRule.onNodeWithContentDescription(body).performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText(body).assertIsDisplayed()
        composeRule.onNodeWithTag("settings_character_render").assertIsOff()
        assertEquals(0, changes)
    }

    @Test
    fun toggleRowHint_isItsOwnTalkBackNode() {
        // TalkBack reads the row as "label, switch" and the (!) as a separate button, so the hint text is not read twice.
        val body = "Tắt để dùng hình 2D nhẹ hơn. Một số trang phục luôn hiển thị bằng hình 2D."
        show(CharacterRenderMode.SPRITE, onMode = {})
        composeRule.onNodeWithTag("settings_character_render").performScrollTo()
            .assert(!hasContentDescription(body, substring = true))
        composeRule.onNodeWithContentDescription(body).assertHasClickAction()
    }

    private fun show(mode: CharacterRenderMode, onMode: (CharacterRenderMode) -> Unit) {
        composeRule.activity.setContent {
            io.github.tavantuan24.asalife.app.theme.AsaV2Theme {
                Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    SettingsScreen(
                        soundEnabled = true,
                        onSoundChange = {},
                        onBack = {},
                        startPage = SettingsPage.CHARACTER,
                        characterRenderMode = mode,
                        live2dModelName = "Hiyori",
                        live2dAvailable = false,
                        onCharacterRenderMode = onMode,
                    )
                }
            }
        }
        composeRule.waitForIdle()
    }
}
