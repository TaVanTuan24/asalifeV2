package io.github.tavantuan24.asalife

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import io.github.tavantuan24.asalife.domain.model.CompleteQuestResult
import io.github.tavantuan24.asalife.domain.model.ConsumeResult
import io.github.tavantuan24.asalife.domain.model.PurchaseResult
import io.github.tavantuan24.asalife.fixtures.TestAsaLifeApplication
import java.util.concurrent.TimeUnit
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.time.Instant
import kotlinx.coroutines.runBlocking
import io.github.tavantuan24.asalife.fixtures.wp5Buy
import io.github.tavantuan24.asalife.fixtures.wp5CloseDetails
import io.github.tavantuan24.asalife.fixtures.wp5ScrollTo
import io.github.tavantuan24.asalife.fixtures.wp5Balance
import io.github.tavantuan24.asalife.fixtures.wp5OpenOwnedFromDetails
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
class Sprint2CoreLoopComposeTest {
    @get:Rule
    val composeRule = createEmptyComposeRule()
    private lateinit var scenario: ActivityScenario<MainActivity>

    @Before
    fun launch() {
        val app = app()
        app.epochMillis = dayMillis("2026-11-03T12:00:00Z")
        app.zoneId = "UTC"
        scenario = ActivityScenario.launch(MainActivity::class.java)
    }

    @After
    fun tearDown() {
        runCatching { if (this::scenario.isInitialized) scenario.close() }
        app().deleteDatabaseDir()
    }

    @Test
    fun freshGift_buyCookieUseThenNewContainerKeepsReceiptAndZeroQuantity() {
        waitForTag("asa_character")
        composeRule.onNodeWithTag("tab_corner").performClick(); composeRule.onNodeWithTag("corner_shop").performClick()
        composeRule.wp5Balance("Số dư: 50 xu")
        composeRule.wp5Buy("food_bento")
        waitForText("Đã thêm vào đồ của mình.")
        composeRule.wp5OpenOwnedFromDetails()
        composeRule.wp5Balance("Số dư: 20 xu")
        waitForText("Số lượng: 1")
        composeRule.onNodeWithTag("consume_food_bento").performClick()
        val eatDeadline = System.nanoTime() + 8_000_000_000L
        var ate = false
        while (System.nanoTime() < eatDeadline) {
            ShadowLooper.idleMainLooper(50, TimeUnit.MILLISECONDS)
            composeRule.waitForIdle()
            if (eatLineVisible()) {
                ate = true
                break
            }
        }
        assertTrue(ate)
        val app = app()
        val before = runBlocking { snapshotFood(app) }
        assertEquals(20L, before.balance)
        assertEquals(0L, before.cookieQuantity)
        assertEquals(1, before.receipts)
        scenario.close()
        app.closeContainer()
        scenario = ActivityScenario.launch(MainActivity::class.java)
        waitForTag("open_settings")
        composeRule.onNodeWithTag("tab_corner").performClick()
        composeRule.onNodeWithTag("corner_owned").performClick()
        waitForText("Mặc") // the gifted Xanh SM uniform: owned list loaded
        val after = runBlocking { snapshotFood(app) }
        assertEquals(before.giftId, after.giftId)
        assertEquals(before.purchaseIds, after.purchaseIds)
        assertEquals(20L, after.balance)
        assertEquals(0L, after.cookieQuantity)
        assertEquals(1, after.receipts)
        runBlocking {
            val replay = app.ownedContainer.consumeItem(after.userId, "food_bento", after.operationId)
            assertTrue(replay is ConsumeResult.AlreadyConsumed)
            assertEquals(0L, app.ownedContainer.database.inventoryDao().quantity(after.userId, "food_bento"))
            assertEquals(1, app.ownedContainer.database.itemConsumptionDao().count())
        }
    }

    @Test
    fun questPurchaseEquipDecorate_reopenRetainsLayersWithoutHistoricalReactions() {
        waitForTag("asa_character")
        composeRule.onNodeWithTag("tab_quests").performClick()
        waitForText("Bắt đầu ngày mới")
        composeRule.onNodeWithTag("complete_wake").performClick()
        waitForText("Hôm nay đã nhận 30/140 xu")
        composeRule.onNodeWithTag("complete_start_day").performClick()
        waitForText("Hôm nay đã nhận 50/140 xu")
        composeRule.onNodeWithTag("complete_personal_goal").performClick()
        waitForText("Hôm nay đã nhận 100/140 xu")
        composeRule.onNodeWithTag("tab_corner").performClick(); composeRule.onNodeWithTag("corner_shop").performClick()
        composeRule.wp5Balance("Số dư: 150 xu")
        composeRule.wp5Buy("accessory_beret")
        waitForText("Đã thêm vào đồ của mình.")
        composeRule.wp5OpenOwnedFromDetails()
        composeRule.wp5Balance("Số dư: 70 xu")
        waitForTag("equip_accessory_beret")
        composeRule.wp5ScrollTo("equip_accessory_beret")
        composeRule.onNodeWithTag("equip_accessory_beret").performClick()
        waitForText("Đang đeo")
        app().epochMillis = dayMillis("2026-11-04T12:00:00Z")
        app().appContainer.notifyTimeChanged()
        composeRule.onNodeWithTag("tab_quests").performClick()
        val enabledDeadline = System.nanoTime() + 15_000_000_000L
        var wakeEnabled = false
        while (System.nanoTime() < enabledDeadline) {
            ShadowLooper.idleMainLooper(50, TimeUnit.MILLISECONDS)
            composeRule.waitForIdle()
            wakeEnabled = runCatching { composeRule.onNodeWithTag("complete_wake").assertIsEnabled() }.isSuccess
            if (wakeEnabled) break
        }
        composeRule.onNodeWithTag("complete_wake").assertIsEnabled().performClick()
        waitForText("Hôm nay đã nhận 30/140 xu")
        composeRule.onNodeWithTag("tab_corner").performClick(); composeRule.onNodeWithTag("corner_shop").performClick()
        composeRule.wp5Balance("Số dư: 100 xu")
        composeRule.wp5Buy("decor_vase")
        waitForText("Đã thêm vào đồ của mình.")
        composeRule.wp5OpenOwnedFromDetails()
        composeRule.wp5Balance("Số dư: 0 xu")
        waitForTag("equip_decor_vase")
        composeRule.wp5ScrollTo("equip_decor_vase")
        composeRule.onNodeWithTag("equip_decor_vase").performClick()
        waitForText("Đang đặt ở bàn · Bình hoa")
        composeRule.onNodeWithTag("tab_home").performClick()
        waitForDescription("Mũ beret")
        waitForDescription("Bình hoa anh đào")
        val app = app()
        scenario.close()
        app.closeContainer()
        scenario = ActivityScenario.launch(MainActivity::class.java)
        waitForDescription("Mũ beret")
        waitForDescription("Bình hoa anh đào")
        composeRule.onNodeWithTag("tab_corner").performClick(); composeRule.onNodeWithTag("corner_shop").performClick()
        composeRule.wp5Balance("Số dư: 0 xu")
        assertTrue(composeRule.onAllNodesWithText("Bạn đã hoàn thành một việc rồi, giỏi lắm!").fetchSemanticsNodes().isEmpty())
        assertTrue(composeRule.onAllNodesWithText("Món đồ mới đáng yêu quá!").fetchSemanticsNodes().isEmpty())
        val after = runBlocking { snapshotLayers(app) }
        assertEquals(0L, after.balance)
        assertEquals("accessory_beret", after.accessoryId)
        assertEquals("decor_vase", after.decorationId)
        assertEquals(1, after.giftCount)
        assertEquals(4, after.rewardCount)
        assertEquals(2, after.purchaseCount)
        runBlocking {
            val claim = app.ownedContainer.completeQuest(after.userId, "wake", after.today, after.wakeAttempt)
            assertTrue(claim is CompleteQuestResult.AlreadyClaimed)
            val replay = app.ownedContainer.purchaseItem(after.userId, "accessory_beret", after.bowOperation)
            assertTrue(replay is PurchaseResult.AlreadyPurchased)
            assertEquals(0L, app.ownedContainer.database.walletDao().balance(after.userId))
        }
    }

    private fun eatLineVisible(): Boolean {
        return listOf(
            "Ngon quá, cảm ơn bạn nhé!",
            "Mình cùng nghỉ một chút nhé!",
            "Một chút ấm áp cho ngày hôm nay!",
        ).any { composeRule.onAllNodesWithText(it).fetchSemanticsNodes().isNotEmpty() }
    }

    private fun dayMillis(text: String) = Instant.parse(text).toEpochMilliseconds()

    private suspend fun snapshotFood(app: TestAsaLifeApplication): FoodSnapshot {
        val db = app.ownedContainer.database
        val profile = db.profileDao().findProfile()!!
        val history = db.walletDao().history(profile.id)
        val purchase = history.single { it.type == "PURCHASE" }
        val receipt = db.itemConsumptionDao().all().single()
        return FoodSnapshot(
            userId = profile.id,
            balance = db.walletDao().balance(profile.id),
            giftId = history.single { it.type == "GIFT" }.id,
            purchaseIds = listOf(purchase.id),
            cookieQuantity = db.inventoryDao().quantity(profile.id, "food_bento") ?: 0L,
            receipts = db.itemConsumptionDao().count(),
            operationId = receipt.operationId,
        )
    }

    private suspend fun snapshotLayers(app: TestAsaLifeApplication): LayerSnapshot {
        val db = app.ownedContainer.database
        val profile = db.profileDao().findProfile()!!
        val history = db.walletDao().history(profile.id)
        val companion = db.companionDao().find(profile.id)
        val today = app.controlledTime.snapshot().localDate
        val bow = history.single { it.type == "PURCHASE" && it.sourceId == "accessory_beret" }
        return LayerSnapshot(
            userId = profile.id,
            balance = db.walletDao().balance(profile.id),
            accessoryId = companion?.equippedAccessoryId,
            decorationId = db.decorationSlotDao().slotsFor(profile.id).singleOrNull()?.itemId,
            giftCount = history.count { it.type == "GIFT" },
            rewardCount = history.count { it.type == "REWARD" },
            purchaseCount = history.count { it.type == "PURCHASE" },
            today = today,
            wakeAttempt = db.questDao().findAttemptByKey(profile.id, "wake", today.toString(), 1)!!.id,
            bowOperation = bow.idempotencyKey.removePrefix("purchase:" + profile.id + ":"),
        )
    }

    private fun waitForTag(tag: String) {
        val deadline = System.nanoTime() + 20_000_000_000L
        while (System.nanoTime() < deadline) {
            ShadowLooper.idleMainLooper(50, TimeUnit.MILLISECONDS)
            composeRule.waitForIdle()
            if (composeRule.onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty()) return
        }
        error("Missing tag: " + tag)
    }

    private fun waitForDescription(text: String) {
        val deadline = System.nanoTime() + 20_000_000_000L
        while (System.nanoTime() < deadline) {
            ShadowLooper.idleMainLooper(50, TimeUnit.MILLISECONDS)
            composeRule.waitForIdle()
            if (composeRule.onAllNodesWithContentDescription(text, substring = true).fetchSemanticsNodes().isNotEmpty()) return
        }
        error("Missing description: " + text)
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

private data class FoodSnapshot(
    val userId: String,
    val balance: Long,
    val giftId: String,
    val purchaseIds: List<String>,
    val cookieQuantity: Long,
    val receipts: Int,
    val operationId: String,
)

private data class LayerSnapshot(
    val userId: String,
    val balance: Long,
    val accessoryId: String?,
    val decorationId: String?,
    val giftCount: Int,
    val rewardCount: Int,
    val purchaseCount: Int,
    val today: kotlinx.datetime.LocalDate,
    val wakeAttempt: String,
    val bowOperation: String,
)
