package io.github.tavantuan24.asalife

import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import io.github.tavantuan24.asalife.feature.settings.SettingsPage
import io.github.tavantuan24.asalife.app.theme.AsaTheme
import io.github.tavantuan24.asalife.domain.overlay.BubbleSize
import io.github.tavantuan24.asalife.feature.overlay.FloatingAsaUiState
import io.github.tavantuan24.asalife.feature.overlay.OverlayConsentScreen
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

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = RenderHostApplication::class, qualifiers = "w411dp-h1400dp-xxhdpi")
class OverlayConsentUiTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    @Before
    fun locale() {
        Locale.setDefault(Locale.forLanguageTag("vi-VN"))
    }

    @Test
    fun consent_allowAndLater_areExplicit_andBackWithoutPermissionLeavesTheToggleOff() {
        var allows = 0
        var laters = 0
        showConsent(onAllow = { allows += 1 }, onLater = { laters += 1 })
        composeRule.onNodeWithText("không đọc nội dung màn hình", substring = true).assertIsDisplayed()
        composeRule.onNodeWithTag("overlay_consent_allow").performClick()
        composeRule.onNodeWithTag("overlay_consent_later").performClick()
        assertEquals(1, allows)
        assertEquals(1, laters)
        showSettings(FloatingAsaUiState(enabled = false, missingPermission = true))
        composeRule.onNodeWithTag("settings_floating_asa").performScrollTo().assertIsOff()
        composeRule.onNodeWithTag("floating_asa_banner").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("mọi tính năng khác vẫn dùng bình thường", substring = true).assertIsDisplayed()
    }

    @Test
    fun notificationDenied_showsTheBanner_andLeavesTheBubbleEnabled() {
        showSettings(FloatingAsaUiState(enabled = true, notificationsBlocked = true, size = BubbleSize.M))
        composeRule.onNodeWithTag("settings_floating_asa").performScrollTo().assertIsOn()
        composeRule.onNodeWithText("Không có thông báo thường trực", substring = true).performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("bubble_size_m").performScrollTo().assertIsDisplayed()
    }

    private fun showConsent(onAllow: () -> Unit, onLater: () -> Unit) {
        composeRule.activity.setContent {
            AsaTheme {
                Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    OverlayConsentScreen(onAllow = onAllow, onLater = onLater, onBack = {})
                }
            }
        }
        composeRule.waitForIdle()
    }

    private fun showSettings(state: FloatingAsaUiState) {
        composeRule.activity.setContent {
            io.github.tavantuan24.asalife.app.theme.AsaV2Theme {
                Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    SettingsScreen(
                        soundEnabled = true,
                        onSoundChange = {},
                        onBack = {},
                        startPage = SettingsPage.CHARACTER,
                        floating = state,
                        onFloatingChange = {},
                        onBubbleSize = {},
                    )
                }
            }
        }
        composeRule.waitForIdle()
    }
}
