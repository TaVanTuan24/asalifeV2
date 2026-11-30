package io.github.tavantuan24.asalife

import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.isFocused
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.assertIsFocused
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.test.core.app.ApplicationProvider
import androidx.room.useWriterConnection
import androidx.room.execSQL
import io.github.tavantuan24.asalife.app.AsaCorner
import io.github.tavantuan24.asalife.app.Home
import io.github.tavantuan24.asalife.app.House
import io.github.tavantuan24.asalife.app.Inventory
import io.github.tavantuan24.asalife.app.Shop
import io.github.tavantuan24.asalife.feature.inventory.InventoryViewModel
import io.github.tavantuan24.asalife.feature.shop.ShopViewModel
import io.github.tavantuan24.asalife.fixtures.TestAsaLifeApplication
import io.github.tavantuan24.asalife.fixtures.wp5OpenDetails
import io.github.tavantuan24.asalife.fixtures.wp5ScrollTo
import io.github.tavantuan24.asalife.fixtures.wp5WaitFor
import io.github.tavantuan24.asalife.fixtures.wp5WaitForTag
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import android.os.SystemClock
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.inspector.WindowInspector

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = TestAsaLifeApplication::class, qualifiers = "w411dp-h891dp-xxhdpi")
class Wp5CornerNavigationTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    @After
    fun tearDown() {
        runCatching { composeRule.activityRule.scenario.close() }
        app().deleteDatabaseDir()
    }

    @Test
    fun legacyShopInventoryAndHouse_selectOneCorrectCornerDestination() {
        composeRule.wp5WaitForTag("open_settings")
        composeRule.runOnUiThread { composeRule.activity.navController!!.navigate(Shop) }
        composeRule.wp5WaitForTag("shop_list")
        assertEquals(1, routeCount<AsaCorner>())
        assertEquals(0, routeCount<Shop>())
        composeRule.runOnUiThread { composeRule.activity.navController!!.navigate(Inventory) }
        composeRule.wp5WaitForTag("owned_list")
        assertEquals(1, routeCount<AsaCorner>())
        assertEquals(0, routeCount<Inventory>())
        composeRule.runOnUiThread { composeRule.activity.navController!!.navigate(House) }
        composeRule.wp5WaitForTag("owned_list")
        composeRule.wp5ScrollTo("category_DECORATION")
        composeRule.onNodeWithTag("category_DECORATION").assertIsSelected()
        assertEquals(0, routeCount<House>())
        assertEquals(1, routeCount<AsaCorner>())
        assertEquals(1, routeCount<Home>())
    }

    @Test
    fun tabAndCategoryRoundTrip_restoresIndependentListPositions() {
        composeRule.wp5WaitForTag("open_settings")
        composeRule.onNodeWithTag("tab_corner").performClick()
        composeRule.wp5WaitForTag("corner_shop")
        composeRule.onNodeWithTag("corner_shop").performClick()
        composeRule.wp5ScrollTo("item_decor_teddy")
        val shopAll = offset("shop_list")
        assertTrue(shopAll > 0f)
        // Owned keeps its own position: it opens at its top.
        composeRule.wp5ScrollTo("corner_owned")
        val shopAllAtChips = offset("shop_list")
        composeRule.onNodeWithTag("corner_owned").performClick()
        composeRule.wp5WaitForTag("owned_list")
        assertEquals(0f, offset("owned_list"), 1f)
        composeRule.onNodeWithTag("corner_shop").performClick()
        composeRule.wp5WaitForTag("shop_list")
        assertEquals(shopAllAtChips, offset("shop_list"), 1f)
        // A different category has its own list position.
        composeRule.wp5ScrollTo("category_FOOD")
        val beforeFood = offset("shop_list")
        composeRule.onNodeWithTag("category_FOOD").performClick()
        composeRule.waitForIdle()
        composeRule.wp5ScrollTo("item_food_cake")
        val food = offset("shop_list")
        composeRule.wp5ScrollTo("category_ALL")
        val foodAtChips = offset("shop_list")
        composeRule.onNodeWithTag("category_ALL").performClick()
        composeRule.waitForIdle()
        assertEquals(beforeFood, offset("shop_list"), 1f)
        composeRule.wp5ScrollTo("category_FOOD")
        composeRule.onNodeWithTag("category_FOOD").performClick()
        composeRule.waitForIdle()
        assertEquals(foodAtChips, offset("shop_list"), 1f)
        assertTrue(food >= 0f)
        // Leaving the tab and coming back restores the same list and offset.
        composeRule.onNodeWithTag("tab_home").performClick()
        composeRule.wp5WaitForTag("open_settings")
        composeRule.onNodeWithTag("tab_corner").performClick()
        composeRule.wp5WaitForTag("shop_list")
        assertEquals(foodAtChips, offset("shop_list"), 1f)
        assertEquals(1, routeCount<AsaCorner>())
    }

    @Test
    fun recreation_restoresDetailsPreviewAndBothPendingOperationsWithoutWrites() {
        composeRule.wp5WaitForTag("open_settings")
        composeRule.runOnUiThread {
            val nav = composeRule.activity.navController!!
            nav.navigate(Shop)
            val shop = nav.getBackStackEntry<Shop>()
            shop.savedStateHandle[ShopViewModel.KEY_ITEM] = "food_latte"
            shop.savedStateHandle[ShopViewModel.KEY_OP] = "op-shop-recreate"
            nav.navigate(Inventory)
            val owned = nav.getBackStackEntry<Inventory>()
            owned.savedStateHandle[InventoryViewModel.KEY_ITEM] = "food_bento"
            owned.savedStateHandle[InventoryViewModel.KEY_OP] = "op-use-recreate"
        }
        composeRule.wp5WaitForTag("inventory_pending_retry")
        composeRule.wp5WaitForTag("shop_pending_retry")
        composeRule.onNodeWithTag("corner_preview_toggle").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("corner_shop").performClick()
        composeRule.wp5OpenDetails("food_cake")
        composeRule.activityRule.scenario.recreate()
        composeRule.wp5WaitForTag("wp5_detail")
        composeRule.wp5WaitFor(hasText("Bánh dâu"))
        composeRule.onNode(hasTestTag("wp5_detail")).assertExistsWithText("Bánh dâu")
        composeRule.onNodeWithTag("wp5_detail_close").performClick()
        composeRule.waitForIdle()
        composeRule.wp5ScrollTo("corner_preview_toggle")
        composeRule.onNodeWithTag("corner_preview_toggle")
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "Đã thu gọn xem trước"))
        composeRule.wp5ScrollTo("shop_pending_retry")
        composeRule.wp5ScrollTo("inventory_pending_retry")
        assertEquals(0, purchases())
        assertEquals(0, consumptions())
    }

    @Test
    fun detailsModal_blocksTabsAndTrapsFocus() {
        composeRule.wp5WaitForTag("open_settings")
        // Own a durable item so the footer has no buy action. A tap on the tab's
        // old spot lands on the sheet, not the bar, and must not purchase anything.
        grantOwned("outfit_pajama")
        composeRule.onNodeWithTag("tab_corner").performClick()
        composeRule.wp5WaitForTag("corner_shop")
        composeRule.onNodeWithTag("corner_shop").performClick()
        composeRule.wp5OpenDetails("outfit_pajama")
        composeRule.wp5WaitForTag("wp5_open_owned")
        composeRule.onNodeWithTag("wp5_detail_title").assertIsFocused()
        val tab = composeRule.onNodeWithTag("tab_home").fetchSemanticsNode()
        val tabX = tab.positionInWindow.x + tab.size.width / 2f
        val tabY = tab.positionInWindow.y + tab.size.height / 2f
        repeat(6) {
            assertFocusInsideDialog()
            pressTab(shift = false)
        }
        val moved = focusedTags()
        repeat(6) {
            assertFocusInsideDialog()
            pressTab(shift = true)
        }
        assertTrue(moved.isNotEmpty())
        assertFocusInsideDialog()
        tapTopWindow(tabX, tabY)
        composeRule.waitForIdle()
        val nav = composeRule.activity.navController!!
        assertTrue(nav.currentBackStackEntry?.destination?.hasRoute<AsaCorner>() == true, "tab tap must not navigate")
        assertTrue(composeRule.onAllNodes(hasTestTag("open_settings")).fetchSemanticsNodes().isEmpty())
        if (composeRule.onAllNodes(hasTestTag("wp5_detail")).fetchSemanticsNodes().isEmpty()) {
            composeRule.wp5ScrollTo("corner_shop")
            composeRule.onNodeWithTag("corner_shop").performClick()
            composeRule.wp5OpenDetails("outfit_pajama")
        }
        composeRule.onNodeWithTag("wp5_detail_close").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("view_outfit_pajama").assertIsFocused()
        assertEquals(0, purchases())
    }

    @Test
    fun reverseTraversal_movesAndScrimDismiss_restoresFocus() {
        composeRule.wp5WaitForTag("open_settings")
        grantOwned("outfit_pajama")
        composeRule.onNodeWithTag("tab_corner").performClick()
        composeRule.wp5WaitForTag("corner_shop")
        composeRule.onNodeWithTag("corner_shop").performClick()
        composeRule.wp5OpenDetails("outfit_pajama")
        composeRule.wp5WaitForTag("wp5_open_owned")
        composeRule.onNodeWithTag("wp5_detail_title").assertIsFocused()
        // Shift-Tab must move, not only stay inside: walk back and record every stop.
        val stops = mutableListOf(focusedTags())
        repeat(6) {
            pressTab(shift = true)
            assertFocusInsideDialog()
            stops += focusedTags()
        }
        assertTrue(stops.zipWithNext().any { (a, b) -> a != b }, "Shift-Tab never moved focus: $stops")
        // A tap on the scrim above the sheet closes it and focus returns to the opener.
        val sheet = composeRule.onNodeWithTag("wp5_detail").fetchSemanticsNode()
        val scrimY = sheet.positionInWindow.y / 2f
        assertTrue(scrimY > 0f, "the sheet leaves no scrim above it")
        tapTopWindow(sheet.positionInWindow.x + sheet.size.width / 2f, scrimY)
        composeRule.waitUntil(10_000) { composeRule.onAllNodes(hasTestTag("wp5_detail")).fetchSemanticsNodes().isEmpty() }
        composeRule.onNodeWithTag("view_outfit_pajama").assertIsFocused()
        assertEquals(0, purchases())
    }

    @Test
    fun detailBackThenTabBack_returnsHomeWithoutDuplicateEntries() {
        composeRule.wp5WaitForTag("open_settings")
        composeRule.onNodeWithTag("tab_corner").performClick()
        composeRule.wp5WaitForTag("corner_shop")
        composeRule.onNodeWithTag("corner_shop").performClick()
        composeRule.wp5OpenDetails("food_bento")
        composeRule.runOnUiThread { composeRule.activity.onBackPressedDispatcher.onBackPressed() }
        composeRule.waitForIdle()
        assertTrue(composeRule.onAllNodes(hasTestTag("wp5_detail")).fetchSemanticsNodes().isEmpty())
        assertEquals(1, routeCount<AsaCorner>())
        composeRule.runOnUiThread { composeRule.activity.onBackPressedDispatcher.onBackPressed() }
        composeRule.wp5WaitForTag("open_settings")
        assertEquals(1, routeCount<Home>())
        assertEquals(0, routeCount<AsaCorner>())
        assertFalse(composeRule.activity.isFinishing)
    }

    private fun androidx.compose.ui.test.SemanticsNodeInteraction.assertExistsWithText(text: String) {
        assertTrue(
            composeRule.onAllNodes(hasTestTag("wp5_detail") and androidx.compose.ui.test.hasAnyDescendant(hasText(text)))
                .fetchSemanticsNodes().isNotEmpty(),
            "details for $text",
        )
    }

    private fun assertFocusInsideDialog() {
        val focused = composeRule.onAllNodes(isFocused()).fetchSemanticsNodes()
        assertTrue(focused.isNotEmpty(), "modal keeps focus")
        val sheet = composeRule.onNodeWithTag("wp5_detail").fetchSemanticsNode()
        val sheetRoot = generateSequence(sheet) { it.parent }.last().id
        focused.forEach { node ->
            val root = generateSequence(node) { it.parent }.last().id
            assertEquals(sheetRoot, root, "focus left the details window")
        }
        assertTrue(composeRule.onAllNodes(hasTestTag("tab_home") and isFocused()).fetchSemanticsNodes().isEmpty())
    }

    private fun focusedTags(): Set<String> =
        composeRule.onAllNodes(isFocused()).fetchSemanticsNodes().mapNotNull { node ->
            if (SemanticsProperties.TestTag in node.config) node.config[SemanticsProperties.TestTag] else null
        }.toSet()

    private fun pressTab(shift: Boolean) {
        val before = focusedTags()
        composeRule.runOnUiThread {
            val target = WindowInspector.getGlobalWindowViews().last()
            val meta = if (shift) KeyEvent.META_SHIFT_ON else 0
            val now = SystemClock.uptimeMillis()
            target.dispatchKeyEvent(KeyEvent(now, now, KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_TAB, 0, meta))
            target.dispatchKeyEvent(KeyEvent(now, now, KeyEvent.ACTION_UP, KeyEvent.KEYCODE_TAB, 0, meta))
        }
        composeRule.waitForIdle()
        if (!shift) assertTrue(focusedTags() != before || before.isEmpty(), "Tab should move focus inside the modal")
    }

    private fun tapTopWindow(x: Float, y: Float) {
        val now = SystemClock.uptimeMillis()
        val down = MotionEvent.obtain(now, now, MotionEvent.ACTION_DOWN, x, y, 0)
        val up = MotionEvent.obtain(now, now + 16, MotionEvent.ACTION_UP, x, y, 0)
        composeRule.runOnUiThread {
            val target = WindowInspector.getGlobalWindowViews().last()
            check(target.dispatchTouchEvent(down)) { "top window did not receive the tab tap" }
            target.dispatchTouchEvent(up)
        }
        down.recycle()
        up.recycle()
    }

    private fun offset(tag: String): Float =
        composeRule.onNodeWithTag(tag).fetchSemanticsNode().config[SemanticsProperties.VerticalScrollAxisRange].value()

    private fun purchases(): Int = runBlocking {
        val db = app().ownedContainer.database
        val id = db.profileDao().findProfile()!!.id
        db.walletDao().history(id).count { it.type == "PURCHASE" }
    }

    private fun consumptions(): Int = runBlocking { app().ownedContainer.database.itemConsumptionDao().count() }

    private inline fun <reified T : Any> routeCount(): Int =
        composeRule.activity.navController!!.currentBackStack.value.count { it.destination.hasRoute<T>() }

    private fun app() = ApplicationProvider.getApplicationContext<TestAsaLifeApplication>()

    private fun grantOwned(itemId: String) = runBlocking {
        val database = app().ownedContainer.database
        val userId = database.profileDao().findProfile()!!.id
        database.useWriterConnection { connection ->
            connection.execSQL(
                "INSERT OR REPLACE INTO inventory_entries (userId, itemId, quantity) VALUES ('" + userId + "', '" + itemId + "', 1)",
            )
        }
    }
}
