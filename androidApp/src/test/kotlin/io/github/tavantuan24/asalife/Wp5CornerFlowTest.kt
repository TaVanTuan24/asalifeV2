package io.github.tavantuan24.asalife

import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.room.execSQL
import androidx.room.useWriterConnection
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import io.github.tavantuan24.asalife.data.local.entity.InventoryEntryEntity
import io.github.tavantuan24.asalife.fixtures.TestAsaLifeApplication
import io.github.tavantuan24.asalife.fixtures.wp5Buy
import io.github.tavantuan24.asalife.fixtures.wp5CloseDetails
import io.github.tavantuan24.asalife.fixtures.wp5OpenDetails
import io.github.tavantuan24.asalife.fixtures.wp5ScrollTo
import io.github.tavantuan24.asalife.fixtures.wp5WaitFor
import io.github.tavantuan24.asalife.fixtures.wp5WaitForTag
import io.github.tavantuan24.asalife.fixtures.wp5WaitForText
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.time.Instant
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import io.github.tavantuan24.asalife.fixtures.wp5Balance
import io.github.tavantuan24.asalife.fixtures.wp5OpenOwnedFromDetails
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Real-file Room flows for "kiếm xu → mua → dùng → về Home" (WP5 plan §8.2). */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = TestAsaLifeApplication::class, qualifiers = "w411dp-h891dp-xxhdpi")
class Wp5CornerFlowTest {
    @get:Rule
    val composeRule = createEmptyComposeRule()
    private lateinit var scenario: ActivityScenario<MainActivity>

    @Before
    fun launch() {
        app().epochMillis = Instant.parse("2026-11-12T05:00:00Z").toEpochMilliseconds()
        app().zoneId = "UTC"
        scenario = ActivityScenario.launch(MainActivity::class.java)
        composeRule.wp5WaitForTag("open_settings")
    }

    @After
    fun tearDown() {
        runCatching { scenario.close() }
        app().deleteDatabaseDir()
    }

    @Test
    fun earnBuyWearAndReopen_preservesLedgerEquipmentAndHomeSprite() {
        runBlocking { db().settingsDao().setCharacterRenderMode(userId(), "LIVE2D") }
        earnWake()
        openShop()
        composeRule.wp5OpenDetails("accessory_beret")
        composeRule.wp5WaitForText("Bạn có 80 xu")
        composeRule.wp5WaitForText("Sau khi mua: 0 xu")
        composeRule.wp5WaitForText("Món này hiển thị bằng hình 2D để Asa mặc đúng đồ bạn chọn.")
        composeRule.onNodeWithTag("buy_accessory_beret").assertIsEnabled().performClick()
        composeRule.wp5WaitForText("Đã thêm vào đồ của mình.")
        composeRule.wp5OpenOwnedFromDetails()
        composeRule.wp5Balance("Số dư: 0 xu")
        composeRule.wp5ScrollTo("equip_accessory_beret")
        composeRule.wp5WaitFor(hasTestTag("sprite_note_accessory_beret"))
        composeRule.onNodeWithTag("equip_accessory_beret").performClick()
        composeRule.wp5WaitForText("Đang đeo")
        composeRule.onNodeWithTag("tab_home").performClick()
        composeRule.wp5WaitFor(hasContentDescription("Mũ beret", substring = true))
        reopen()
        composeRule.wp5WaitFor(hasContentDescription("Mũ beret", substring = true))
        runBlocking {
            val id = userId()
            assertEquals(0L, db().walletDao().balance(id))
            assertEquals(1, db().walletDao().history(id).count { it.type == "PURCHASE" })
            assertEquals("accessory_beret", db().companionDao().find(id)?.equippedAccessoryId)
            // Effective sprite never rewrites the saved renderer choice.
            assertEquals("LIVE2D", db().settingsDao().observeCharacterRenderMode(id).first())
        }
    }

    @Test
    fun earnBuyFoodAndEatRapidly_writesOneReceiptAndDecrement() {
        earnWake()
        openShop()
        composeRule.wp5Buy("food_bento")
        composeRule.wp5WaitForText("Đã thêm vào đồ của mình.")
        composeRule.wp5OpenOwnedFromDetails()
        composeRule.wp5Balance("Số dư: 50 xu")
        composeRule.wp5ScrollTo("consume_food_bento")
        val button = composeRule.onNodeWithTag("consume_food_bento")
        repeat(3) { runCatching { button.performClick() } }
        composeRule.wp5WaitForText("Đã mời Asa ăn Cơm hộp.")
        assertEquals(1, receipts())
        assertEquals(0L, quantity("food_bento"))
        reopen()
        runBlocking {
            assertEquals(50L, db().walletDao().balance(userId()))
            assertEquals(1, db().walletDao().history(userId()).count { it.type == "REWARD" })
        }
        assertEquals(1, receipts())
        assertEquals(0L, quantity("food_bento"))
    }

    @Test
    fun earnBuyDecorAndReopen_keepsOtherFourSlotsAndHomeRoom() {
        listOf("decor_vase", "decor_notebook", "decor_pillow", "decor_teddy").forEach { give(it, 1L); place(it) }
        earnAll()
        openShop()
        composeRule.wp5Buy("decor_desk_lamp")
        composeRule.wp5WaitForText("Đã thêm vào đồ của mình.")
        composeRule.wp5OpenOwnedFromDetails()
        composeRule.wp5Balance("Số dư: 0 xu")
        composeRule.wp5ScrollTo("equip_decor_desk_lamp")
        composeRule.onNodeWithTag("equip_decor_desk_lamp").performClick()
        composeRule.wp5WaitForText("Đang đặt ở bàn · Đèn bàn")
        assertEquals(5, slots())
        reopen()
        composeRule.wp5WaitFor(hasContentDescription("Đèn bàn", substring = true))
        assertEquals(5, slots())
        runBlocking { assertEquals(0L, db().walletDao().balance(userId())) }
    }

    @Test
    fun unresolvedPurchase_blocksOwnedMutationsUntilExplicitSameOperationRetry() {
        give("food_bento", 1L)
        earnWake()
        sql("CREATE TRIGGER abort_purchase BEFORE INSERT ON wallet_transactions BEGIN SELECT RAISE(ABORT, 'held'); END")
        openShop()
        composeRule.wp5Buy("accessory_beret")
        composeRule.wp5WaitForText("Giao dịch chưa được xác nhận. Chọn Thử lại để kiểm tra.")
        composeRule.wp5CloseDetails()
        composeRule.wp5ScrollTo("category_FOOD")
        composeRule.onNodeWithTag("category_FOOD").performClick()
        composeRule.wp5ScrollTo("corner_owned")
        composeRule.onNodeWithTag("corner_owned").performClick()
        composeRule.wp5ScrollTo("consume_food_bento")
        composeRule.onNodeWithTag("consume_food_bento").assertIsNotEnabled()
        scenario.recreate()
        composeRule.wp5ScrollTo("consume_food_bento")
        composeRule.onNodeWithTag("consume_food_bento").assertIsNotEnabled()
        assertEquals(0, purchases())
        sql("DROP TRIGGER abort_purchase")
        composeRule.wp5ScrollTo("shop_pending_retry")
        composeRule.onNodeWithTag("shop_pending_retry").performClick()
        composeRule.wp5Balance("Số dư: 0 xu")
        assertEquals(1, purchases())
        composeRule.wp5ScrollTo("consume_food_bento")
        composeRule.onNodeWithTag("consume_food_bento").assertIsEnabled()
        assertEquals(0, receipts())
    }

    @Test
    fun unresolvedFoodUse_blocksShopMutationsAndReplaysNoReaction() {
        give("food_bento", 2L)
        earnWake()
        sql("CREATE TRIGGER abort_receipt BEFORE INSERT ON item_consumptions BEGIN SELECT RAISE(ABORT, 'held'); END")
        composeRule.onNodeWithTag("tab_corner").performClick()
        composeRule.onNodeWithTag("corner_owned").performClick()
        composeRule.wp5ScrollTo("consume_food_bento")
        composeRule.onNodeWithTag("consume_food_bento").performClick()
        composeRule.wp5WaitForText("Lần dùng trước chưa được xác nhận. Chọn Thử lại để kiểm tra.")
        composeRule.wp5ScrollTo("corner_shop")
        composeRule.onNodeWithTag("corner_shop").performClick()
        composeRule.wp5OpenDetails("accessory_beret")
        composeRule.onNodeWithTag("buy_accessory_beret").assertIsNotEnabled()
        composeRule.wp5CloseDetails()
        assertEquals(0, purchases())
        assertEquals(2L, quantity("food_bento"))
        sql("DROP TRIGGER abort_receipt")
        composeRule.wp5ScrollTo("inventory_pending_retry")
        composeRule.onNodeWithTag("inventory_pending_retry").performClick()
        val deadline = System.nanoTime() + 20_000_000_000L
        while (receipts() < 1 && System.nanoTime() < deadline) composeRule.wp5WaitForTag("corner_root")
        assertEquals(1, receipts())
        assertEquals(1L, quantity("food_bento"))
        assertEquals(0, purchases())
    }

    private fun earnWake() {
        composeRule.onNodeWithTag("tab_quests").performClick()
        composeRule.wp5WaitForTag("complete_wake")
        composeRule.onNodeWithTag("complete_wake").performClick()
        composeRule.wp5WaitForText("Hôm nay đã nhận 30/140 xu")
    }

    private fun earnAll() {
        earnWake()
        composeRule.onNodeWithTag("complete_start_day").performClick()
        composeRule.wp5WaitForText("Hôm nay đã nhận 50/140 xu")
        composeRule.onNodeWithTag("complete_personal_goal").performClick()
        composeRule.wp5WaitForText("Hôm nay đã nhận 100/140 xu")
    }

    private fun openShop() {
        composeRule.onNodeWithTag("tab_corner").performClick()
        composeRule.wp5WaitForTag("corner_shop")
        composeRule.onNodeWithTag("corner_shop").performClick()
        composeRule.wp5WaitForTag("shop_list")
    }

    private fun reopen() {
        scenario.close()
        app().closeContainer()
        scenario = ActivityScenario.launch(MainActivity::class.java)
        composeRule.wp5WaitForTag("open_settings")
    }

    private fun give(itemId: String, quantity: Long) = runBlocking {
        db().inventoryDao().insert(InventoryEntryEntity(userId(), itemId, quantity))
    }

    private fun place(itemId: String) = runBlocking {
        val slot = db().shopDao().findItem(itemId)?.roomSlot ?: error("no slot for $itemId")
        db().decorationSlotDao().upsert(userId(), slot, itemId, 1L)
    }

    private fun sql(statement: String) = runBlocking {
        db().useWriterConnection { it.execSQL(statement) }
    }

    private fun slots(): Int = runBlocking { db().decorationSlotDao().observeFor(userId()).first().size }

    private fun purchases(): Int = runBlocking { db().walletDao().history(userId()).count { it.type == "PURCHASE" } }

    private fun receipts(): Int = runBlocking { db().itemConsumptionDao().count() }

    private fun quantity(itemId: String): Long = runBlocking { db().inventoryDao().quantity(userId(), itemId) ?: 0L }

    private suspend fun userId(): String = db().profileDao().findProfile()!!.id

    private fun db() = app().ownedContainer.database

    private fun app() = ApplicationProvider.getApplicationContext<TestAsaLifeApplication>()
}
