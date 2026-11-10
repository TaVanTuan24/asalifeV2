package io.github.tavantuan24.asalife

import androidx.activity.compose.setContent
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import io.github.tavantuan24.asalife.app.theme.AsaTheme
import io.github.tavantuan24.asalife.app.theme.AsaV2Theme
import io.github.tavantuan24.asalife.domain.model.CompanionEquipment
import io.github.tavantuan24.asalife.domain.model.CompleteQuestResult
import io.github.tavantuan24.asalife.domain.model.DailyQuest
import io.github.tavantuan24.asalife.domain.model.InventoryItem
import io.github.tavantuan24.asalife.domain.model.ItemType
import io.github.tavantuan24.asalife.domain.model.QuestAttempt
import io.github.tavantuan24.asalife.domain.model.QuestDefinition
import io.github.tavantuan24.asalife.domain.model.QuestStatus
import io.github.tavantuan24.asalife.domain.model.ShopItem
import io.github.tavantuan24.asalife.feature.quest.QuestsScreen
import io.github.tavantuan24.asalife.feature.quest.QuestsUiState
import io.github.tavantuan24.asalife.feature.shop.ShopScreen
import io.github.tavantuan24.asalife.feature.shop.ShopUiState
import io.github.tavantuan24.asalife.fixtures.TestAsaLifeApplication
import java.util.concurrent.TimeUnit
import kotlin.test.assertTrue
import kotlin.time.Instant
import kotlinx.coroutines.runBlocking
import kotlinx.datetime.LocalDate
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowLooper

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = TestAsaLifeApplication::class, qualifiers = "w411dp-h1200dp-xxhdpi")
class QuestShopUiTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    @After
    fun tearDown() {
        runCatching { composeRule.activityRule.scenario.close() }
        ApplicationProvider.getApplicationContext<TestAsaLifeApplication>().deleteDatabaseDir()
    }

    @Test
    fun commands_showVietnameseBusyInsufficientAndOwnedStates() {
        val date = LocalDate.parse("2026-11-03")
        val wake = DailyQuest(
            QuestDefinition("wake", "Thức dậy", "WAKE", 30L, 1, true),
            QuestAttempt("a", "wake", date, 1, QuestStatus.CLAIMED),
            1,
            30L,
        )
        val start = DailyQuest(
            QuestDefinition("start_day", "Bắt đầu ngày làm việc hoặc học tập", "START_DAY", 20L, 1, true),
            QuestAttempt("b", "start_day", date, 1, QuestStatus.AVAILABLE),
            0,
            0L,
        )
        composeRule.activity.setContent {
            AsaV2Theme {
                QuestsScreen(
                    state = QuestsUiState.Content(date, "UTC", 80L, 30L, 100L, listOf(wake, start), "start_day", "Đang xử lý…"),
                    onComplete = { _, _, _ -> },
                    onRetry = {},
                )
            }
        }
        composeRule.onNodeWithText("Đã xong hôm nay").assertIsDisplayed()
        composeRule.onNodeWithText("Đã xong hôm nay").assertIsDisplayed()
        composeRule.onNodeWithText("Mình làm xong rồi").assertIsDisplayed()
        composeRule.onAllNodesWithText("Bạn tự đánh dấu", substring = true)[0].assertIsDisplayed()
        composeRule.onNodeWithTag("quest_done_wake", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithTag("complete_start_day").assertIsNotEnabled()
        val bounds = composeRule.onNodeWithTag("complete_start_day").getUnclippedBoundsInRoot()
        assertTrue((bounds.bottom - bounds.top) >= 48.dp)
        val bow = ShopItem("accessory_beret", ItemType.ACCESSORY, "Mũ beret", 80L, "accessory.beret.v1", false, true, 1L)
        val sakura = ShopItem("outfit_pajama", ItemType.OUTFIT, "Bộ đồ ngủ", 150L, "outfit.pajama.v1", false, true, 0L)
        composeRule.activity.setContent {
            AsaTheme {
                ShopScreen(
                    state = ShopUiState.Content(
                        balance = 0L,
                        items = listOf(bow, sakura),
                        inventory = listOf(InventoryItem("accessory_beret", "Mũ beret", ItemType.ACCESSORY, "accessory.beret.v1", 1L, true)),
                        equipment = CompanionEquipment(accessoryId = "accessory_beret", accessoryName = "Mũ beret"),
                        busyItemId = null,
                        busyAction = null,
                        message = "Chưa đủ xu",
                    ),
                    onBuy = {},
                    onRetry = {},
                )
            }
        }
        composeRule.onAllNodesWithText("Đang mặc")[0].assertIsDisplayed()
        composeRule.onAllNodesWithText("Chưa đủ xu")[0].assertIsDisplayed()
        composeRule.onNodeWithText("Kho đồ").assertIsDisplayed()
        composeRule.onNodeWithTag("buy_accessory_beret").assertIsNotEnabled()
        composeRule.onNodeWithTag("buy_outfit_pajama").assertIsNotEnabled()
        org.junit.Assert.assertTrue(composeRule.onAllNodesWithTag("equip_accessory_beret").fetchSemanticsNodes().isEmpty())
        org.junit.Assert.assertTrue(composeRule.onAllNodesWithText("Trang bị").fetchSemanticsNodes().isEmpty())
        val buyBounds = composeRule.onNodeWithTag("buy_outfit_pajama").getUnclippedBoundsInRoot()
        assertTrue((buyBounds.bottom - buyBounds.top) >= 48.dp)
        var retries = 0
        composeRule.activity.setContent {
            AsaTheme {
                ShopScreen(
                    state = ShopUiState.Content(
                        balance = 0L,
                        items = listOf(bow, sakura),
                        inventory = listOf(InventoryItem("accessory_beret", "Mũ beret", ItemType.ACCESSORY, "accessory.beret.v1", 1L, true)),
                        equipment = CompanionEquipment(accessoryId = "accessory_beret", accessoryName = "Mũ beret"),
                        busyItemId = null,
                        busyAction = null,
                        message = null,
                        pendingPurchase = true,
                    ),
                    onBuy = {},
                    onRetry = { retries += 1 },
                )
            }
        }
        composeRule.onNodeWithTag("buy_accessory_beret").assertIsNotEnabled()
        composeRule.onNodeWithTag("shop_pending_retry").assertIsEnabled().performClick()
        assertEquals(1, retries)
        val retryBounds = composeRule.onNodeWithTag("shop_pending_retry").getUnclippedBoundsInRoot()
        assertTrue((retryBounds.bottom - retryBounds.top) >= 48.dp)
        composeRule.activity.setContent {
            AsaV2Theme {
                QuestsScreen(QuestsUiState.Error, { _, _, _ -> }, {})
            }
        }
        composeRule.onNodeWithText("Chưa đọc được việc nhỏ trên máy.").assertIsDisplayed()
        composeRule.onNodeWithText("Thử lại").assertIsEnabled()
        composeRule.activity.setContent {
            AsaTheme { ShopScreen(ShopUiState.Empty(50L), {}, {}) }
        }
        composeRule.onNodeWithText("Chưa có vật phẩm đang bán.").assertIsDisplayed()
    }

    @Test
    fun dayChangesWhileVisible_refreshQuestRowsWithoutRestart() {
        waitForTag("home_greeting")
        composeRule.onNodeWithTag("tab_quests").performClick()
        waitForText("Bắt đầu ngày mới")
        composeRule.onNodeWithTag("complete_wake").performClick()
        waitForText("Đã xong hôm nay")
        val app = ApplicationProvider.getApplicationContext<TestAsaLifeApplication>()
        val oldDate = app.controlledTime.snapshot().localDate
        val attempt = runBlocking {
            val db = app.ownedContainer.database
            val user = db.profileDao().findProfile()!!.id
            db.questDao().findAttemptByKey(user, "wake", oldDate.toString(), 1)!!.id to user
        }
        app.epochMillis = Instant.parse("2026-11-04T00:30:00Z").toEpochMilliseconds()
        app.appContainer.notifyTimeChanged()
        waitForText("4 tháng 11")
        waitForText("Mình làm xong rồi")
        val balance = runBlocking {
            val result = app.ownedContainer.completeQuest(attempt.second, "wake", oldDate, attempt.first)
            assertTrue(result is CompleteQuestResult.DayChanged)
            app.ownedContainer.database.walletDao().balance(attempt.second)
        }
        assertEquals(80L, balance)
        app.epochMillis = Instant.parse("2026-11-03T12:00:00Z").toEpochMilliseconds()
        app.appContainer.notifyTimeChanged()
        waitForText("3 tháng 11")
        waitForText("Đã xong hôm nay")
    }

    private fun waitForTag(tag: String) {
        val deadline = System.nanoTime() + 15_000_000_000L
        while (System.nanoTime() < deadline) {
            org.robolectric.shadows.ShadowLooper.idleMainLooper(50, java.util.concurrent.TimeUnit.MILLISECONDS)
            composeRule.waitForIdle()
            if (composeRule.onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty()) return
        }
        error("Missing tag: " + tag)
    }

    private fun waitForText(text: String) {
        val deadline = System.nanoTime() + 20_000_000_000L
        while (System.nanoTime() < deadline) {
            ShadowLooper.idleMainLooper(50, TimeUnit.MILLISECONDS)
            composeRule.waitForIdle()
            if (composeRule.onAllNodesWithText(text, substring = true).fetchSemanticsNodes().isNotEmpty()) return
        }
        throw AssertionError("Missing text: " + text)
    }
}
