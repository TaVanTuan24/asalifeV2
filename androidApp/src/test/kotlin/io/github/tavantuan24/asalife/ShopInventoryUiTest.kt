package io.github.tavantuan24.asalife

import io.github.tavantuan24.asalife.fixtures.wp5Select
import androidx.compose.foundation.layout.fillMaxSize
import androidx.activity.compose.setContent
import androidx.compose.runtime.mutableStateOf
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasAnyDescendant
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.click
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.SemanticsMatcher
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
import kotlin.test.assertFalse
import kotlin.time.Instant
import kotlinx.coroutines.runBlocking
import io.github.tavantuan24.asalife.fixtures.wp5Buy
import io.github.tavantuan24.asalife.fixtures.wp5CloseDetails
import io.github.tavantuan24.asalife.fixtures.wp5OpenDetails
import io.github.tavantuan24.asalife.fixtures.wp5ScrollTo
import io.github.tavantuan24.asalife.fixtures.wp5Balance
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.RuntimeEnvironment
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
        Triple("decor_desk_lamp", "150 xu", "Đèn bàn"),
        Triple("decor_vase", "100 xu", "Bình hoa anh đào"),
        Triple("decor_notebook", "80 xu", "Sổ anh đào"),
        Triple("decor_pillow", "120 xu", "Gối anh đào"),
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
            composeRule.wp5ScrollTo("item_" + id)
            composeRule.onNodeWithTag("item_" + id).assertIsDisplayed()
            composeRule.onNodeWithTag("art_" + id, useUnmergedTree = true).assertIsDisplayed()
            composeRule.onNode(hasTestTag("item_" + id) and hasAnyDescendant(hasText(name)), useUnmergedTree = true).assertIsDisplayed()
            composeRule.onNode(hasTestTag("price_" + id) and hasContentDescription("Giá: " + price, substring = true), useUnmergedTree = true)
                .assertIsDisplayed()
            // The status line lives in the action bar, which shows the picked item.
            composeRule.wp5Select(id)
            val status = if (id.startsWith("food_")) "Số lượng: 0" else "Chưa có"
            composeRule.onNode(hasTestTag("corner_action_bar") and hasAnyDescendant(hasText(status)), useUnmergedTree = true).assertIsDisplayed()
        }
        val category = { tag: String ->
            composeRule.wp5ScrollTo(tag)
            composeRule.onNodeWithTag(tag).performClick()
            composeRule.waitForIdle()
        }
        category("category_FOOD")
        listOf("food_bento", "food_latte", "food_cake").forEach { composeRule.wp5ScrollTo("item_" + it) }
        category("category_WEARABLES")
        composeRule.wp5ScrollTo("item_accessory_beret")
        composeRule.wp5ScrollTo("item_accessory_glasses")
        category("category_DECORATION")
        composeRule.wp5ScrollTo("item_decor_teddy")
        category("category_ALL")
        composeRule.wp5ScrollTo("item_outfit_pajama")
        composeRule.wp5ScrollTo("item_decor_teddy")
    }

    @Test
    fun inventory_showsOwnedWornDecoratedFoodAndEmptyStates() {
        waitForTag("open_settings")
        openInventory()
        waitForText("Mặc") // the gifted Xanh SM uniform: owned list loaded
        composeRule.onNodeWithTag("tab_home").performClick()
        waitForTag("open_settings")
        give("food_bento", 2)
        openInventory()
        composeRule.wp5ScrollTo("consume_food_bento")
        waitForText("Số lượng: 2")
        composeRule.onNodeWithTag("consume_food_bento").assertIsEnabled()
        composeRule.wp5ScrollTo("category_WEARABLES")
        composeRule.onNodeWithTag("category_WEARABLES").performClick()
        // Every user owns the gifted uniform, so the wearables filter is never empty.
        composeRule.wp5ScrollTo("equip_outfit_hoodie")
        // The owned list keeps its position across tabs; go back up to the section chips.
        composeRule.wp5ScrollTo("corner_owned")
        composeRule.onNodeWithTag("tab_home").performClick()
        give("accessory_beret", 1)
        give("decor_vase", 1)
        equip("accessory", "accessory_beret")
        equip("decoration", "decor_vase")
        openInventory()
        composeRule.wp5ScrollTo("category_ALL")
        composeRule.onNodeWithTag("category_ALL").performClick()
        composeRule.wp5Select("accessory_beret")
        waitForText("Đang đeo")
        composeRule.wp5Select("decor_vase")
        waitForText("Đang đặt ở bàn · Bình hoa")
        composeRule.wp5Select("food_bento")
        waitForText("Số lượng: 2")
        showFixture()
    }

    @Test
    fun unresolvedPurchase_disablesOtherButtonsUntilExplicitRetry() {
        clickTab("tab_quests")
        waitForText("Bắt đầu ngày mới")
        composeRule.onNodeWithTag("complete_wake").performClick()
        waitForText("Hôm nay đã nhận 30/140 xu")
        sql("CREATE TRIGGER abort_purchase BEFORE INSERT ON wallet_transactions BEGIN SELECT RAISE(ABORT, 'purchase blocked'); END")
        openShop()
        composeRule.wp5Balance("Số dư: 80 xu")
        composeRule.wp5Buy("accessory_beret")
        waitForText("Giao dịch chưa được xác nhận. Chọn Thử lại để kiểm tra.")
        // The same item now offers only the retry of its original operation.
        assertTrue(composeRule.onAllNodesWithTag("buy_accessory_beret").fetchSemanticsNodes().isEmpty())
        composeRule.onNodeWithTag("wp5_detail_retry").assertIsEnabled()
        composeRule.wp5CloseDetails()
        composeRule.wp5OpenDetails("food_bento")
        composeRule.onNodeWithTag("buy_food_bento").assertIsNotEnabled()
        composeRule.wp5CloseDetails()
        val purchases = countPurchases()
        assertEquals(0, purchases)
        sql("DROP TRIGGER abort_purchase")
        composeRule.wp5ScrollTo("shop_pending_retry")
        composeRule.onNodeWithTag("shop_pending_retry").performClick()
        composeRule.wp5Balance("Số dư: 0 xu")
        waitForText("Đã có")
        assertEquals(1, countPurchases())
    }

    @Test
    fun consumeRapidTaps_andPendingRetryUseOnePersistedOperation() {
        waitForTag("open_settings")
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
    fun eatingFeedback_remainsReachableWhenPreviewScrollsOrCollapses() {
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
                io.github.tavantuan24.asalife.app.theme.AsaV2Theme {
                    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                        InventoryScreen(
                            state = InventoryUiState.Content(
                                balance = 20L,
                                inventory = owned,
                                equipment = CompanionEquipment(),
                                busyAction = null,
                                busyItemId = null,
                                message = io.github.tavantuan24.asalife.feature.inventory.InventoryNotice(
                                    io.github.tavantuan24.asalife.feature.inventory.InventoryNoticeKind.CONSUMED,
                                    "Cơm hộp",
                                ),
                                pendingConsumption = false,
                                selectedCategory = ShopCategory.ALL,
                                eating = true,
                            ),
                            character = AsaPresentationState(
                                AsaAnimationState(AsaExpression.HAPPY, AsaReactionPhase.EATING, now, now, now, now, now, "food.bento.v1", now),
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
                            mutationsBlocked = true,
                        )
                    }
                }
            }
        }
        composeRule.waitForIdle()
        // Short screen: the stage stays, and the reaction and result stay as text too.
        composeRule.onNodeWithText("Ngon quá, cảm ơn bạn nhé!").assertIsDisplayed()
        composeRule.wp5ScrollTo("wp5_result")
        composeRule.onNodeWithText("Đã mời Asa ăn Cơm hộp.").assertIsDisplayed()
        composeRule.wp5ScrollTo("owned_food_7")
        composeRule.onNodeWithTag("owned_food_7").assertIsDisplayed()
        composeRule.wp5ScrollTo("consume_food_7")
        composeRule.onNodeWithTag("consume_food_7").assertIsNotEnabled()
        composeRule.wp5ScrollTo("corner_preview")
        composeRule.onNodeWithTag("asa_eating", useUnmergedTree = true).assertExists()
        composeRule.wp5ScrollTo("owned_food_7")
        composeRule.onNodeWithTag("consume_food_7").assertExists()
        composeRule.wp5ScrollTo("wp5_result")
        composeRule.onNodeWithText("Đã mời Asa ăn Cơm hộp.").assertExists()
    }

    private fun showFixture() {
        val now = Instant.parse("2026-11-03T12:00:00Z")
        val cookie = InventoryItem("food_bento", "Cơm hộp", "FOOD", "food.bento.v1", 2, false)
        val tea = InventoryItem("food_cake", "Bánh dâu", "FOOD", "food.cake.v1", 1, false)
        scenario.onActivity { activity ->
            activity.setContent {
                io.github.tavantuan24.asalife.app.theme.AsaV2Theme {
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
                io.github.tavantuan24.asalife.app.theme.AsaV2Theme {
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
                io.github.tavantuan24.asalife.app.theme.AsaV2Theme {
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

    @Test
    fun inventoryCategorySelection_exposesSelectedStateAndCheckmark() {
        waitForTag("open_settings")
        openInventory()
        composeRule.onNodeWithTag("tab_home").performClick()
        waitForTag("open_settings")
        give("food_bento", 1)
        give("accessory_beret", 1)
        give("decor_vase", 1)
        openInventory()
        waitForTag("category_ALL")
        composeRule.onNodeWithTag("category_ALL").performScrollTo().assertIsSelected()
        assertCategoryCheck("ALL", true)
        assertCategoryCheck("FOOD", false)
        composeRule.onNodeWithTag("category_ALL").assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.RadioButton))
        composeRule.onNodeWithTag("category_FOOD").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("category_FOOD").assertIsSelected()
        composeRule.onNodeWithTag("category_ALL").assertIsNotSelected()
        composeRule.onNodeWithTag("category_WEARABLES").assertIsNotSelected()
        composeRule.onNodeWithTag("category_DECORATION").assertIsNotSelected()
        assertCategoryCheck("FOOD", true)
        assertCategoryCheck("WEARABLES", false)
        waitForText("Cơm hộp")
        composeRule.onNodeWithText("Mũ beret").assertDoesNotExist()
        composeRule.onNodeWithTag("category_WEARABLES").performClick()
        waitForText("Mũ beret")
        composeRule.onNodeWithText("Cơm hộp").assertDoesNotExist()
        composeRule.onNodeWithTag("category_DECORATION").performClick()
        waitForText("Bình hoa anh đào")
        composeRule.onNodeWithText("Mũ beret").assertDoesNotExist()
        composeRule.onNodeWithTag("category_ALL").performClick()
        waitForText("Cơm hộp")
        waitForText("Mũ beret")
    }

    @Test
    fun inventoryCategories_atTwoHundredPercent_wrapAndKeepCallbacks() {
        val now = Instant.parse("2026-11-03T12:00:00Z")
        val items = listOf(
            InventoryItem("outfit_pajama", "Bộ đồ ngủ", "OUTFIT", "outfit.pajama.v1", 1, true),
            InventoryItem("food_bento", "Cơm hộp", "FOOD", "food.bento.v1", 2, false),
            InventoryItem("decor_vase", "Bình hoa anh đào", "DECORATION", "decor.vase.v1", 1, false),
        )
        val cases = listOf(
            "w360dp-h640dp-mdpi" to false,
            "w360dp-h640dp-night-mdpi" to true,
            "w411dp-h891dp-mdpi" to false,
            "w411dp-h891dp-night-mdpi" to true,
        )
        try {
            RuntimeEnvironment.setFontScale(2f)
            cases.forEach { (qualifiers, dark) ->
                RuntimeEnvironment.setQualifiers(qualifiers)
                val category = mutableStateOf(ShopCategory.ALL)
                val selects = mutableStateOf(0)
                scenario.onActivity { activity ->
                    activity.setContent {
                        io.github.tavantuan24.asalife.app.theme.AsaV2Theme(darkTheme = dark) {
                            Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                                InventoryScreen(
                                    state = InventoryUiState.Content(
                                        20L,
                                        items,
                                        CompanionEquipment(),
                                        null,
                                        null,
                                        null,
                                        true,
                                        category.value,
                                        false,
                                    ),
                                    character = AsaPresentationState(
                                        AsaAnimationState(AsaExpression.IDLE, AsaReactionPhase.REST, now, now, null, now, now, null, now),
                                        null,
                                    ),
                                    onConsume = {},
                                    onEquip = {},
                                    onRetry = {},
                                    onTapAsa = {},
                                    onSelectCategory = {
                                        selects.value += 1
                                        category.value = ShopCategory.valueOf(it)
                                    },
                                    onBack = {},
                                    motionAllowed = false,
                                    modifier = Modifier.fillMaxSize(),
                                )
                            }
                        }
                    }
                }
                composeRule.waitForIdle()
                val tags = listOf("category_ALL", "category_WEARABLES", "category_FOOD", "category_DECORATION")
                val bounds = tags.map { tag ->
                    val node = composeRule.onNodeWithTag(tag).performScrollTo().assertIsEnabled()
                    val rect = node.getUnclippedBoundsInRoot()
                    assertTrue(rect.right - rect.left >= 48.dp && rect.bottom - rect.top >= 48.dp, tag + " " + qualifiers)
                    rect
                }
                for (left in bounds.indices) {
                    for (right in left + 1 until bounds.size) {
                        val a = bounds[left]
                        val b = bounds[right]
                        assertFalse(
                            a.left < b.right && b.left < a.right && a.top < b.bottom && b.top < a.bottom,
                            tags[left] + " overlaps " + tags[right],
                        )
                    }
                }
                composeRule.onNodeWithTag("category_FOOD").performScrollTo().performTouchInput {
                    click(Offset(2f, this.height / 2f))
                }
                composeRule.waitForIdle()
                assertEquals(ShopCategory.FOOD, category.value)
                assertTrue(selects.value >= 1)
                composeRule.wp5ScrollTo("owned_food_bento")
                composeRule.onNodeWithTag("owned_food_bento").assertIsDisplayed()
                composeRule.onNodeWithTag("owned_outfit_pajama").assertDoesNotExist()
                composeRule.onNodeWithTag("consume_food_bento").assertIsNotEnabled()
            }
        } finally {
            RuntimeEnvironment.setFontScale(1f)
            RuntimeEnvironment.setQualifiers("w411dp-h1200dp-xxhdpi")
        }
    }

    private fun assertCategoryCheck(category: String, visible: Boolean) {
        val node = composeRule.onNode(
            hasTestTag("category_" + category) and hasAnyDescendant(hasTestTag("asa_chip_check")),
            useUnmergedTree = true,
        )
        if (visible) node.assertExists() else node.assertDoesNotExist()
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
        clickTab("tab_corner")
        composeRule.onNodeWithTag("corner_shop").performClick()
        waitForTag("shop_list")
    }

    private fun clickTab(tag: String) {
        waitForTag(tag)
        composeRule.waitForIdle()
        composeRule.onNodeWithTag(tag, useUnmergedTree = true).performClick()
    }

    private fun openInventory() {
        composeRule.onNodeWithTag("tab_corner").performClick()
        waitForText("Đồ của mình")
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
