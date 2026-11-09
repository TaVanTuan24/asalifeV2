package io.github.tavantuan24.asalife

import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.room.execSQL
import androidx.room.useWriterConnection
import androidx.test.core.app.ApplicationProvider
import io.github.tavantuan24.asalife.fixtures.FreshInstallApplication
import io.github.tavantuan24.asalife.fixtures.StartupReadFailureApplication
import io.github.tavantuan24.asalife.fixtures.TestAsaLifeApplication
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
        val app = ApplicationProvider.getApplicationContext<TestAsaLifeApplication>()
        runCatching { composeRule.activityRule.scenario.close() }
        app.deleteDatabaseDir()
    }

    @Test
    @Config(sdk = [36], application = FreshInstallApplication::class, qualifiers = "w411dp-h891dp-mdpi")
    fun loading_doesNotFlashWelcomeOrHome() {
        val seenWelcome = composeRule.onAllNodesWithTag("welcome_root").fetchSemanticsNodes().isNotEmpty()
        val seenHome = composeRule.onAllNodesWithTag("home_menu").fetchSemanticsNodes().isNotEmpty()
        waitForTag("welcome_continue")
        if (!seenWelcome && !seenHome) {
            composeRule.onNodeWithTag("startup_loading").assertExists()
        }
        composeRule.onNodeWithTag("welcome_continue").assertExists()
        composeRule.onAllNodesWithTag("home_menu").assertCountEquals(0)
    }

    @Test
    fun readError_exposesRetryAndDoesNotNavigate() {
        waitForTag("startup_error")
        composeRule.onNodeWithTag("startup_retry").assertExists()
        composeRule.onAllNodesWithTag("welcome_root").assertCountEquals(0)
        composeRule.onAllNodesWithTag("home_menu").assertCountEquals(0)
        composeRule.onNodeWithTag("startup_retry").performClick()
        ShadowLooper.idleMainLooper()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("startup_error").assertExists()
        composeRule.onAllNodesWithTag("welcome_root").assertCountEquals(0)
    }

    @Test
    fun repeatedRetry_recoversWithOneDestinationAndNoExtraGift() {
        waitForTag("startup_retry")
        composeRule.onNodeWithTag("startup_retry").performClick()
        composeRule.onNodeWithTag("startup_error").assertExists()
        sql("DROP TRIGGER wp2_abort_init")
        composeRule.onNodeWithTag("startup_retry").performClick()
        waitForTag("welcome_continue")
        composeRule.onAllNodesWithTag("home_menu").assertCountEquals(0)
        composeRule.onNodeWithTag("welcome_continue").performScrollTo().performClick()
        waitForTag("home_menu")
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
}
