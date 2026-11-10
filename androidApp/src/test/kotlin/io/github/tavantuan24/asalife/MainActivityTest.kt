package io.github.tavantuan24.asalife

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.printToString
import androidx.test.core.app.ApplicationProvider
import io.github.tavantuan24.asalife.fixtures.TestAsaLifeApplication
import kotlinx.coroutines.runBlocking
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
class MainActivityTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    @After
    fun tearDown() {
        val app = ApplicationProvider.getApplicationContext<TestAsaLifeApplication>()
        runCatching { composeRule.activityRule.scenario.close() }
        app.deleteDatabaseDir()
    }

    @Test
    fun launch_showsPersistedProfileFiftyCoinsAndAsa() {
        waitForHome()
        org.junit.Assert.assertTrue(composeRule.onAllNodesWithText("Xin chào, Bạn!").fetchSemanticsNodes().isEmpty())
        org.junit.Assert.assertTrue(composeRule.onAllNodesWithTag("coin_balance").fetchSemanticsNodes().isEmpty())
        composeRule.onNodeWithContentDescription("Asa đang mỉm cười nhẹ.", substring = true).assertIsDisplayed()
        composeRule.onNodeWithTag("home_greeting").performClick()
        composeRule.onNodeWithContentDescription("Báo thức").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Cài đặt").assertIsDisplayed()
        composeRule.onNodeWithTag("tab_corner").performClick(); composeRule.onNodeWithTag("corner_shop").performClick()
        waitForText("Số dư: 50 xu")
        composeRule.onNodeWithText("Số dư: 50 xu").assertIsDisplayed()
        assertGiftCount(1)
    }

    @Test
    fun activityRecreation_keepsProfileAndSingleGift() {
        waitForHome()
        composeRule.activityRule.scenario.recreate()
        waitForHome()
        composeRule.onNodeWithTag("home_greeting").assertIsDisplayed()
        composeRule.onNodeWithTag("tab_corner").performClick(); composeRule.onNodeWithTag("corner_shop").performClick()
        waitForText("Số dư: 50 xu")
        composeRule.onNodeWithText("Số dư: 50 xu").assertIsDisplayed()
        assertGiftCount(1)
    }

    private fun waitForText(text: String) {
        val deadline = System.nanoTime() + 15_000_000_000L
        while (System.nanoTime() < deadline) {
            ShadowLooper.idleMainLooper(50, TimeUnit.MILLISECONDS)
            composeRule.waitForIdle()
            if (composeRule.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty()) return
        }
        throw AssertionError("Missing text: " + text + "\n" + composeRule.onRoot(useUnmergedTree = true).printToString())
    }

    private fun waitForHome() {
        // Room resumes on the Android main looper. Compose waitUntil only advances the
        // test clock, so idle the looper until the persisted greeting is on screen.
        val deadline = System.nanoTime() + 15_000_000_000L
        while (System.nanoTime() < deadline) {
            ShadowLooper.idleMainLooper(50, TimeUnit.MILLISECONDS)
            composeRule.waitForIdle()
            if (composeRule.onAllNodesWithTag("home_greeting").fetchSemanticsNodes().isNotEmpty()) {
                composeRule.onNodeWithTag("home_greeting").assertIsDisplayed()
                return
            }
        }
        throw AssertionError("Home content was not shown\n" + composeRule.onRoot(useUnmergedTree = true).printToString())
    }

    private fun assertGiftCount(expected: Int) {
        val app = ApplicationProvider.getApplicationContext<TestAsaLifeApplication>()
        val count = runBlocking { app.ownedContainer.database.walletDao().count() }
        org.junit.Assert.assertEquals(expected, count)
    }
}
