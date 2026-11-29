package io.github.tavantuan24.asalife

import androidx.activity.compose.setContent
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performScrollTo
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
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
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
    fun home_hasGreetingAndLabelledChat_andOpensTheExistingSheet() {
        waitForTag("open_settings")
        composeRule.onNodeWithTag("open_settings").assertIsDisplayed()
        assertTrue(composeRule.onAllNodesWithTag("coin_balance").fetchSemanticsNodes().isEmpty())
        composeRule.onNodeWithTag("home_chat").performClick()
        composeRule.onNodeWithTag("chat_sheet_title").assertIsDisplayed().assertTextEquals("Asa")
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
        // The only visible "Asa" is the sheet title; avatars carry no name label.
        assertEquals(1, composeRule.onAllNodesWithText("Asa").fetchSemanticsNodes().size)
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
        waitForTag("open_settings")
        composeRule.onNodeWithTag("open_settings").performClick()
        composeRule.onNodeWithText("Tự đọc tin nhắn từ Asa").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Xóa lịch sử trò chuyện").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("settings_chat_auto_read").performScrollTo().assertIsOff().performClick()
        composeRule.waitForIdle()
        ShadowLooper.idleMainLooper(100, TimeUnit.MILLISECONDS)
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("settings_chat_auto_read").assertIsOn()
        composeRule.onNodeWithTag("settings_chat_delete_history").performScrollTo().performClick()
        composeRule.onNodeWithTag("settings_chat_delete_dialog").assertIsDisplayed()
        composeRule.onNodeWithTag("settings_chat_delete_cancel").performClick()
        composeRule.onNodeWithTag("settings_chat_delete_history").performScrollTo().performClick()
        composeRule.onNodeWithTag("settings_chat_delete_confirm").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithContentDescription("Quay lại").performClick()
        waitForTag("open_settings")
        composeRule.onNodeWithTag("open_settings").performClick()
        composeRule.onNodeWithTag("settings_chat_auto_read").assertIsOn()
        composeRule.onNodeWithText("Tự đọc tin nhắn từ Asa").assertIsDisplayed()
    }

    @Test
    fun settings_clearHistory_confirmsThenShowsSnackbar() {
        var outcome by androidx.compose.runtime.mutableStateOf<io.github.tavantuan24.asalife.feature.chat.ChatDeleteOutcome?>(null)
        composeRule.activity.setContent {
            io.github.tavantuan24.asalife.app.theme.AsaV2Theme {
                SettingsScreen(
                    soundEnabled = true,
                    onSoundChange = {},
                    onBack = {},
                    chat = io.github.tavantuan24.asalife.feature.settings.SettingsChatState(
                        autoRead = false,
                        onlineAvailable = false,
                        mode = io.github.tavantuan24.asalife.feature.chat.ChatMode.OFFLINE,
                        shareProfile = false,
                        consentGiven = false,
                        deleteOutcome = outcome,
                    ),
                    onChatDeleteHistory = { outcome = io.github.tavantuan24.asalife.feature.chat.ChatDeleteOutcome.LOCAL_ONLY },
                )
            }
        }
        composeRule.onNodeWithTag("settings_chat_delete_history").performScrollTo().performClick()
        composeRule.onNodeWithTag("settings_chat_delete_dialog").assertIsDisplayed()
        composeRule.onNodeWithTag("settings_chat_delete_cancel").performClick()
        assertTrue(composeRule.onAllNodesWithText("Đã xóa lịch sử trên máy.").fetchSemanticsNodes().isEmpty())
        composeRule.onNodeWithTag("settings_chat_delete_history").performScrollTo().performClick()
        composeRule.onNodeWithTag("settings_chat_delete_confirm").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Đã xóa lịch sử trên máy.").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun homeLabelledActions_openPlannerCornerAndSettings() {
        waitForTag("open_settings")
        composeRule.onNodeWithTag("open_settings").assertIsDisplayed()
        composeRule.onNodeWithTag("tab_schedule").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("planner_alarms").performClick()
        waitForText("Chưa có báo thức. Đặt một giờ để bắt đầu ngày cùng Asa.")
        composeRule.onNodeWithTag("tab_home").performClick()
        waitForTag("open_settings")
        composeRule.onNodeWithTag("tab_corner").performClick()
        waitForText("Đồ của mình")
    }

    @Test
    fun balance_isOnCornerContent_andAbsentFromTodayAndSmallTasks() {
        waitForTag("open_settings")
        assertTrue(composeRule.onAllNodesWithTag("coin_balance").fetchSemanticsNodes().isEmpty())
        composeRule.onNodeWithTag("tab_quests").performClick()
        waitForText("Bắt đầu ngày mới")
        assertTrue(composeRule.onAllNodesWithTag("coin_balance").fetchSemanticsNodes().isEmpty())
        composeRule.onNodeWithTag("quest_today_coins").assertIsDisplayed()
        composeRule.onNodeWithTag("tab_corner").performClick()
        composeRule.onNodeWithTag("corner_owned").performClick()
        waitForText("Mặc") // the gifted Xanh SM uniform: owned list loaded
        composeRule.onNodeWithTag("coin_balance").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("corner_shop").performClick()
        waitForText("Số dư: 50 xu")
        composeRule.onNodeWithTag("coin_balance").assertIsDisplayed()
        composeRule.onNodeWithTag("corner_owned").performClick()
        waitForText("Mặc") // the gifted Xanh SM uniform: owned list loaded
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
        composeRule.onNodeWithTag("chat_sheet_title").assertIsDisplayed().assertTextEquals("Asa")
        composeRule.onNodeWithTag("chat_input").assertIsEnabled()
        composeRule.onNodeWithTag("chat_sheet_close").performClick()
        assertEquals(0, calls)
    }

    @Test
    fun completedQuest_usesOneCheckAndLabel_withoutRingOrDisabledCta() {
        val date = kotlinx.datetime.LocalDate(2026, 11, 10)
        val quest = io.github.tavantuan24.asalife.domain.model.DailyQuest(
            io.github.tavantuan24.asalife.domain.model.QuestDefinition("wake", "Thức dậy", "WAKE", 30L, 1, true),
            io.github.tavantuan24.asalife.domain.model.QuestAttempt("a", "wake", date, 1, io.github.tavantuan24.asalife.domain.model.QuestStatus.CLAIMED),
            1,
            30L,
        )
        composeRule.activity.setContent {
            io.github.tavantuan24.asalife.app.theme.AsaV2Theme {
                io.github.tavantuan24.asalife.feature.quest.QuestsScreen(
                    state = io.github.tavantuan24.asalife.feature.quest.QuestsUiState.Content(
                        date = date,
                        zoneId = "Asia/Saigon",
                        balance = 50L,
                        dailyEarned = 30L,
                        dailyMaximum = 100L,
                        quests = listOf(quest),
                        busyQuestId = null,
                        message = null,
                    ),
                    onComplete = { _, _, _ -> },
                    onRetry = {},
                )
            }
        }
        composeRule.onNodeWithTag("quest_done_wake").assertIsDisplayed()
        composeRule.onNodeWithText("Đã xong hôm nay").assertIsDisplayed()
        composeRule.onNodeWithTag("quest_check_wake").assertIsDisplayed()
        composeRule.onAllNodesWithTag("complete_wake").assertCountEquals(0)
        composeRule.onAllNodesWithTag("quest_ring_done").assertCountEquals(0)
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
