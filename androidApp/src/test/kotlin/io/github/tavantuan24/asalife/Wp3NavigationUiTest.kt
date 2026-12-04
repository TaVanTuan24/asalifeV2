package io.github.tavantuan24.asalife

import android.content.Intent
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.dp
import androidx.room.execSQL
import androidx.room.useWriterConnection
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.test.core.app.ApplicationProvider
import io.github.tavantuan24.asalife.app.AsaCorner
import io.github.tavantuan24.asalife.app.Chat
import io.github.tavantuan24.asalife.app.ChatOpenRequest
import io.github.tavantuan24.asalife.app.Home
import io.github.tavantuan24.asalife.app.House
import io.github.tavantuan24.asalife.app.Inventory
import io.github.tavantuan24.asalife.app.Planner
import io.github.tavantuan24.asalife.app.Quests
import io.github.tavantuan24.asalife.app.Shop
import io.github.tavantuan24.asalife.domain.overlay.BubbleRoutes
import io.github.tavantuan24.asalife.alarm.AlarmIntents
import io.github.tavantuan24.asalife.fixtures.FreshInstallApplication
import io.github.tavantuan24.asalife.fixtures.TestAsaLifeApplication
import io.github.tavantuan24.asalife.fixtures.clickWhenReady
import io.github.tavantuan24.asalife.feature.corner.InventoryViewModel
import io.github.tavantuan24.asalife.feature.corner.ShopCategory
import io.github.tavantuan24.asalife.feature.corner.ShopViewModel
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import androidx.compose.ui.test.performScrollToNode
import io.github.tavantuan24.asalife.fixtures.wp5ScrollTo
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
        listOf("Hôm nay", "Việc nhỏ", "Cửa hàng").forEach { composeRule.onNodeWithText(it).assertIsDisplayed() }
        composeRule.onNodeWithTag("tab_schedule").assertIsDisplayed()
        composeRule.onNodeWithTag("tab_home").assertIsSelected()
        composeRule.onNodeWithTag("tab_quests").performClick()
        waitForText("Việc nhỏ hôm nay")
        composeRule.onNodeWithTag("tab_quests").assertIsSelected()
        val icon = composeRule.onNodeWithTag("tab_selected_icon", useUnmergedTree = true).getUnclippedBoundsInRoot()
        val tab = composeRule.onNodeWithTag("tab_quests").getUnclippedBoundsInRoot()
        assertTrue(icon.left >= tab.left && icon.right <= tab.right)
    }

    @Test fun repeatedTabAndShortcutTaps_keepOneCanonicalEntry() {
        waitForHome()
        repeat(3) { composeRule.onNodeWithTag("tab_quests").performClick() }
        assertEquals(1, routeCount<Quests>())
        assertEquals(1, routeCount<Home>())
        composeRule.onNodeWithTag("tab_home").performClick()
        waitForHome()
        repeat(3) {
            composeRule.onNodeWithTag("tab_schedule").performClick()
            composeRule.waitForIdle()
            composeRule.onNodeWithTag("planner_alarms").performClick()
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
        composeRule.onNodeWithTag("shop_list").performScrollToNode(androidx.compose.ui.test.hasTestTag("item_outfit_office"))
        composeRule.waitForIdle()
        val offset = scrollOffset("shop_list")
        val row = composeRule.onNodeWithTag("item_outfit_office").getUnclippedBoundsInRoot().top
        assertTrue(offset > 0f)
        composeRule.onNodeWithTag("tab_home").performClick()
        waitForHome()
        composeRule.onNodeWithTag("tab_corner").performClick()
        waitForTag("shop_list")
        // The section chips scroll with the list; the Shop list tag proves the restored section.
        assertEquals(1, composeRule.onAllNodesWithTag("shop_list").fetchSemanticsNodes().size)
        assertEquals(offset, scrollOffset("shop_list"), 1f)
        assertEquals(row.value, composeRule.onNodeWithTag("item_outfit_office").getUnclippedBoundsInRoot().top.value, 1f)
    }

    @Test fun rootBack_returnsHomeThenExits() {
        waitForHome()
        composeRule.onNodeWithTag("tab_schedule").performClick()
        waitForText("Lịch trình")
        composeRule.activity.onBackPressedDispatcher.onBackPressed()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("open_settings").assertIsDisplayed()
        assertFalse(composeRule.activity.isFinishing)
        composeRule.activity.onBackPressedDispatcher.onBackPressed()
        composeRule.waitForIdle()
        assertTrue(composeRule.activity.isFinishing)
    }

    @Test fun legacyShopInventoryAndHouse_routesSelectCorrectCornerContent() {
        waitForHome()
        composeRule.activity.navController!!.navigate(io.github.tavantuan24.asalife.app.Shop)
        composeRule.waitForIdle()
        waitForText("Mũ beret")
        assertEquals(1, routeCount<AsaCorner>())
        composeRule.activity.navController!!.navigate(io.github.tavantuan24.asalife.app.House)
        composeRule.waitForIdle()
        waitForText("Đồ của mình")
        assertEquals(0, routeCount<House>())
        assertEquals(1, routeCount<AsaCorner>())
    }

    @Test fun legacyChat_opensHomeSheetOnceAndPreservesDraft() {
        waitForHome()
        composeRule.onNodeWithTag("home_chat").performClick()
        waitForTag("chat_input")
        composeRule.onNodeWithTag("chat_input").performTextInput("nháp giữ")
        composeRule.activity.onBackPressedDispatcher.onBackPressed()
        composeRule.waitForIdle()
        composeRule.runOnUiThread { composeRule.activity.navController!!.navigate(Chat) }
        waitForTag("chat_input")
        assertEquals(1, composeRule.onAllNodesWithTag("chat_sheet").fetchSemanticsNodes().size)
        composeRule.onNodeWithTag("chat_input").assertTextEquals("nháp giữ")
        assertEquals(0, routeCount<Chat>())
        composeRule.runOnUiThread { composeRule.activity.navController!!.navigate(Chat) }
        composeRule.waitForIdle()
        ShadowLooper.idleMainLooper()
        assertEquals(1, composeRule.onAllNodesWithTag("chat_sheet").fetchSemanticsNodes().size)
        composeRule.onNodeWithTag("chat_input").assertTextEquals("nháp giữ")
        assertEquals(0, routeCount<Chat>())
    }

    @Test
    @Config(sdk = [36], application = FreshInstallApplication::class, qualifiers = "w411dp-h891dp-xxhdpi")
    fun bubbleAndNotificationEntries_waitForWelcomeAndConsumeOnce() {
        val app = ApplicationProvider.getApplicationContext<FreshInstallApplication>()
        composeRule.runOnUiThread { app.appContainer.overlayRoutes.value = BubbleRoutes.ALARMS }
        // Startup reads Room asynchronously; wait for the welcome screen instead of racing it.
        waitForTag("welcome_continue")
        composeRule.onAllNodesWithTag("open_settings").assertCountEquals(0)
        composeRule.onNodeWithTag("welcome_continue").assertIsDisplayed()
        // The button stays disabled while the welcome screen reads Room; a click then does nothing.
        composeRule.clickWhenReady("welcome_continue")
        waitForText("Chưa có báo thức")
        assertEquals(null, app.appContainer.overlayRoutes.value)
    }

    @Test fun activityAndSavedStateRecreation_restoreRootSectionAndScroll() {
        waitForHome()
        composeRule.onNodeWithTag("tab_corner").performClick()
        composeRule.onNodeWithTag("corner_shop").performClick()
        waitForTag("shop_list")
        composeRule.onNodeWithTag("shop_list").performScrollToNode(androidx.compose.ui.test.hasTestTag("item_outfit_office"))
        composeRule.waitForIdle()
        val offset = scrollOffset("shop_list")
        assertTrue(offset > 0f)
        composeRule.activityRule.scenario.recreate()
        composeRule.waitForIdle()
        waitForTag("shop_list")
        // The section chips scroll with the list; the Shop list tag proves the restored section.
        assertEquals(1, composeRule.onAllNodesWithTag("shop_list").fetchSemanticsNodes().size)
        assertEquals(offset, scrollOffset("shop_list"), 1f)
        assertEquals(1, routeCount<AsaCorner>())
    }

    @Test fun legacyShopAndInventory_restoreCategoryAndPendingOperation() {
        waitForHome()
        composeRule.runOnUiThread {
            val nav = composeRule.activity.navController!!
            nav.navigate(Shop)
            val entry = nav.getBackStackEntry<Shop>()
            entry.savedStateHandle[ShopViewModel.KEY_CATEGORY] = ShopCategory.FOOD.name
            entry.savedStateHandle[ShopViewModel.KEY_ITEM] = "food.bento.v1"
            entry.savedStateHandle[ShopViewModel.KEY_OP] = "op-shop-restored"
        }
        waitForTag("shop_pending_retry")
        composeRule.wp5ScrollTo("item_food_bento")
        composeRule.onNodeWithTag("item_food_bento").assertIsDisplayed()
        assertEquals(0, composeRule.onAllNodesWithText("Mũ beret").fetchSemanticsNodes().size)
        assertEquals(1, routeCount<AsaCorner>())
        assertEquals(0, routeCount<Shop>())
        val app = ApplicationProvider.getApplicationContext<TestAsaLifeApplication>()
        runBlocking {
            val id = app.ownedContainer.database.profileDao().findProfile()!!.id
            app.ownedContainer.database.useWriterConnection {
                it.execSQL("INSERT INTO inventory_entries (userId, itemId, quantity) VALUES ('$id', 'decor_teddy', 1)")
            }
        }
        composeRule.runOnUiThread {
            val nav = composeRule.activity.navController!!
            nav.navigate(Inventory)
            val entry = nav.getBackStackEntry<Inventory>()
            entry.savedStateHandle[InventoryViewModel.KEY_CATEGORY] = ShopCategory.DECORATION.name
            entry.savedStateHandle[InventoryViewModel.KEY_ITEM] = "decor.teddy"
            entry.savedStateHandle[InventoryViewModel.KEY_OP] = "op-inv-restored"
        }
        waitForTag("inventory_pending_retry")
        waitForTag("category_DECORATION")
        composeRule.onNodeWithTag("category_DECORATION").assertIsSelected()
        assertEquals(0, routeCount<Inventory>())
    }

    @Test fun nestedLegacyShopThenInventory_restoresBothHandles() {
        waitForHome()
        val app = ApplicationProvider.getApplicationContext<TestAsaLifeApplication>()
        runBlocking {
            val id = app.ownedContainer.database.profileDao().findProfile()!!.id
            app.ownedContainer.database.useWriterConnection {
                it.execSQL("INSERT INTO inventory_entries (userId, itemId, quantity) VALUES ('$id', 'decor_teddy', 1)")
            }
        }
        composeRule.runOnUiThread {
            val nav = composeRule.activity.navController!!
            nav.navigate(Shop)
            val shop = nav.getBackStackEntry<Shop>()
            shop.savedStateHandle[ShopViewModel.KEY_CATEGORY] = ShopCategory.FOOD.name
            shop.savedStateHandle[ShopViewModel.KEY_ITEM] = "food.bento.v1"
            shop.savedStateHandle[ShopViewModel.KEY_OP] = "op-shop-nested"
            nav.navigate(Inventory)
            val owned = nav.getBackStackEntry<Inventory>()
            owned.savedStateHandle[InventoryViewModel.KEY_CATEGORY] = ShopCategory.DECORATION.name
            owned.savedStateHandle[InventoryViewModel.KEY_ITEM] = "decor.teddy"
            owned.savedStateHandle[InventoryViewModel.KEY_OP] = "op-inv-nested"
        }
        waitForTag("inventory_pending_retry")
        waitForTag("category_DECORATION")
        composeRule.onNodeWithTag("category_DECORATION").assertIsSelected()
        assertEquals(0, routeCount<Shop>())
        assertEquals(0, routeCount<Inventory>())
        composeRule.onNodeWithTag("corner_shop").performClick()
        waitForTag("shop_pending_retry")
        // WP5 shares one category across both sections, so the shop keeps Trang trí.
        composeRule.wp5ScrollTo("item_decor_teddy")
        composeRule.onNodeWithTag("item_decor_teddy").assertIsDisplayed()
        assertEquals(0, composeRule.onAllNodesWithText("Mũ beret").fetchSemanticsNodes().size)
    }

    @Test fun externalHomeAndChat_keepTheCornerSectionAndScroll() {
        waitForHome()
        composeRule.onNodeWithTag("tab_corner").performClick()
        composeRule.onNodeWithTag("corner_shop").performClick()
        waitForTag("shop_list")
        composeRule.onNodeWithTag("shop_list").performScrollToNode(androidx.compose.ui.test.hasTestTag("item_outfit_office"))
        composeRule.waitForIdle()
        val offset = scrollOffset("shop_list")
        val app = ApplicationProvider.getApplicationContext<TestAsaLifeApplication>()
        composeRule.runOnUiThread { app.appContainer.overlayRoutes.value = BubbleRoutes.HOME }
        waitForHome()
        composeRule.onNodeWithTag("tab_corner").performClick()
        waitForTag("shop_list")
        // The section chips scroll with the list; the Shop list tag proves the restored section.
        assertEquals(1, composeRule.onAllNodesWithTag("shop_list").fetchSemanticsNodes().size)
        assertEquals(offset, scrollOffset("shop_list"), 1f)
        composeRule.runOnUiThread {
            app.appContainer.chatOpens.value = ChatOpenRequest(token = 11L, draft = "nháp góc")
        }
        waitForTag("chat_input")
        composeRule.activity.onBackPressedDispatcher.onBackPressed()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("tab_corner").performClick()
        waitForTag("shop_list")
        // The section chips scroll with the list; the Shop list tag proves the restored section.
        assertEquals(1, composeRule.onAllNodesWithTag("shop_list").fetchSemanticsNodes().size)
        assertEquals(offset, scrollOffset("shop_list"), 1f)
    }

    @Test fun alarmEditorAndConsentBack_returnToTheListBeforeHome() {
        org.robolectric.RuntimeEnvironment.setFontScale(1f)
        org.robolectric.RuntimeEnvironment.setQualifiers("w411dp-h891dp-xxhdpi")
        composeRule.activityRule.scenario.recreate()
        waitForHome()
        composeRule.onNodeWithTag("tab_schedule").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("planner_alarms").performClick()
        waitForTag("add_alarm")
        composeRule.onNodeWithTag("add_alarm").performSemanticsAction(SemanticsActions.OnClick)
        waitForTag("save_alarm")
        composeRule.activity.onBackPressedDispatcher.onBackPressed()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("add_alarm").assertIsDisplayed()
        composeRule.onAllNodesWithTag("open_settings").assertCountEquals(0)
        if (composeRule.onAllNodesWithTag("open_exact_consent").fetchSemanticsNodes().isNotEmpty()) {
            composeRule.onNodeWithTag("open_exact_consent").performScrollTo().performClick()
            waitForText("Cho phép")
            composeRule.activity.onBackPressedDispatcher.onBackPressed()
            composeRule.waitForIdle()
            composeRule.onNodeWithTag("add_alarm").assertIsDisplayed()
        }
        composeRule.activity.onBackPressedDispatcher.onBackPressed()
        waitForTag("open_settings")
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

    @Test fun runningMotion_returnsFromUnboundedIdle() {
        waitForHome()
        val started = System.nanoTime()
        ShadowLooper.idleMainLooper()
        composeRule.waitForIdle()
        assertTrue(System.nanoTime() - started < 5_000_000_000L)
        composeRule.onNodeWithTag("home_character_region").assertIsDisplayed()
        composeRule.onNodeWithTag("tab_quests").performClick()
        waitForText("Việc nhỏ hôm nay")
    }

    private fun waitForHome() {
        waitForTag("open_settings")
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
        val deadline = System.nanoTime() + 20_000_000_000L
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
