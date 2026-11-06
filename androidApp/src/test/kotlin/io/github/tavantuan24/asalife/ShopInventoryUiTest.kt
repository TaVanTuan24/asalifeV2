package io.github.tavantuan24.asalife

import androidx.compose.foundation.layout.fillMaxSize
import androidx.activity.compose.setContent
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasAnyDescendant
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.dp
import androidx.room.execSQL
import androidx.room.useWriterConnection
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import io.github.tavantuan24.asalife.app.theme.AsaTheme
import io.github.tavantuan24.asalife.art.AsaAnimationState
import io.github.tavantuan24.asalife.art.AsaExpression
import io.github.tavantuan24.asalife.art.AsaReactionPhase
import io.github.tavantuan24.asalife.data.local.entity.InventoryEntryEntity
import io.github.tavantuan24.asalife.domain.model.CompanionEquipment
import io.github.tavantuan24.asalife.domain.model.InventoryItem
import io.github.tavantuan24.asalife.feature.home.AsaPresentationState
import io.github.tavantuan24.asalife.feature.home.DialogueLineId
import io.github.tavantuan24.asalife.feature.inventory.InventoryScreen
import io.github.tavantuan24.asalife.feature.inventory.InventoryUiState
import io.github.tavantuan24.asalife.feature.shop.ShopCategory
import io.github.tavantuan24.asalife.fixtures.TestAsaLifeApplication
import java.util.concurrent.TimeUnit
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.time.Instant
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowLooper

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = TestAsaLifeApplication::class, qualifiers = "w411dp-h1200dp-xxhdpi")
class ShopInventoryUiTest {
    @get:Rule
    val composeRule = createEmptyComposeRule()
    private lateinit var scenario: ActivityScenario<MainActivity>
    private val catalog = listOf(
        Triple("outfit_pajama", "150 xu", "Bộ đồ ngủ"),
        Triple("outfit_office", "250 xu", "Đồ công sở"),
        Triple("accessory_beret", "80 xu", "Mũ beret"),
        Triple("accessory_glasses", "120 xu", "Kính tròn"),
        Triple("food_bento", "30 xu", "Cơm hộp"),
        Triple("food_latte", "45 xu", "Latte"),
        Triple("food_cake", "60 xu", "Bánh dâu"),
        Triple("decor_vase", "100 xu", "Bình hoa anh đào"),
        Triple("decor_desk_lamp", "150 xu", "Đèn bàn"),
        Triple("decor_teddy", "200 xu", "Gấu bông"),
    )

    @Before
    fun launch() {
        val app = app()
        app.epochMillis = Instant.parse("2026-11-03T12:00:00Z").toEpochMilliseconds()
        app.zoneId = "UTC"
        scenario = ActivityScenario.launch(MainActivity::class.java)
    }

    @After
    fun tearDown() {
        runCatching { scenario.close() }
        app().deleteDatabaseDir()
    }

    @Test
    fun tenItemCatalog_categoriesShowCorrectImagesPricesAndStatuses() {
        openShop()
        catalog.forEach { (id, price, name) ->
            composeRule.onNodeWithTag("item_" + id).performScrollTo().assertIsDisplayed()
            composeRule.onNodeWithTag("art_" + id).assertIsDisplayed()
            composeRule.onNodeWithText(name).assertIsDisplayed()
            composeRule.onNode(hasTestTag("item_" + id) and hasAnyDescendant(hasText(price))).assertIsDisplayed()
            val status = if (id.startsWith("food_")) "Số lượng: 0" else "Chưa mua"
            composeRule.onNode(hasTestTag("item_" + id) and hasAnyDescendant(hasText(status))).assertIsDisplayed()
        }
        composeRule.onNodeWithTag("category_FOOD").performClick()
        composeRule.onNodeWithTag("item_food_bento").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("item_food_latte").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("item_food_cake").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("category_WEARABLES").performClick()
        composeRule.onNodeWithTag("item_accessory_beret").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("category_DECORATION").performClick()
        composeRule.onNodeWithTag("item_decor_teddy").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("category_ALL").performClick()
        composeRule.onNodeWithTag("item_outfit_pajama").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("item_decor_teddy").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun inventory_showsOwnedWornDecoratedFoodAndEmptyStates() {
        waitForTag("home_menu")
        openInventory()
        waitForText("Bạn chưa sở hữu vật phẩm nào. Hãy hoàn thành nhiệm vụ để nhận xu.")
        composeRule.onNodeWithTag("inventory_back").performClick()
        waitForTag("home_menu")
        give("food_bento", 2)
        openInventory()
        waitForText("Số lượng: 2")
        composeRule.onNodeWithTag("consume_food_bento").assertIsEnabled()
        composeRule.onNodeWithTag("category_WEARABLES").performClick()
        waitForText("Bạn chưa có vật phẩm trong danh mục này.")
        composeRule.onNodeWithTag("inventory_back").performClick()
        give("accessory_beret", 1)
        give("decor_vase", 1)
        equip("accessory", "accessory_beret")
        equip("decoration", "decor_vase")
        openInventory()
        waitForText("Đang mặc")
        waitForText("Đang trang trí")
        waitForText("Số lượng: 2")
        showFixture()
    }

    @Test
    fun unresolvedPurchase_disablesOtherButtonsUntilExplicitRetry() {
        clickTab("tab_quests")
        waitForText("Thức dậy")
        composeRule.onNodeWithTag("complete_wake").performClick()
        waitForText("Hôm nay đã nhận 30/100 xu")
        sql("CREATE TRIGGER abort_purchase BEFORE INSERT ON wallet_transactions BEGIN SELECT RAISE(ABORT, 'purchase blocked'); END")
        openShop()
        waitForText("Số dư: 80 xu")
        composeRule.onNodeWithTag("buy_accessory_beret").performScrollTo().performClick()
        waitForText("Giao dịch trước chưa được xác nhận. Chọn Thử lại để kiểm tra trước khi mua tiếp.")
        composeRule.onNodeWithTag("buy_food_bento").performScrollTo().assertIsNotEnabled()
        composeRule.onNodeWithTag("buy_accessory_beret").performScrollTo().assertIsNotEnabled()
        val purchases = countPurchases()
        assertEquals(0, purchases)
        sql("DROP TRIGGER abort_purchase")
        composeRule.onNodeWithTag("shop_pending_retry").performScrollTo().performClick()
        waitForText("Số dư: 0 xu")
        waitForText("Đã sở hữu")
        assertEquals(1, countPurchases())
    }

    @Test
    fun consumeRapidTaps_andPendingRetryUseOnePersistedOperation() {
        waitForTag("home_menu")
        give("food_bento", 2)
        openInventory()
        waitForText("Số lượng: 2")
        val button = composeRule.onNodeWithTag("consume_food_bento")
        button.performClick()
        button.performClick()
        waitForText("Số lượng: 1")
        composeRule.onNodeWithTag("asa_eating", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Asa đang thưởng thức Cơm hộp.", substring = true).assertIsDisplayed()
        assertTrue(eatLineVisible())
        assertEquals(1, receiptCount())
        composeRule.onNodeWithTag("consume_food_bento").assertIsNotEnabled()
        app().epochMillis = Instant.parse("2026-11-03T12:00:05Z").toEpochMilliseconds()
        app().appContainer.notifyTimeChanged()
        ShadowLooper.idleMainLooper(300, TimeUnit.MILLISECONDS)
        composeRule.waitForIdle()
        sql("CREATE TRIGGER abort_receipt BEFORE INSERT ON item_consumptions BEGIN SELECT RAISE(ABORT, 'receipt blocked'); END")
        composeRule.onNodeWithTag("consume_food_bento").performClick()
        waitForText("Lần dùng trước chưa được xác nhận. Chọn Thử lại để kiểm tra.")
        assertEquals(1, receiptCount())
        assertEquals(1L, cookieQuantity())
        sql("DROP TRIGGER abort_receipt")
        composeRule.onNodeWithTag("inventory_pending_retry").performClick()
        val deadline = System.nanoTime() + 20_000_000_000L
        var receipts = receiptCount()
        while (receipts < 2 && System.nanoTime() < deadline) {
            ShadowLooper.idleMainLooper(50, TimeUnit.MILLISECONDS)
            composeRule.waitForIdle()
            receipts = receiptCount()
        }
        assertEquals(2, receipts, "quantity=" + cookieQuantity())
        assertEquals(0L, cookieQuantity())
    }

    @Test
    @Config(qualifiers = "w320dp-h480dp")
    fun eatingFeedback_staysVisibleWhenInventoryScrolls() {
        val now = Instant.parse("2026-11-03T12:00:00Z")
        val owned = (0 until 8).map { index ->
            InventoryItem(
                itemId = "food_$index",
                name = "Bánh $index",
                type = "FOOD",
                assetKey = "food.bento.v1",
                quantity = 1,
                equipped = false,
            )
        }
        scenario.onActivity { activity ->
            activity.setContent {
                AsaTheme {
                    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                        InventoryScreen(
                            state = InventoryUiState.Content(
                                balance = 20L,
                                inventory = owned,
                                equipment = CompanionEquipment(),
                                busyAction = null,
                                busyItemId = null,
                                message = null,
                                pendingConsumption = false,
                                selectedCategory = ShopCategory.ALL,
                                eating = true,
                            ),
                            character = AsaPresentationState(
                                AsaAnimationState(
                                    AsaExpression.HAPPY,
                                    AsaReactionPhase.EATING,
                                    now,
                                    now,
                                    now,
                                    now,
                                    now,
                                    "food.bento.v1",
                                    now,
                                ),
                                DialogueLineId.EAT_1,
                            ),
                            onConsume = {},
                            onEquip = {},
                            onRetry = {},
                            onTapAsa = {},
                            onSelectCategory = {},
                            onBack = {},
                            motionAllowed = false,
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                }
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("owned_food_7").performScrollTo()
        composeRule.onNodeWithTag("asa_eating", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithText("Ngon quá, cảm ơn bạn nhé!").assertIsDisplayed()
        composeRule.onNodeWithTag("owned_food_7").assertIsDisplayed()
    }

    private fun showFixture() {
        val now = Instant.parse("2026-11-03T12:00:00Z")
        val cookie = InventoryItem("food_bento", "Cơm hộp", "FOOD", "food.bento.v1", 2, false)
        val tea = InventoryItem("food_cake", "Bánh dâu", "FOOD", "food.cake.v1", 1, false)
        scenario.onActivity { activity ->
            activity.setContent {
                AsaTheme {
                    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                        InventoryScreen(
                            state = InventoryUiState.Content(20L, listOf(cookie, tea), CompanionEquipment(), null, null, null, false, ShopCategory.ALL, true),
                            character = AsaPresentationState(AsaAnimationState(AsaExpression.HAPPY, AsaReactionPhase.EATING, now, now, now, now, now, "food.cake.v1", now), null),
                            onConsume = {}, onEquip = {}, onRetry = {}, onTapAsa = {}, onSelectCategory = {}, onBack = {},
                            motionAllowed = false,
                        )
                    }
                }
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithContentDescription("Asa đang thưởng thức Bánh dâu.", substring = true).assertIsDisplayed()
        scenario.onActivity { activity ->
            activity.setContent {
                AsaTheme {
                    InventoryScreen(
                        state = InventoryUiState.Empty(CompanionEquipment(), null, false, true),
                        character = AsaPresentationState(AsaAnimationState(AsaExpression.HAPPY, AsaReactionPhase.EATING, now, now, now, now, now, "food.bento.v1", now), null),
                        onConsume = {}, onEquip = {}, onRetry = {}, onTapAsa = {}, onSelectCategory = {}, onBack = {},
                        motionAllowed = false,
                    )
                }
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithContentDescription("Asa đang thưởng thức Cơm hộp.", substring = true).assertIsDisplayed()
        org.robolectric.RuntimeEnvironment.setFontScale(1.5f)
        scenario.onActivity { activity ->
            activity.setContent {
                AsaTheme {
                    InventoryScreen(
                        state = InventoryUiState.Error(false),
                        character = AsaPresentationState(AsaAnimationState(AsaExpression.IDLE, AsaReactionPhase.REST, now, now, null, now, now, null, now), null),
                        onConsume = {}, onEquip = {}, onRetry = {}, onTapAsa = {}, onSelectCategory = {}, onBack = {},
                        motionAllowed = false,
                    )
                }
            }
        }
        composeRule.waitForIdle()
        val retry = composeRule.onNodeWithText("Thử lại")
        retry.assertIsDisplayed()
        assertTrue(retry.getUnclippedBoundsInRoot().let { it.bottom - it.top } >= 48.dp)
        val back = composeRule.onNodeWithContentDescription("Quay lại")
        assertTrue(back.getUnclippedBoundsInRoot().let { it.bottom - it.top } >= 48.dp)
        assertTrue(back.getUnclippedBoundsInRoot().let { it.right - it.left } >= 48.dp)
    }

    private fun eatLineVisible(): Boolean {
        val lines = listOf(
            "Ngon quá, cảm ơn bạn nhé!",
            "Mình cùng nghỉ một chút nhé!",
            "Một chút ấm áp cho ngày hôm nay!",
        )
        return lines.any { composeRule.onAllNodesWithText(it).fetchSemanticsNodes().isNotEmpty() }
    }



    private fun openShop() {
        clickTab("tab_shop")
        waitForText("Mũ beret")
    }

    private fun clickTab(tag: String) {
        waitForTag(tag)
        composeRule.waitForIdle()
        composeRule.onNodeWithTag(tag, useUnmergedTree = true).performClick()
    }

    private fun openInventory() {
        if (composeRule.onAllNodesWithTag("open_inventory").fetchSemanticsNodes().isEmpty()) {
            composeRule.onNodeWithTag("home_menu").performClick()
        }
        composeRule.onNodeWithTag("open_inventory", useUnmergedTree = true).performClick()
        waitForText("Kho đồ")
    }

    private fun give(itemId: String, quantity: Long) {
        val deadline = System.nanoTime() + 15_000_000_000L
        runBlocking {
            val db = app().ownedContainer.database
            var userId = db.profileDao().findProfile()?.id
            while (userId == null && System.nanoTime() < deadline) {
                ShadowLooper.idleMainLooper(50, TimeUnit.MILLISECONDS)
                userId = db.profileDao().findProfile()?.id
            }
            db.inventoryDao().insert(InventoryEntryEntity(userId ?: error("profile missing"), itemId, quantity))
        }
        ShadowLooper.idleMainLooper()
        composeRule.waitForIdle()
    }

    private fun equip(slot: String, itemId: String) {
        runBlocking {
            val db = app().ownedContainer.database
            val userId = db.profileDao().findProfile()!!.id
            if (slot == "accessory") {
                check(db.companionDao().updateAccessory(userId, itemId, 1L) == 1)
            } else {
                val roomSlot = db.shopDao().findItem(itemId)?.roomSlot ?: error("missing slot")
                db.decorationSlotDao().upsert(userId, roomSlot, itemId, 1L)
            }
        }
    }

    private fun sql(statement: String) {
        runBlocking {
            app().ownedContainer.database.useWriterConnection { connection -> connection.execSQL(statement) }
        }
    }

    private fun countPurchases(): Int = runBlocking {
        val db = app().ownedContainer.database
        val userId = db.profileDao().findProfile()!!.id
        db.walletDao().history(userId).count { it.type == "PURCHASE" }
    }

    private fun receiptCount(): Int = runBlocking { app().ownedContainer.database.itemConsumptionDao().count() }

    private fun cookieQuantity(): Long = runBlocking {
        val db = app().ownedContainer.database
        val userId = db.profileDao().findProfile()!!.id
        db.inventoryDao().quantity(userId, "food_bento") ?: 0L
    }

    private fun waitForTag(tag: String) {
        val deadline = System.nanoTime() + 20_000_000_000L
        while (System.nanoTime() < deadline) {
            ShadowLooper.idleMainLooper(50, TimeUnit.MILLISECONDS)
            composeRule.waitForIdle()
            if (composeRule.onAllNodesWithTag(tag, useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()) return
        }
        error("Missing tag: " + tag)
    }

    private fun waitForText(text: String) {
        val deadline = System.nanoTime() + 20_000_000_000L
        while (System.nanoTime() < deadline) {
            ShadowLooper.idleMainLooper(50, TimeUnit.MILLISECONDS)
            composeRule.waitForIdle()
            if (composeRule.onAllNodesWithText(text, useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty() ||
                composeRule.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty()
            ) return
        }
        error("Missing text: " + text)
    }

    private fun app() = ApplicationProvider.getApplicationContext<TestAsaLifeApplication>()
}
