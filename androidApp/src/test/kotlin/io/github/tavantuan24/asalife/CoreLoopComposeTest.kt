package io.github.tavantuan24.asalife

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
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
import io.github.tavantuan24.asalife.domain.model.PurchaseResult
import io.github.tavantuan24.asalife.fixtures.TestAsaLifeApplication
import java.util.concurrent.TimeUnit
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlinx.coroutines.runBlocking
import kotlinx.datetime.LocalDate
import io.github.tavantuan24.asalife.fixtures.wp5Buy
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
class CoreLoopComposeTest {
    @get:Rule
    val composeRule = createEmptyComposeRule()

    private lateinit var scenario: ActivityScenario<MainActivity>

    @Before
    fun launch() {
        val app = ApplicationProvider.getApplicationContext<TestAsaLifeApplication>()
        app.epochMillis = 1_793_707_200_000L
        app.zoneId = "UTC"
        scenario = ActivityScenario.launch(MainActivity::class.java)
    }

    @After
    fun tearDown() {
        runCatching { scenario.close() }
        ApplicationProvider.getApplicationContext<TestAsaLifeApplication>().deleteDatabaseDir()
    }

    @Test
    fun questToBow_purchaseEquipThenNewContainerRetainsState() {
        waitForTag("asa_character")
        composeRule.onNodeWithTag("tab_quests").performClick()
        waitForText("Bắt đầu ngày mới")
        composeRule.onNodeWithTag("complete_wake").assertIsEnabled().performClick()
        waitForText("Hôm nay đã nhận 30/140 xu")
        waitForText("Đã xong hôm nay")
        composeRule.onNodeWithTag("tab_corner").performClick(); composeRule.onNodeWithTag("corner_shop").performClick()
        composeRule.wp5Balance("Số dư: 80 xu")
        composeRule.wp5Buy("accessory_beret")
        waitForText("Đã thêm vào đồ của mình.")
        composeRule.wp5OpenOwnedFromDetails()
        composeRule.wp5Balance("Số dư: 0 xu")
        waitForTag("equip_accessory_beret")
        composeRule.wp5ScrollTo("equip_accessory_beret")
        composeRule.onNodeWithTag("equip_accessory_beret").assertIsEnabled().performClick()
        waitForText("Đang đeo")
        composeRule.onNodeWithTag("tab_home").performClick()
        waitForDescription("Mũ beret")
        scenario.recreate()
        waitForDescription("Mũ beret")
        composeRule.onNodeWithTag("tab_corner").performClick(); composeRule.onNodeWithTag("corner_shop").performClick()
        composeRule.wp5Balance("Số dư: 0 xu")
        val app = ApplicationProvider.getApplicationContext<TestAsaLifeApplication>()
        val before = runBlocking { snapshot(app) }
        scenario.close()
        app.closeContainer()
        scenario = ActivityScenario.launch(MainActivity::class.java)
        waitForDescription("Mũ beret")
        composeRule.onNodeWithTag("tab_corner").performClick(); composeRule.onNodeWithTag("corner_shop").performClick()
        composeRule.wp5Balance("Số dư: 0 xu")
        val after = runBlocking { snapshot(app) }
        assertEquals(before.giftId, after.giftId)
        assertEquals(before.rewardIds, after.rewardIds)
        assertEquals(before.purchaseIds, after.purchaseIds)
        assertEquals(0L, after.balance)
        assertEquals(1L, after.bowQuantity)
        assertEquals("accessory_beret", after.accessoryId)
        runBlocking {
            val result = app.ownedContainer.completeQuest(after.userId, "wake", after.date, after.wakeAttempt)
            assertTrue(result is CompleteQuestResult.AlreadyClaimed)
            val replay = app.ownedContainer.purchaseItem(after.userId, "accessory_beret", after.operationId)
            assertTrue(replay is PurchaseResult.AlreadyPurchased)
        }
        composeRule.onNodeWithTag("tab_quests").performClick()
        waitForText("Đã xong hôm nay")
        composeRule.onAllNodesWithTag("complete_wake").assertCountEquals(0)
    }

    @Test
    fun threeQuestsToOutfit_reopenKeepsSpriteAndZeroBalance() {
        waitForTag("asa_character")
        composeRule.onNodeWithTag("tab_quests").performClick()
        waitForText("Bắt đầu ngày mới")
        composeRule.onNodeWithTag("complete_wake").performClick()
        waitForText("Hôm nay đã nhận 30/140 xu")
        composeRule.onNodeWithTag("complete_start_day").performClick()
        waitForText("Hôm nay đã nhận 50/140 xu")
        composeRule.onNodeWithTag("complete_personal_goal").performClick()
        waitForText("Hôm nay đã nhận 100/140 xu")
        waitForText("Đã xong hôm nay")
        composeRule.onNodeWithTag("tab_corner").performClick(); composeRule.onNodeWithTag("corner_shop").performClick()
        composeRule.wp5Balance("Số dư: 150 xu")
        composeRule.wp5Buy("outfit_pajama")
        waitForText("Đã thêm vào đồ của mình.")
        composeRule.wp5OpenOwnedFromDetails()
        composeRule.wp5Balance("Số dư: 0 xu")
        waitForTag("equip_outfit_pajama")
        composeRule.wp5ScrollTo("equip_outfit_pajama")
        composeRule.onNodeWithTag("equip_outfit_pajama").assertIsEnabled().performClick()
        waitForText("Đang mặc")
        composeRule.onNodeWithTag("tab_home").performClick()
        waitForDescription("Bộ đồ ngủ")
        val app = ApplicationProvider.getApplicationContext<TestAsaLifeApplication>()
        scenario.close()
        app.closeContainer()
        scenario = ActivityScenario.launch(MainActivity::class.java)
        waitForDescription("Bộ đồ ngủ")
        composeRule.onNodeWithTag("tab_corner").performClick(); composeRule.onNodeWithTag("corner_shop").performClick()
        composeRule.wp5Balance("Số dư: 0 xu")
        val after = runBlocking { snapshot(app) }
        assertEquals(0L, after.balance)
        assertEquals(1L, after.sakuraQuantity)
        assertEquals("outfit_pajama", after.outfitId)
        assertEquals(5, after.ledgerCount)
        runBlocking {
            listOf("wake" to after.wakeAttempt, "start_day" to after.startAttempt, "personal_goal" to after.goalAttempt).forEach { (quest, attempt) ->
                val result = app.ownedContainer.completeQuest(after.userId, quest, after.date, attempt)
                assertTrue(result is CompleteQuestResult.AlreadyClaimed)
            }
            val replay = app.ownedContainer.purchaseItem(after.userId, "outfit_pajama", after.operationId)
            assertTrue(replay is PurchaseResult.AlreadyPurchased)
            assertEquals(0L, app.ownedContainer.database.walletDao().balance(after.userId))
            assertEquals(5, app.ownedContainer.database.walletDao().count())
        }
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
            ) {
                return
            }
        }
        throw AssertionError("Missing text: " + text)
    }

    private suspend fun snapshot(app: TestAsaLifeApplication): LoopSnapshot {
        val db = app.ownedContainer.database
        val profile = db.profileDao().findProfile()!!
        val history = db.walletDao().history(profile.id)
        val date = app.controlledTime.snapshot().localDate
        val purchase = history.single { it.type == "PURCHASE" }
        val operation = purchase.idempotencyKey.removePrefix("purchase:${profile.id}:")
        val companion = db.companionDao().find(profile.id)
        return LoopSnapshot(
            userId = profile.id,
            date = date,
            balance = db.walletDao().balance(profile.id),
            giftId = history.single { it.type == "GIFT" }.id,
            rewardIds = history.filter { it.type == "REWARD" }.map { it.id },
            purchaseIds = listOf(purchase.id),
            operationId = operation,
            bowQuantity = db.inventoryDao().quantity(profile.id, "accessory_beret") ?: 0L,
            sakuraQuantity = db.inventoryDao().quantity(profile.id, "outfit_pajama") ?: 0L,
            accessoryId = companion?.equippedAccessoryId,
            outfitId = companion?.equippedOutfitId,
            ledgerCount = history.size,
            wakeAttempt = db.questDao().findAttemptByKey(profile.id, "wake", date.toString(), 1)!!.id,
            startAttempt = db.questDao().findAttemptByKey(profile.id, "start_day", date.toString(), 1)!!.id,
            goalAttempt = db.questDao().findAttemptByKey(profile.id, "personal_goal", date.toString(), 1)!!.id,
        )
    }
}

private data class LoopSnapshot(
    val userId: String,
    val date: LocalDate,
    val balance: Long,
    val giftId: String,
    val rewardIds: List<String>,
    val purchaseIds: List<String>,
    val operationId: String,
    val bowQuantity: Long,
    val sakuraQuantity: Long,
    val accessoryId: String?,
    val outfitId: String?,
    val ledgerCount: Int,
    val wakeAttempt: String,
    val startAttempt: String,
    val goalAttempt: String,
)
