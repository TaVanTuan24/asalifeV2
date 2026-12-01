package io.github.tavantuan24.asalife

import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import androidx.navigation.NavDestination.Companion.hasRoute
import io.github.tavantuan24.asalife.app.ChatOpenRequest
import io.github.tavantuan24.asalife.app.Alarms
import io.github.tavantuan24.asalife.app.Home
import io.github.tavantuan24.asalife.app.ProfileWizard
import io.github.tavantuan24.asalife.app.Quests
import io.github.tavantuan24.asalife.domain.overlay.BubbleRoutes
import io.github.tavantuan24.asalife.fixtures.FreshInstallApplication
import io.github.tavantuan24.asalife.fixtures.MissingAgeApplication
import io.github.tavantuan24.asalife.fixtures.Room12UnfinishedApplication
import io.github.tavantuan24.asalife.fixtures.TestAsaLifeApplication
import io.github.tavantuan24.asalife.fixtures.clickWhenReady
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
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
    fun freshInstall_backFromCollapsedWelcome_exitsWithoutCompleting() {
        waitForTag("welcome_continue")
        composeRule.onAllNodesWithTag("open_settings").assertCountEquals(0)
        composeRule.activity.onBackPressedDispatcher.onBackPressed()
        ShadowLooper.idleMainLooper()
        composeRule.waitForIdle()
        if (!composeRule.activity.isFinishing) {
            composeRule.activity.onBackPressedDispatcher.onBackPressed()
            ShadowLooper.idleMainLooper()
            composeRule.waitForIdle()
        }
        assertTrue(composeRule.activity.isFinishing)
        assertEquals(false, onboardingComplete())
    }

    @Test
    @Config(sdk = [36], application = MissingAgeApplication::class, qualifiers = "w411dp-h891dp-xxhdpi")
    fun completedIncompleteProfile_visitsTabsAndSettingsWithoutRedirect() {
        waitForTag("open_settings")
        composeRule.onAllNodesWithTag("welcome_root").assertCountEquals(0)
        composeRule.onNodeWithTag("tab_quests").performClick()
        composeRule.onNodeWithTag("tab_corner").performClick(); composeRule.onNodeWithTag("corner_shop").performClick()
        composeRule.onNodeWithTag("tab_corner").performClick()
        composeRule.onNodeWithTag("tab_home").performClick()
        composeRule.onNodeWithTag("open_settings").performClick()
        waitForTag("settings_profile")
        composeRule.onAllNodesWithTag("welcome_root").assertCountEquals(0)
        composeRule.activityRule.scenario.recreate()
        waitForTag("settings_profile")
        composeRule.onAllNodesWithTag("welcome_root").assertCountEquals(0)
    }

    @Test
    @Config(sdk = [36], application = Room12UnfinishedApplication::class, qualifiers = "w411dp-h891dp-xxhdpi")
    fun room12User_withUnfinishedOldWizard_opensHomeDirectly() {
        waitForTag("open_settings")
        composeRule.onAllNodesWithTag("welcome_root").assertCountEquals(0)
        val stored = runBlocking {
            ApplicationProvider.getApplicationContext<TestAsaLifeApplication>().ownedContainer.database.profileDao().findProfile()
        }
        assertEquals(false, stored?.nameProvided)
        assertEquals(true, onboardingComplete())
    }

    @Test
    fun welcomeCompletionAndRecreation_doNotDuplicateHomeOrRestoreWelcome() {
        waitForTag("welcome_continue")
        composeRule.clickWhenReady("welcome_continue")
        waitForTag("open_settings")
        composeRule.activityRule.scenario.recreate()
        waitForTag("open_settings")
        composeRule.onAllNodesWithTag("welcome_root").assertCountEquals(0)
        assertEquals(1, giftCount())
    }

    @Test
    @Config(sdk = [36], application = MissingAgeApplication::class, qualifiers = "w411dp-h891dp-xxhdpi")
    fun profileWizardCompatibilityRoute_opensOptionalEditorAndReturns() {
        waitForTag("open_settings")
        composeRule.runOnUiThread {
            composeRule.activity.navController?.navigate(ProfileWizard)
        }
        waitForTag("onboarding_save")
        composeRule.onAllNodesWithTag("welcome_root").assertCountEquals(0)
        composeRule.activity.onBackPressedDispatcher.onBackPressed()
        ShadowLooper.idleMainLooper()
        composeRule.waitForIdle()
        waitForTag("open_settings")
        composeRule.onAllNodesWithTag("onboarding_save").assertCountEquals(0)
    }

    @Test
    fun pendingBubbleAndChatEntry_waitForHomeAndConsumeOnce() {
        waitForTag("welcome_continue")
        val app = ApplicationProvider.getApplicationContext<TestAsaLifeApplication>()
        app.appContainer.overlayRoutes.value = BubbleRoutes.ALARMS
        ShadowLooper.idleMainLooper()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("welcome_root").assertIsDisplayed()
        composeRule.onAllNodesWithTag("alarm_status").assertCountEquals(0)
        assertEquals(BubbleRoutes.ALARMS, app.appContainer.overlayRoutes.value)
        composeRule.clickWhenReady("welcome_continue")
        waitForTag("alarm_status")
        ShadowLooper.idleMainLooper(200, TimeUnit.MILLISECONDS)
        composeRule.waitForIdle()
        assertEquals(null, app.appContainer.overlayRoutes.value)
        assertDestination<io.github.tavantuan24.asalife.app.Planner>()
        assertEquals(1, routeCount<io.github.tavantuan24.asalife.app.Planner>())
        assertEquals(0, routeCount<Alarms>())
        ShadowLooper.idleMainLooper()
        composeRule.waitForIdle()
        assertEquals(1, routeCount<io.github.tavantuan24.asalife.app.Planner>())
        app.appContainer.chatOpens.value = ChatOpenRequest(token = 7L, draft = null)
        ShadowLooper.idleMainLooper()
        composeRule.waitForIdle()
        // Home's own chips step aside while the chat is open, so wait for Home itself.
        waitForTag("home_root")
        waitForTag("chat_sheet")
        assertEquals(null, app.appContainer.chatOpens.value)
        assertDestination<Home>()
        assertEquals(1, routeCount<Home>())
        assertEquals(0, routeCount<Alarms>())
        app.appContainer.overlayRoutes.value = BubbleRoutes.QUESTS
        ShadowLooper.idleMainLooper()
        composeRule.waitForIdle()
        waitForTag("quest_today_coins")
        assertEquals(null, app.appContainer.overlayRoutes.value)
        assertDestination<Quests>()
        assertEquals(1, routeCount<Quests>())
        ShadowLooper.idleMainLooper()
        composeRule.waitForIdle()
        assertDestination<Quests>()
        assertEquals(1, routeCount<Quests>())
    }

    @Test
    fun chatRequestDuringWelcome_waitsForHome_thenOpensOnceWithDraft() {
        waitForTag("welcome_continue")
        val app = ApplicationProvider.getApplicationContext<TestAsaLifeApplication>()
        // A nudge notification is tapped before the user has finished the welcome screen.
        app.appContainer.chatOpens.value = ChatOpenRequest(token = 11L, draft = "Uống nước nhé")
        ShadowLooper.idleMainLooper()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("welcome_root").assertIsDisplayed()
        composeRule.onAllNodesWithTag("chat_sheet").assertCountEquals(0)
        assertEquals("kept until Home can show it", 11L, app.appContainer.chatOpens.value?.token)
        composeRule.clickWhenReady("welcome_continue")
        // Home's own chips step aside while the chat is open, so wait for Home itself.
        waitForTag("home_root")
        waitForTag("chat_sheet")
        composeRule.onNodeWithTag("chat_input").assertTextContains("Uống nước nhé")
        assertEquals(null, app.appContainer.chatOpens.value)
        assertEquals(1, routeCount<Home>())
        assertEquals(1, giftCount())
    }

    private fun onboardingComplete(): Boolean = runBlocking {
        val app = ApplicationProvider.getApplicationContext<TestAsaLifeApplication>()
        val id = app.ownedContainer.database.profileDao().findProfile()!!.id
        app.ownedContainer.database.settingsDao().onboardingComplete(id) == true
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

    private inline fun <reified T : Any> assertDestination() {
        val nav = composeRule.activity.navController ?: error("missing nav")
        assertTrue(nav.currentBackStackEntry?.destination?.hasRoute<T>() == true)
    }

    private inline fun <reified T : Any> routeCount(): Int {
        val nav = composeRule.activity.navController ?: return 0
        return nav.currentBackStack.value.count { it.destination.hasRoute<T>() }
    }
}
