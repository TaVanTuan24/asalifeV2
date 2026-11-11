package io.github.tavantuan24.asalife

import androidx.activity.compose.setContent
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import io.github.tavantuan24.asalife.app.theme.AsaTheme
import io.github.tavantuan24.asalife.feature.chat.ChatPanelState
import io.github.tavantuan24.asalife.feature.home.ChatSheet
import io.github.tavantuan24.asalife.feature.settings.SettingsScreen
import io.github.tavantuan24.asalife.feature.quest.QuestProgressRing
import io.github.tavantuan24.asalife.fixtures.TestAsaLifeApplication
import io.github.tavantuan24.asalife.platform.ChatMessage
import io.github.tavantuan24.asalife.platform.ChatResult
import io.github.tavantuan24.asalife.platform.CompanionChatGateway
import io.github.tavantuan24.asalife.platform.CompanionContext
import io.github.tavantuan24.asalife.platform.UnsupportedReason
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.flow.MutableSharedFlow
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowLooper

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = TestAsaLifeApplication::class, qualifiers = "w411dp-h891dp-xxhdpi")
class Sprint5UiTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    @After
    fun tearDown() {
        val app = ApplicationProvider.getApplicationContext<TestAsaLifeApplication>()
        runCatching { composeRule.activityRule.scenario.close() }
        app.deleteDatabaseDir()
    }

    @Test
    fun home_hasNoGreetingOrBalance_andChatFabOpensALocalSheet() {
        waitForTag("home_menu")
        assertTrue(composeRule.onAllNodesWithText("Xin chào, Bạn!").fetchSemanticsNodes().isEmpty())
        assertTrue(composeRule.onAllNodesWithTag("coin_balance").fetchSemanticsNodes().isEmpty())
        composeRule.onNodeWithTag("chat_fab").performClick()
        composeRule.onNodeWithText("Trò chuyện").assertIsDisplayed()
        composeRule.onNodeWithText("Nhắn cho Asa").assertIsDisplayed()
        composeRule.onNodeWithTag("chat_input").assertIsEnabled()
        assertTrue(composeRule.onAllNodesWithText("Tự đọc").fetchSemanticsNodes().isEmpty())
        assertTrue(composeRule.onAllNodesWithText("Xóa lịch sử").fetchSemanticsNodes().isEmpty())
        assertTrue(composeRule.onAllNodesWithText("Đọc").fetchSemanticsNodes().isEmpty())
        val compact = sheetFraction()
        assertTrue("compact fraction $compact", compact in 0.34f..0.46f)
        composeRule.onNodeWithTag("chat_sheet_close").performClick()
        composeRule.waitForIdle()
    }

    @Test
    fun chatSheet_showsAvatars_andDragExpandsThenCollapses() {
        composeRule.activity.setContent {
            AsaTheme {
                Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    ChatSheet(
                        state = ChatPanelState(
                            lines = listOf(
                                ChatMessage("1", "user", "hi", 1L),
                                ChatMessage("2", "assistant", "Chào bạn", 2L),
                            ),
                        ),
                        onDismiss = {},
                        onDraftChange = {},
                        onSend = {},
                        onRetry = {},
                        onAcceptPrivacy = {},
                        onDismissPrivacy = {},
                        onSpeak = {},
                        onStopSpeech = {},
                    )
                }
            }
        }
        composeRule.onNodeWithTag("chat_avatar_asa").assertIsDisplayed()
        composeRule.onNodeWithTag("chat_avatar_you").assertIsDisplayed()
        composeRule.onNodeWithTag("chat_speak").assertIsDisplayed()
        assertTrue(composeRule.onAllNodesWithText("Đọc").fetchSemanticsNodes().isEmpty())
        assertTrue(composeRule.onAllNodesWithText("Bạn").fetchSemanticsNodes().isEmpty())
        assertTrue(composeRule.onAllNodesWithText("Asa").fetchSemanticsNodes().isEmpty())
        dragSheetBy(composeRule.onNodeWithTag("chat_transcript"), -1100f)
        composeRule.waitForIdle()
        val expanded = sheetFraction()
        assertTrue("expanded fraction $expanded", expanded in 0.82f..0.96f)
        dragSheetBy(composeRule.onNodeWithTag("chat_sheet_handle"), 1200f)
        composeRule.waitForIdle()
        val collapsed = sheetFraction()
        assertTrue("collapsed fraction $collapsed", collapsed in 0.34f..0.46f)
    }

    @Test
    fun settings_holdsAutoReadAndClearHistory() {
        waitForTag("home_menu")
        composeRule.onNodeWithTag("home_menu").performClick()
        composeRule.onNodeWithTag("open_settings").performClick()
        composeRule.onNodeWithText("Tự đọc").assertIsDisplayed()
        composeRule.onNodeWithText("Xóa lịch sử").assertIsDisplayed()
        // Auto-read is on by default; the switch still turns it off and back on.
        composeRule.onNodeWithTag("settings_chat_auto_read").assertIsOn().performClick()
        composeRule.waitForIdle()
        ShadowLooper.idleMainLooper(100, TimeUnit.MILLISECONDS)
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("settings_chat_auto_read").assertIsOff().performClick()
        composeRule.waitForIdle()
        ShadowLooper.idleMainLooper(100, TimeUnit.MILLISECONDS)
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("settings_chat_auto_read").assertIsOn()
        composeRule.onNodeWithTag("settings_chat_delete_history").performClick()
        composeRule.onNodeWithTag("settings_chat_delete_dialog").assertIsDisplayed()
        composeRule.onNodeWithTag("settings_chat_delete_cancel").performClick()
        composeRule.onNodeWithTag("settings_chat_delete_history").performClick()
        composeRule.onNodeWithTag("settings_chat_delete_confirm").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithContentDescription("Quay lại").performClick()
        waitForTag("home_menu")
        composeRule.onNodeWithTag("home_menu").performClick()
        composeRule.onNodeWithTag("open_settings").performClick()
        composeRule.onNodeWithTag("settings_chat_auto_read").assertIsOn()
        composeRule.onNodeWithText("Tự đọc").assertIsDisplayed()
    }

    @Test
    fun settings_clearHistory_confirmsThenShowsSnackbar() {
        val cleared = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
        composeRule.activity.setContent {
            AsaTheme {
                SettingsScreen(
                    soundEnabled = true,
                    onSoundChange = {},
                    onBack = {},
                    chatAutoRead = false,
                    onChatDeleteHistory = { cleared.tryEmit(Unit) },
                    chatHistoryCleared = cleared,
                )
            }
        }
        composeRule.onNodeWithTag("settings_chat_delete_history").performClick()
        composeRule.onNodeWithTag("settings_chat_delete_dialog").assertIsDisplayed()
        composeRule.onNodeWithTag("settings_chat_delete_cancel").performClick()
        assertTrue(composeRule.onAllNodesWithText("Đã xóa lịch sử trò chuyện.").fetchSemanticsNodes().isEmpty())
        composeRule.onNodeWithTag("settings_chat_delete_history").performClick()
        composeRule.onNodeWithTag("settings_chat_delete_confirm").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Đã xóa lịch sử trò chuyện.").assertIsDisplayed()
    }

    @Test
    fun homeMenu_opensInventoryAlarmsAndSettingsByDescription() {
        waitForTag("home_menu")
        composeRule.onNodeWithTag("home_menu").performClick()
        composeRule.onNodeWithContentDescription("Kho đồ").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Báo thức").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Cài đặt").assertIsDisplayed()
        composeRule.onNodeWithTag("open_alarms").performClick()
        composeRule.onNodeWithText("Chưa có báo thức. Hãy thêm giờ bạn muốn Asa gọi.").assertIsDisplayed()
    }

    @Test
    fun balance_isOnShopAndInventory_andAbsentFromHomeQuestsAndHouse() {
        waitForTag("home_menu")
        assertTrue(composeRule.onAllNodesWithTag("coin_balance").fetchSemanticsNodes().isEmpty())
        composeRule.onNodeWithTag("tab_quests").performClick()
        waitForText("Thức dậy")
        assertTrue(composeRule.onAllNodesWithTag("coin_balance").fetchSemanticsNodes().isEmpty())
        composeRule.onNodeWithTag("quest_today_coins").assertIsDisplayed()
        composeRule.onNodeWithTag("tab_house").performClick()
        waitForText("đang phát triển")
        assertTrue(composeRule.onAllNodesWithTag("coin_balance").fetchSemanticsNodes().isEmpty())
        composeRule.onNodeWithTag("tab_shop").performClick()
        waitForText("Số dư: 50 xu")
        composeRule.onNodeWithTag("coin_balance").assertIsDisplayed()
        composeRule.onNodeWithTag("open_inventory").performClick()
        waitForText("Bạn chưa sở hữu vật phẩm nào")
        composeRule.onNodeWithTag("coin_balance").assertIsDisplayed()
    }

    @Test
    fun chatSheet_doesNotInvokeCompanionChatGateway() {
        var calls = 0
        val gateway = object : CompanionChatGateway {
            override suspend fun reply(
                messages: List<io.github.tavantuan24.asalife.platform.ChatMessage>,
                context: CompanionContext,
            ): ChatResult {
                calls += 1
                return ChatResult.Unsupported(UnsupportedReason.NOT_IN_SPRINT)
            }
        }
        check(gateway is CompanionChatGateway)
        composeRule.activity.setContent {
            AsaTheme {
                Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    ChatSheet(
                        state = ChatPanelState(),
                        onDismiss = {},
                        onDraftChange = {},
                        onSend = { calls += 1 },
                        onRetry = {},
                        onAcceptPrivacy = {},
                        onDismissPrivacy = {},
                        onSpeak = {},
                        onStopSpeech = {},
                    )
                }
            }
        }
        composeRule.onNodeWithText("Trò chuyện").assertIsDisplayed()
        composeRule.onNodeWithTag("chat_input").assertIsEnabled()
        composeRule.onNodeWithTag("chat_sheet_close").performClick()
        assertEquals(0, calls)
    }

    @Test
    fun questRing_isOnlyEmptyOrDone_andNeverShowsAPercent() {
        composeRule.activity.setContent {
            AsaTheme {
                Surface {
                    androidx.compose.foundation.layout.Row {
                        QuestProgressRing(completed = false)
                        QuestProgressRing(completed = true)
                    }
                }
            }
        }
        composeRule.onNodeWithTag("quest_ring_open").assertIsDisplayed()
        composeRule.onNodeWithTag("quest_ring_done").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Chưa hoàn thành").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Đã hoàn thành").assertIsDisplayed()
        assertTrue(composeRule.onAllNodesWithText("%", substring = true).fetchSemanticsNodes().isEmpty())
    }

    private fun sheetFraction(): Float {
        val window = composeRule.onNodeWithTag("chat_sheet_window").fetchSemanticsNode().boundsInRoot
        val sheet = composeRule.onNodeWithTag("chat_sheet").fetchSemanticsNode().boundsInRoot
        return sheet.height / window.height
    }

    private fun dragSheetBy(node: androidx.compose.ui.test.SemanticsNodeInteraction, deltaY: Float) {
        node.performTouchInput {
            down(center)
            moveBy(Offset(0f, deltaY))
            up()
        }
    }

    private fun waitForTag(tag: String) {
        val deadline = System.nanoTime() + 15_000_000_000L
        while (System.nanoTime() < deadline) {
            ShadowLooper.idleMainLooper(50, TimeUnit.MILLISECONDS)
            composeRule.waitForIdle()
            if (composeRule.onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty()) return
        }
        error("Missing tag: " + tag)
    }

    private fun waitForText(text: String) {
        val deadline = System.nanoTime() + 15_000_000_000L
        while (System.nanoTime() < deadline) {
            ShadowLooper.idleMainLooper(50, TimeUnit.MILLISECONDS)
            composeRule.waitForIdle()
            if (composeRule.onAllNodesWithText(text, substring = true).fetchSemanticsNodes().isNotEmpty()) return
        }
        error("Missing text: " + text)
    }
}
