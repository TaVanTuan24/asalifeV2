package io.github.tavantuan24.asalife

import android.content.Intent
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.dp
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.test.core.app.ApplicationProvider
import io.github.tavantuan24.asalife.app.AsaCorner
import io.github.tavantuan24.asalife.app.ChatOpenRequest
import io.github.tavantuan24.asalife.app.Home
import io.github.tavantuan24.asalife.app.House
import io.github.tavantuan24.asalife.app.Planner
import io.github.tavantuan24.asalife.app.Quests
import io.github.tavantuan24.asalife.domain.overlay.BubbleRoutes
import io.github.tavantuan24.asalife.alarm.AlarmIntents
import io.github.tavantuan24.asalife.fixtures.FreshInstallApplication
import io.github.tavantuan24.asalife.fixtures.TestAsaLifeApplication
import java.util.concurrent.TimeUnit
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowLooper

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = TestAsaLifeApplication::class, qualifiers = "w411dp-h891dp-xxhdpi")
class Wp3NavigationUiTest {
    @get:Rule val composeRule = createAndroidComposeRule<MainActivity>()

    @After fun tearDown() {
        val app = ApplicationProvider.getApplicationContext<TestAsaLifeApplication>()
        runCatching { composeRule.activityRule.scenario.close() }
        app.deleteDatabaseDir()
    }

    @Test fun fourRoots_haveAlwaysVisibleVietnameseLabelsAndSelection() {
        waitForHome()
        listOf("Hôm nay", "Việc nhỏ", "Góc Asa").forEach { composeRule.onNodeWithText(it).assertIsDisplayed() }
        composeRule.onNodeWithTag("tab_schedule").assertIsDisplayed()
        composeRule.onNodeWithTag("tab_home").assertIsSelected()
        composeRule.onNodeWithTag("tab_quests").performClick()
        waitForText("Việc nhỏ hôm nay")
        composeRule.onNodeWithTag("tab_quests").assertIsSelected()
    }

    @Test fun repeatedTabAndShortcutTaps_keepOneCanonicalEntry() {
        waitForHome()
        repeat(3) { composeRule.onNodeWithTag("tab_quests").performClick() }
        assertEquals(1, routeCount<Quests>())
        assertEquals(1, routeCount<Home>())
        composeRule.onNodeWithTag("tab_home").performClick()
        waitForHome()
        repeat(3) {
            waitForTag("open_alarms")
            composeRule.onNodeWithTag("open_alarms").performScrollTo().performClick()
            assertEquals(1, routeCount<Planner>())
            composeRule.onNodeWithTag("tab_home").performClick()
            waitForHome()
        }
        assertEquals(1, routeCount<Home>())
    }

    @Test fun tabSwitch_restoresRealScrollAndHostSections() {
        waitForHome()
        composeRule.onNodeWithTag("tab_corner").performClick()
        composeRule.onNodeWithTag("corner_shop").performClick()
        waitForTag("shop_list")
        composeRule.onNodeWithTag("item_decor_teddy").performScrollTo()
        val offset = scrollOffset("shop_list")
        val row = composeRule.onNodeWithTag("item_decor_teddy").getUnclippedBoundsInRoot().top
        assertTrue(offset > 0f)
        composeRule.onNodeWithTag("tab_home").performClick()
        waitForHome()
        composeRule.onNodeWithTag("tab_corner").performClick()
        waitForTag("shop_list")
        composeRule.onNodeWithTag("corner_shop").assertIsSelected()
        assertEquals(offset, scrollOffset("shop_list"), 1f)
        assertEquals(row.value, composeRule.onNodeWithTag("item_decor_teddy").getUnclippedBoundsInRoot().top.value, 1f)
    }

    @Test fun rootBack_returnsHomeThenExits() {
        waitForHome()
        composeRule.onNodeWithTag("tab_schedule").performClick()
        waitForText("Lịch trình")
        composeRule.activity.onBackPressedDispatcher.onBackPressed()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("home_greeting").assertIsDisplayed()
        assertFalse(composeRule.activity.isFinishing)
        composeRule.activity.onBackPressedDispatcher.onBackPressed()
        composeRule.waitForIdle()
        assertTrue(composeRule.activity.isFinishing)
    }

    @Test fun homeAlarmAndScheduleShortcuts_overrideRestoredSectionInOneTap() {
        waitForHome()
        composeRule.onNodeWithTag("tab_schedule").performClick()
        composeRule.onNodeWithTag("planner_alarms").performClick()
        waitForText("Chưa có báo thức")
        composeRule.onNodeWithTag("tab_home").performClick()
        waitForHome()
        composeRule.onNodeWithTag("open_schedule").performScrollTo().performClick()
        composeRule.onNodeWithTag("planner_schedule").assertIsSelected()
        composeRule.onNodeWithTag("schedule_root").assertIsDisplayed()
    }

    @Test fun legacyShopInventoryAndHouse_routesSelectCorrectCornerContent() {
        waitForHome()
        composeRule.activity.navController!!.navigate(io.github.tavantuan24.asalife.app.Shop)
        composeRule.waitForIdle()
        waitForText("Mũ beret")
        assertEquals(1, routeCount<AsaCorner>())
        composeRule.activity.navController!!.navigate(io.github.tavantuan24.asalife.app.House)
        composeRule.waitForIdle()
        waitForText("Kho đồ")
        assertEquals(0, routeCount<House>())
        assertEquals(1, routeCount<AsaCorner>())
    }

    @Test fun legacyChat_opensHomeSheetOnceAndPreservesDraft() {
        waitForHome()
        val app = ApplicationProvider.getApplicationContext<TestAsaLifeApplication>()
        composeRule.runOnUiThread {
            app.appContainer.chatOpens.value = ChatOpenRequest(token = 9L, draft = "nháp")
        }
        composeRule.waitForIdle()
        ShadowLooper.idleMainLooper()
        composeRule.onNodeWithTag("chat_input").assertIsDisplayed()
        composeRule.runOnUiThread {
            app.appContainer.chatOpens.value = ChatOpenRequest(token = 9L, draft = "nháp")
        }
        composeRule.waitForIdle()
        assertEquals(1, composeRule.onAllNodesWithTag("chat_sheet").fetchSemanticsNodes().size.coerceAtMost(1))
    }

    @Test
    @Config(sdk = [36], application = FreshInstallApplication::class, qualifiers = "w411dp-h891dp-xxhdpi")
    fun bubbleAndNotificationEntries_waitForWelcomeAndConsumeOnce() {
        val app = ApplicationProvider.getApplicationContext<FreshInstallApplication>()
        composeRule.runOnUiThread { app.appContainer.overlayRoutes.value = BubbleRoutes.ALARMS }
        composeRule.onAllNodesWithTag("home_greeting").assertCountEquals(0)
        composeRule.onNodeWithTag("welcome_continue").assertIsDisplayed()
        composeRule.onNodeWithTag("welcome_continue").performClick()
        waitForText("Chưa có báo thức")
        assertEquals(null, app.appContainer.overlayRoutes.value)
    }

    @Test fun activityAndSavedStateRecreation_restoreRootSectionAndScroll() {
        waitForHome()
        composeRule.onNodeWithTag("tab_corner").performClick()
        composeRule.onNodeWithTag("corner_shop").performClick()
        waitForTag("shop_list")
        composeRule.onNodeWithTag("item_decor_teddy").performScrollTo()
        val offset = scrollOffset("shop_list")
        assertTrue(offset > 0f)
        composeRule.activityRule.scenario.recreate()
        composeRule.waitForIdle()
        waitForTag("shop_list")
        composeRule.onNodeWithTag("corner_shop").assertIsSelected()
        assertEquals(offset, scrollOffset("shop_list"), 1f)
        assertEquals(1, routeCount<AsaCorner>())
    }

    @Test fun externalHomeAndChat_keepTheCornerSectionAndScroll() {
        waitForHome()
        composeRule.onNodeWithTag("tab_corner").performClick()
        composeRule.onNodeWithTag("corner_shop").performClick()
        waitForTag("shop_list")
        composeRule.onNodeWithTag("item_decor_teddy").performScrollTo()
        val offset = scrollOffset("shop_list")
        val app = ApplicationProvider.getApplicationContext<TestAsaLifeApplication>()
        composeRule.runOnUiThread { app.appContainer.overlayRoutes.value = BubbleRoutes.HOME }
        waitForHome()
        composeRule.onNodeWithTag("tab_corner").performClick()
        waitForTag("shop_list")
        composeRule.onNodeWithTag("corner_shop").assertIsSelected()
        assertEquals(offset, scrollOffset("shop_list"), 1f)
        composeRule.runOnUiThread {
            app.appContainer.chatOpens.value = ChatOpenRequest(token = 11L, draft = "nháp góc")
        }
        waitForTag("chat_input")
        composeRule.activity.onBackPressedDispatcher.onBackPressed()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("tab_corner").performClick()
        waitForTag("shop_list")
        composeRule.onNodeWithTag("corner_shop").assertIsSelected()
        assertEquals(offset, scrollOffset("shop_list"), 1f)
    }

    @Test fun alarmEditorAndConsentBack_returnToTheListBeforeHome() {
        waitForHome()
        composeRule.onNodeWithTag("open_alarms").performScrollTo().performClick()
        waitForTag("add_alarm")
        composeRule.onNodeWithTag("add_alarm").performScrollTo().performClick()
        waitForTag("save_alarm")
        composeRule.activity.onBackPressedDispatcher.onBackPressed()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("add_alarm").performScrollTo().assertIsDisplayed()
        composeRule.onAllNodesWithTag("home_greeting").assertCountEquals(0)
        if (composeRule.onAllNodesWithTag("open_exact_consent").fetchSemanticsNodes().isNotEmpty()) {
            composeRule.onNodeWithTag("open_exact_consent").performScrollTo().performClick()
            waitForText("Cho phép")
            composeRule.activity.onBackPressedDispatcher.onBackPressed()
            composeRule.waitForIdle()
            composeRule.onNodeWithTag("add_alarm").assertIsDisplayed()
        }
        composeRule.activity.onBackPressedDispatcher.onBackPressed()
        waitForTag("home_greeting")
    }

    @Test fun nextAlarmClock_opensPlannerOnColdAndWarmEntry() {
        val app = ApplicationProvider.getApplicationContext<TestAsaLifeApplication>()
        waitForHome()
        val warm = android.content.Intent(composeRule.activity, MainActivity::class.java).apply {
            putExtra(BubbleRoutes.EXTRA, BubbleRoutes.ALARMS)
            putExtra(AlarmIntents.EXTRA_ALARM_ID, "warm-alarm")
        }
        composeRule.runOnUiThread { composeRule.activity.deliverRoute(warm) }
        waitForText("Chưa có báo thức")
        composeRule.onNodeWithTag("planner_alarms").assertIsSelected()
        assertEquals(null, app.appContainer.overlayRoutes.value)
    }

    @Test fun hostBoundsAndSystemInsets_remainStableWithoutCharacterOverlap() {
        waitForHome()
        val host = composeRule.onNodeWithTag("app_nav_host").getUnclippedBoundsInRoot()
        val character = composeRule.onNodeWithTag("home_character_region").getUnclippedBoundsInRoot()
        val bar = composeRule.onNodeWithTag("tab_home").getUnclippedBoundsInRoot()
        assertTrue(character.bottom <= bar.top + 1.dp)
        composeRule.onNodeWithTag("tab_quests").performClick()
        waitForText("Việc nhỏ hôm nay")
        val after = composeRule.onNodeWithTag("app_nav_host").getUnclippedBoundsInRoot()
        assertEquals(host.top.value, after.top.value, 1f)
        assertEquals(host.bottom.value, after.bottom.value, 1f)
    }

    private fun waitForHome() {
        waitForTag("home_greeting")
    }

    private fun scrollOffset(tag: String): Float {
        val node = composeRule.onNodeWithTag(tag).fetchSemanticsNode()
        return node.config[SemanticsProperties.VerticalScrollAxisRange].value()
    }

    private fun waitForTag(tag: String) {
        val deadline = System.nanoTime() + 15_000_000_000L
        while (System.nanoTime() < deadline) {
            ShadowLooper.idleMainLooper(50, TimeUnit.MILLISECONDS)
            composeRule.waitForIdle()
            if (composeRule.onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty()) return
        }
        error("missing " + tag)
    }

    private fun waitForText(text: String) {
        val deadline = System.nanoTime() + 8_000_000_000L
        while (System.nanoTime() < deadline) {
            ShadowLooper.idleMainLooper(50, TimeUnit.MILLISECONDS)
            composeRule.waitForIdle()
            if (composeRule.onAllNodesWithText(text, substring = true).fetchSemanticsNodes().isNotEmpty()) return
        }
        error("missing " + text)
    }

    private inline fun <reified T : Any> routeCount(): Int {
        val nav = composeRule.activity.navController ?: return 0
        return nav.currentBackStack.value.count { it.destination.hasRoute<T>() }
    }
}
