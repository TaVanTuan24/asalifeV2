package io.github.tavantuan24.asalife

import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.room.execSQL
import androidx.room.useWriterConnection
import androidx.test.core.app.ApplicationProvider
import io.github.tavantuan24.asalife.fixtures.HeldStartupApplication
import io.github.tavantuan24.asalife.fixtures.StartupLoadGate
import io.github.tavantuan24.asalife.fixtures.StartupReadFailureApplication
import io.github.tavantuan24.asalife.fixtures.TestAsaLifeApplication
import io.github.tavantuan24.asalife.fixtures.clickWhenReady
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowLooper

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = StartupReadFailureApplication::class, qualifiers = "w411dp-h891dp-mdpi")
class StartupUiTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    @After
    fun tearDown() {
        StartupLoadGate.release()
        val app = ApplicationProvider.getApplicationContext<TestAsaLifeApplication>()
        runCatching { composeRule.activityRule.scenario.close() }
        app.deleteDatabaseDir()
    }

    @Test
    @Config(sdk = [36], application = HeldStartupApplication::class, qualifiers = "w411dp-h891dp-mdpi")
    fun loading_doesNotFlashWelcomeOrHome() {
        waitForTag("startup_loading")
        composeRule.onAllNodesWithTag("welcome_root").assertCountEquals(0)
        composeRule.onAllNodesWithTag("home_greeting").assertCountEquals(0)
        StartupLoadGate.release()
        waitForTag("welcome_continue")
        composeRule.onNodeWithTag("welcome_continue").assertExists()
        composeRule.onAllNodesWithTag("home_greeting").assertCountEquals(0)
        composeRule.onAllNodesWithTag("startup_loading").assertCountEquals(0)
    }

    @Test
    fun readError_exposesRetryAndDoesNotNavigate() {
        waitForTag("startup_error")
        composeRule.onNodeWithTag("startup_retry").assertExists()
        composeRule.onAllNodesWithTag("welcome_root").assertCountEquals(0)
        composeRule.onAllNodesWithTag("home_greeting").assertCountEquals(0)
        composeRule.onNodeWithTag("startup_retry").performClick()
        waitForSettledStartupError()
        composeRule.onAllNodesWithTag("welcome_root").assertCountEquals(0)
    }

    @Test
    fun repeatedRetry_recoversWithOneDestinationAndNoExtraGift() {
        waitForTag("startup_retry")
        composeRule.onNodeWithTag("startup_retry").performClick()
        waitForSettledStartupError()
        sql("DROP TRIGGER wp2_abort_init")
        composeRule.onNodeWithTag("startup_retry").performClick()
        waitForTag("welcome_continue")
        composeRule.onAllNodesWithTag("home_greeting").assertCountEquals(0)
        composeRule.clickWhenReady("welcome_continue")
        waitForTag("home_greeting")
        assertEquals(1, giftCount())
    }

    private fun sql(statement: String) {
        val app = ApplicationProvider.getApplicationContext<TestAsaLifeApplication>()
        runBlocking { app.ownedContainer.database.useWriterConnection { it.execSQL(statement) } }
    }

    private fun giftCount(): Int = runBlocking {
        val app = ApplicationProvider.getApplicationContext<TestAsaLifeApplication>()
        val id = app.ownedContainer.database.profileDao().findProfile()!!.id
        app.ownedContainer.database.walletDao().history(id).count { it.type == "GIFT" }
    }

    private fun waitForTag(tag: String) {
        val deadline = System.nanoTime() + 15_000_000_000L
        while (System.nanoTime() < deadline) {
            ShadowLooper.idleMainLooper(50, TimeUnit.MILLISECONDS)
            composeRule.waitForIdle()
            if (composeRule.onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty()) return
        }
        error("Missing tag " + tag)
    }

    private fun waitForSettledStartupError() {
        val deadline = System.nanoTime() + 15_000_000_000L
        var stable = 0
        while (System.nanoTime() < deadline) {
            ShadowLooper.idleMainLooper(50, TimeUnit.MILLISECONDS)
            composeRule.waitForIdle()
            if (composeRule.onAllNodesWithTag("welcome_root").fetchSemanticsNodes().isNotEmpty()) {
                error("Failed startup retry left the error screen")
            }
            val loading = composeRule.onAllNodesWithTag("startup_loading", useUnmergedTree = true)
                .fetchSemanticsNodes().isNotEmpty()
            val error = composeRule.onAllNodesWithTag("startup_error", useUnmergedTree = true)
                .fetchSemanticsNodes().isNotEmpty()
            if (error && !loading) {
                stable += 1
                if (stable >= 2) return
            } else {
                stable = 0
            }
        }
        error("Startup error did not settle after retry")
    }
}
