package io.github.tavantuan24.asalife

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ApplicationProvider
import io.github.tavantuan24.asalife.fixtures.TestAsaLifeApplication
import java.util.concurrent.TimeUnit
import org.junit.After
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowLooper

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = TestAsaLifeApplication::class, qualifiers = "w411dp-h891dp-xxhdpi")
class SettingsPrivacyUiTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    @After
    fun tearDown() {
        val app = ApplicationProvider.getApplicationContext<TestAsaLifeApplication>()
        runCatching { composeRule.activityRule.scenario.close() }
        app.deleteDatabaseDir()
    }

    @Test
    fun settings_showsUpdatedPrivacyCopy() {
        waitForTag("open_settings")
        composeRule.onNodeWithTag("open_settings").performClick()
        // The click can idle before chat prefs publish this row, and a deactivated copy is invisible to the merged tree.
        waitForTag("settings_open_data")
        composeRule.onNodeWithTag("settings_profile").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("settings_open_data").performScrollTo().performClick()
        waitForTag("settings_chat_privacy")
        composeRule.onNodeWithTag("settings_chat_privacy").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("settings_back").performClick()
        waitForTag("settings_open_schedule")
        composeRule.onNodeWithTag("settings_open_schedule").performScrollTo().performClick()
        waitForTag("settings_nudges")
        composeRule.onNodeWithTag("settings_nudges").performScrollTo().assertIsDisplayed()
    }

    private fun waitForTag(tag: String) {
        val deadline = System.nanoTime() + 15_000_000_000L
        while (System.nanoTime() < deadline) {
            ShadowLooper.idleMainLooper(50, TimeUnit.MILLISECONDS)
            composeRule.waitForIdle()
            if (composeRule.onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty()) return
        }
        error("Missing tag $tag")
    }
}
