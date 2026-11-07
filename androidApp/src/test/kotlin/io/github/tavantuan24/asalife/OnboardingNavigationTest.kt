package io.github.tavantuan24.asalife

import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ApplicationProvider
import io.github.tavantuan24.asalife.fixtures.FreshInstallApplication
import io.github.tavantuan24.asalife.fixtures.TestAsaLifeApplication
import java.util.concurrent.TimeUnit
import org.junit.After
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowLooper

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = FreshInstallApplication::class, qualifiers = "w411dp-h891dp-xxhdpi")
class OnboardingNavigationTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    @After
    fun tearDown() {
        val app = ApplicationProvider.getApplicationContext<TestAsaLifeApplication>()
        runCatching { composeRule.activityRule.scenario.close() }
        app.deleteDatabaseDir()
    }

    @Test
    fun backOnFirstQuestion_finishesTheActivity() {
        waitForTag("onboarding_next")
        composeRule.onAllNodesWithTag("onboarding_skip").assertCountEquals(0)
        composeRule.onAllNodesWithTag("home_menu").assertCountEquals(0)
        composeRule.activity.onBackPressedDispatcher.onBackPressed()
        ShadowLooper.idleMainLooper()
        composeRule.waitForIdle()
        assertTrue(composeRule.activity.isFinishing)
    }

    @Test
    @Config(
        sdk = [36],
        application = FreshInstallApplication::class,
        qualifiers = "w411dp-h891dp-xxhdpi",
        fontScale = 2.0f,
    )
    fun largeFont_canReachNext() {
        waitForTag("onboarding_root")
        composeRule.onNodeWithTag("onboarding_next").performScrollTo().assertIsDisplayed()
        composeRule.onAllNodesWithTag("onboarding_skip").assertCountEquals(0)
        assertFalse(composeRule.activity.isFinishing)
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
