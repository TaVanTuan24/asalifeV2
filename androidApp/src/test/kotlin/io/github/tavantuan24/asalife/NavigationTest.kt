package io.github.tavantuan24.asalife

import android.content.Intent
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.unit.dp
import androidx.core.graphics.Insets
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.printToString
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.printToString
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.test.core.app.ApplicationProvider
import io.github.tavantuan24.asalife.domain.overlay.BubbleRoutes
import io.github.tavantuan24.asalife.app.Home
import io.github.tavantuan24.asalife.app.Quests
import io.github.tavantuan24.asalife.app.AsaCorner
import io.github.tavantuan24.asalife.app.AsaHomeHub
import io.github.tavantuan24.asalife.app.Planner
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
class NavigationTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    @After
    fun tearDown() {
        val app = ApplicationProvider.getApplicationContext<TestAsaLifeApplication>()
        runCatching { composeRule.activityRule.scenario.close() }
        app.deleteDatabaseDir()
    }

    @Test
    fun fourTabs_showVietnameseScreensWithoutDuplicateEntries() {
        waitForHome()
        composeRule.onNodeWithTag("tab_asahome").assertIsDisplayed()
        composeRule.onNodeWithTag("tab_quests").performClick()
        waitUntilText("Việc nhỏ hôm nay")
        waitUntilText("Bắt đầu ngày mới")
        composeRule.onNodeWithTag("tab_quests").performClick()
        assertEquals(1, routeCount<Quests>())
        assertEquals(1, routeCount<Home>())
        composeRule.onNodeWithTag("tab_corner").performClick()
        composeRule.onNodeWithTag("corner_shop").performClick()
        waitUntilText("Mũ beret")
        composeRule.onNodeWithTag("tab_corner").performClick()
        assertEquals(1, routeCount<AsaCorner>())
        assertTrue(composeRule.onAllNodesWithTag("tab_chat").fetchSemanticsNodes().isEmpty())
        composeRule.onNodeWithTag("tab_schedule").performClick()
        waitUntilText("Lịch trình")
        composeRule.onNodeWithTag("tab_schedule").performClick()
        assertEquals(1, routeCount<Planner>())
        assertEquals(0, routeCount<io.github.tavantuan24.asalife.app.House>())
        composeRule.onNodeWithTag("tab_home").performClick()
        composeRule.onNodeWithTag("home_greeting").assertIsDisplayed()
        composeRule.onNodeWithTag("home_chat").assertIsDisplayed()
        assertTrue(composeRule.onAllNodesWithTag("coin_balance").fetchSemanticsNodes().isEmpty())
    }

    @Test
    fun tabSwitch_keepsNavHostBoundsStable() {
        waitForHome()
        val hostBefore = composeRule.onNodeWithTag("app_nav_host").getUnclippedBoundsInRoot()
        val homeTop = composeRule.onNodeWithTag("home_root").getUnclippedBoundsInRoot().top
        composeRule.onNodeWithTag("tab_quests").performClick()
        waitUntilText("Việc nhỏ hôm nay")
        val hostAfter = composeRule.onNodeWithTag("app_nav_host").getUnclippedBoundsInRoot()
        assertEquals(hostBefore.top.value, hostAfter.top.value, 0.5f)
        assertEquals(hostBefore.bottom.value, hostAfter.bottom.value, 0.5f)
        assertEquals(hostBefore.left.value, hostAfter.left.value, 0.5f)
        assertEquals(hostBefore.right.value, hostAfter.right.value, 0.5f)
        val titleTop = composeRule.onNodeWithText("Việc nhỏ hôm nay").getUnclippedBoundsInRoot().top
        assertTrue(titleTop > homeTop)
        composeRule.onNodeWithTag("tab_corner").performClick()
        composeRule.onNodeWithTag("corner_shop").performClick()
        waitUntilText("Mũ beret")
        val hostShop = composeRule.onNodeWithTag("app_nav_host").getUnclippedBoundsInRoot()
        assertEquals(hostBefore.top.value, hostShop.top.value, 0.5f)
        assertEquals(hostBefore.bottom.value, hostShop.bottom.value, 0.5f)
        composeRule.onNodeWithTag("tab_schedule").performClick()
        waitUntilText("Lịch trình")
        val hostHouse = composeRule.onNodeWithTag("app_nav_host").getUnclippedBoundsInRoot()
        assertEquals(hostBefore.top.value, hostHouse.top.value, 0.5f)
        assertEquals(hostBefore.bottom.value, hostHouse.bottom.value, 0.5f)
        composeRule.onNodeWithTag("tab_home").performClick()
        waitForHome()
        val homeAgain = composeRule.onNodeWithTag("home_root").getUnclippedBoundsInRoot().top
        assertEquals(homeTop.value, homeAgain.value, 0.5f)
        assertTrue(titleTop > homeTop)
    }

    @Test
    @Config(
        sdk = [36],
        application = TestAsaLifeApplication::class,
        qualifiers = "w411dp-h891dp-xxhdpi",
        fontScale = 2.0f,
    )
    fun largeFontTabs_keepVietnameseLabels() {
        waitForHome()
        composeRule.onNodeWithText("Việc nhỏ").assertIsDisplayed()
        composeRule.onNodeWithText("Góc Asa").assertIsDisplayed()
        composeRule.onNodeWithTag("tab_home").assertIsDisplayed()
        composeRule.onNodeWithTag("tab_schedule").assertIsDisplayed()
        composeRule.onNodeWithTag("tab_quests").assertIsDisplayed()
        composeRule.onNodeWithTag("tab_asahome").assertIsDisplayed()
        composeRule.onNodeWithText("Nhà").assertIsDisplayed()
        composeRule.onNodeWithTag("tab_schedule").assertIsDisplayed()
    }

    @Test
    fun tabSwitch_restoresSavedDestinationState() {
        waitForHome()
        composeRule.onNodeWithTag("tab_quests").performClick()
        composeRule.waitForIdle()
        val nav = composeRule.activity.navController!!
        nav.currentBackStackEntry!!.savedStateHandle["asalife_test_marker"] = "quests-restored"
        composeRule.onNodeWithTag("tab_home").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("tab_quests").performClick()
        composeRule.waitForIdle()
        assertEquals(
            "quests-restored",
            nav.currentBackStackEntry!!.savedStateHandle.get<String>("asalife_test_marker"),
        )
        assertEquals(1, routeCount<Quests>())
    }

    @Test
    fun alarmBack_returnsToExistingHome() {
        waitForHome()
        openHomeDestination("open_alarms")
        waitUntilText("Chưa có báo thức. Đặt một giờ để bắt đầu ngày cùng Asa.")
        composeRule.onNodeWithTag("tab_schedule").assertIsDisplayed()
        composeRule.onNodeWithTag("planner_alarms").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Quay lại").performClick()
        waitForHome()
        composeRule.onNodeWithTag("home_greeting").assertIsDisplayed()
        assertEquals(1, routeCount<Home>())
        openHomeDestination("open_alarms")
        waitUntilText("Chưa có báo thức. Đặt một giờ để bắt đầu ngày cùng Asa.")
        pressSystemBack()
        waitForHome()
        composeRule.onNodeWithTag("home_greeting").assertIsDisplayed()
        assertEquals(1, routeCount<Home>())
        assertFalse(composeRule.activity.isFinishing)
    }

    @Test
    fun settingsBack_returnsToExistingHome() {
        waitForHome()
        openHomeDestination("open_settings")
        composeRule.onNodeWithTag("settings_title").assertIsDisplayed()
        assertTrue(composeRule.onAllNodesWithText("sẽ có trong bản cập nhật sau", substring = true).fetchSemanticsNodes().isEmpty())
        assertTrue(composeRule.onAllNodesWithTag("tab_home").fetchSemanticsNodes().isEmpty())
        composeRule.onNodeWithContentDescription("Quay lại").performClick()
        waitForHome()
        composeRule.onNodeWithTag("home_greeting").assertIsDisplayed()
        assertEquals(1, routeCount<Home>())
        openHomeDestination("open_settings")
        waitUntilText("Cài đặt")
        pressSystemBack()
        waitForHome()
        composeRule.onNodeWithTag("home_greeting").assertIsDisplayed()
        assertEquals(1, routeCount<Home>())
        assertFalse(composeRule.activity.isFinishing)
    }

    @Test
    fun backFromOtherTab_returnsHomeThenExits() {
        waitForHome()
        composeRule.onNodeWithTag("tab_corner").performClick()
        waitUntilText("Bạn chưa có món nào. Ghé cửa hàng xem nhé.")
        composeRule.activity.onBackPressedDispatcher.onBackPressed()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("home_greeting").assertIsDisplayed()
        assertFalse(composeRule.activity.isFinishing)
        composeRule.activity.onBackPressedDispatcher.onBackPressed()
        composeRule.waitForIdle()
        assertTrue(composeRule.activity.isFinishing)
    }


    @Test
    fun detailTopBar_consumesSystemInsetsOnce() {
        waitForHome()
        val density = composeRule.density.density
        applyStatusBar((24f * density).toInt())
        openHomeDestination("open_alarms")
        waitUntilText("Chưa có báo thức. Đặt một giờ để bắt đầu ngày cùng Asa.")
        val withInset = topBarHeight()
        composeRule.onNodeWithContentDescription("Quay lại").performClick()
        waitForHome()
        applyStatusBar(0)
        openHomeDestination("open_alarms")
        waitUntilText("Chưa có báo thức. Đặt một giờ để bắt đầu ngày cùng Asa.")
        val withoutInset = topBarHeight()
        org.junit.Assert.assertEquals(withInset, withoutInset, 1f)
        org.junit.Assert.assertTrue(withInset >= 48f)
        composeRule.onNodeWithContentDescription("Quay lại").performClick()
        waitForHome()
        composeRule.onNodeWithTag("home_greeting").assertIsDisplayed()
    }

    @Test
    fun ownedAndShop_shareCornerRoot_andBackReturnsHome() {
        waitForHome()
        val density = composeRule.density.density
        applyStatusBar((24f * density).toInt())
        composeRule.onNodeWithTag("tab_corner").performClick()
        waitUntilText("Bạn chưa có món nào. Ghé cửa hàng xem nhé.")
        assertEquals(1, routeCount<AsaCorner>())
        composeRule.onNodeWithTag("tab_corner").assertIsDisplayed()
        pressSystemBack()
        waitForHome()
        assertEquals(1, routeCount<Home>())
        assertEquals(0, routeCount<AsaCorner>())
        composeRule.onNodeWithTag("tab_corner").performClick()
        waitUntilText("Bạn chưa có món nào. Ghé cửa hàng xem nhé.")
        assertEquals(1, routeCount<AsaCorner>())
        pressSystemBack()
        waitForHome()
        assertEquals(1, routeCount<Home>())
        composeRule.onNodeWithTag("tab_corner").performClick()
        composeRule.onNodeWithTag("corner_shop").performClick()
        waitUntilText("Mũ beret")
        composeRule.onNodeWithTag("corner_owned").performClick()
        waitUntilText("Bạn chưa có món nào. Ghé cửa hàng xem nhé.")
        assertEquals(1, routeCount<AsaCorner>())
        pressSystemBack()
        waitForHome()
        assertEquals(1, routeCount<Home>())
        assertEquals(0, routeCount<AsaCorner>())
        assertFalse(composeRule.activity.isFinishing)
    }

    @Test
    fun bubbleRoute_opensQuestsAlarmsAndHome_andIgnoresUnknown() {
        waitForHome()
        val app = ApplicationProvider.getApplicationContext<TestAsaLifeApplication>()
        composeRule.runOnUiThread {
            app.ownedContainer.overlayRouteRequests.value = BubbleRoutes.QUESTS
        }
        waitUntilText("Việc nhỏ hôm nay")
        composeRule.runOnUiThread {
            composeRule.activity.deliverRoute(Intent().putExtra(BubbleRoutes.EXTRA, BubbleRoutes.ALARMS))
        }
        waitUntilText("Chưa có báo thức. Đặt một giờ để bắt đầu ngày cùng Asa.")
        composeRule.runOnUiThread {
            composeRule.activity.deliverRoute(Intent().putExtra(BubbleRoutes.EXTRA, "Shop"))
        }
        composeRule.waitForIdle()
        assertTrue(
            composeRule.onAllNodesWithText("Chưa có báo thức. Đặt một giờ để bắt đầu ngày cùng Asa.")
                .fetchSemanticsNodes()
                .isNotEmpty(),
        )
        composeRule.runOnUiThread {
            composeRule.activity.deliverRoute(Intent().putExtra(BubbleRoutes.EXTRA, BubbleRoutes.HOME))
        }
        waitForHome()
    }


    @Test
    fun asaHomeTab_opensTheHub_withoutDuplicating_andHomeButtonStillWorks() {
        waitForHome()
        composeRule.onNodeWithTag("open_asahome").assertIsDisplayed()
        composeRule.onNodeWithTag("tab_asahome").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("asahome_hub").assertIsDisplayed()
        waitUntilText("AsaHome")
        composeRule.onNodeWithTag("tab_asahome").performClick()
        assertEquals(1, routeCount<AsaHomeHub>())
        composeRule.onNodeWithTag("tab_asahome").assertIsDisplayed()
        composeRule.onNodeWithTag("tab_home").performClick()
        waitForHome()
        composeRule.onNodeWithTag("open_asahome").assertIsDisplayed()
        composeRule.onNodeWithTag("open_asahome").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("asahome_hub").assertIsDisplayed()
        waitUntilText("AsaHome")
        assertEquals(1, routeCount<AsaHomeHub>())
        composeRule.onNodeWithTag("tab_asahome").assertIsDisplayed()
    }

    private fun applyStatusBar(px: Int) {
        val decor = composeRule.activity.window.decorView
        val insets = WindowInsetsCompat.Builder()
            .setInsets(WindowInsetsCompat.Type.statusBars(), Insets.of(0, px, 0, 0))
            .build()
        ViewCompat.dispatchApplyWindowInsets(decor, insets)
        ShadowLooper.idleMainLooper()
        composeRule.waitForIdle()
    }

    private fun topBarHeight(): Float {
        val bounds = composeRule.onNodeWithTag("detail_top_bar").getUnclippedBoundsInRoot()
        return (bounds.bottom - bounds.top).value
    }

    private fun openHomeDestination(tag: String) {
        composeRule.onNodeWithTag(tag).performScrollTo().performClick()
    }

    private fun openTab(tag: String, body: String, action: String) {
        composeRule.onNodeWithTag(tag).performClick()
        composeRule.onNodeWithText(body).assertIsDisplayed()
        composeRule.onNodeWithText(action).assertIsNotEnabled()
    }

    private fun waitUntilText(text: String) {
        val deadline = System.nanoTime() + 5_000_000_000L
        while (System.nanoTime() < deadline) {
            ShadowLooper.idleMainLooper(50, TimeUnit.MILLISECONDS)
            composeRule.waitForIdle()
            if (composeRule.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty()) {
                return
            }
        }
        throw AssertionError("Missing text: " + text)
            .also { }
    }

    private fun pressSystemBack() {
        composeRule.activity.onBackPressedDispatcher.onBackPressed()
        ShadowLooper.idleMainLooper()
        composeRule.waitForIdle()
    }

    private fun waitForHome() {
        val deadline = System.nanoTime() + 15_000_000_000L
        while (System.nanoTime() < deadline) {
            ShadowLooper.idleMainLooper(50, TimeUnit.MILLISECONDS)
            composeRule.waitForIdle()
            if (composeRule.onAllNodesWithTag("home_greeting").fetchSemanticsNodes().isNotEmpty() &&
                composeRule.onAllNodesWithTag("asa_character").fetchSemanticsNodes().isNotEmpty()
            ) {
                composeRule.onNodeWithTag("home_greeting").assertIsDisplayed()
                return
            }
        }
        throw AssertionError("Home content was not shown\n" + composeRule.onRoot(useUnmergedTree = true).printToString())
    }

    private inline fun <reified T : Any> routeCount(): Int {
        val nav = composeRule.activity.navController ?: return 0
        return nav.currentBackStack.value.count { it.destination.hasRoute<T>() }
    }
}
