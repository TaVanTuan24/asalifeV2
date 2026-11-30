package io.github.tavantuan24.asalife

import androidx.activity.compose.setContent
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import io.github.tavantuan24.asalife.app.theme.AsaV2Theme
import io.github.tavantuan24.asalife.feature.corner.OutfitLoad
import io.github.tavantuan24.asalife.feature.corner.OutfitLoadingOverlay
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
@Config(sdk = [36], application = RenderHostApplication::class, qualifiers = "w411dp-h891dp-xxhdpi")
class OutfitLoadingOverlayUiTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    @Before
    fun locale() {
        Locale.setDefault(Locale.forLanguageTag("vi-VN"))
    }

    @Test
    fun buttonStaysLockedUntilTheModelIsReady() {
        var progress by mutableIntStateOf(40)
        var done by mutableStateOf(false)
        var seen = 0
        var dismissed = 0
        composeRule.activity.setContent {
            AsaV2Theme(darkTheme = false) {
                OutfitLoadingOverlay(
                    load = OutfitLoad("outfit.yukata.v1", "Yukata"),
                    progress = progress,
                    done = done,
                    onSeeAsa = { seen += 1 },
                    onDismiss = { dismissed += 1 },
                ) {}
            }
        }
        composeRule.mainClock.advanceTimeBy(1_000)
        composeRule.onNodeWithText("Asa đang thay Yukata").assertExists()
        composeRule.onNodeWithTag("outfit_loading_percent").assertTextEquals("40%")
        composeRule.onNodeWithTag("outfit_loading_see_asa").assertIsNotEnabled()
        // A tap on the dimmed screen does nothing while loading.
        composeRule.onNodeWithTag("outfit_loading").performClick()
        assertEquals(0, dismissed)

        // 99% from the GL thread is still not ready: only the first frame on screen finishes it.
        progress = 99
        composeRule.mainClock.advanceTimeBy(1_000)
        composeRule.onNodeWithTag("outfit_loading_see_asa").assertIsNotEnabled()

        progress = 100
        done = true
        composeRule.mainClock.advanceTimeBy(1_000)
        composeRule.onNodeWithText("Asa đã mặc Yukata").assertExists()
        composeRule.onNodeWithTag("outfit_loading_percent").assertTextEquals("100%")
        composeRule.onNodeWithTag("outfit_loading_see_asa").assertIsEnabled().performClick()
        assertEquals(1, seen)
    }
}
