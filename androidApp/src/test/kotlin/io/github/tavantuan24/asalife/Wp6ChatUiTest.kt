package io.github.tavantuan24.asalife

import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.height
import androidx.compose.ui.unit.width
import io.github.tavantuan24.asalife.app.theme.AsaTheme
import io.github.tavantuan24.asalife.data.remote.ChatContextLoader
import io.github.tavantuan24.asalife.domain.repository.MemoryChatHistoryStore
import io.github.tavantuan24.asalife.feature.chat.ChatNotice
import io.github.tavantuan24.asalife.feature.chat.ChatPanelState
import io.github.tavantuan24.asalife.feature.chat.ChatViewModel
import io.github.tavantuan24.asalife.feature.home.ChatAsaFigure
import io.github.tavantuan24.asalife.feature.home.ChatSheet
import io.github.tavantuan24.asalife.platform.ChatMessage
import io.github.tavantuan24.asalife.platform.ChatResult
import io.github.tavantuan24.asalife.platform.CompanionChatGateway
import io.github.tavantuan24.asalife.platform.CompanionContext
import io.github.tavantuan24.asalife.platform.SpeechEngine
import io.github.tavantuan24.asalife.platform.SpeechResult
import io.github.tavantuan24.asalife.fixtures.RenderHostApplication
import io.github.tavantuan24.asalife.fixtures.resetWp5Environment
import java.util.Locale
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlinx.coroutines.runBlocking
import org.robolectric.shadows.ShadowLooper
import org.junit.After
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = RenderHostApplication::class, qualifiers = "w411dp-h891dp-xxhdpi")
class Wp6ChatUiTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    @After
    fun reset() {
        resetWp5Environment()
        RuntimeEnvironment.setQualifiers("w411dp-h891dp-xxhdpi")
        RuntimeEnvironment.setFontScale(1f)
    }

    private class Calls {
        var drafts = mutableListOf<String>()
        var sends = 0
        var retries = 0
        var dismiss = 0
        var stops = 0
    }

    /** Holds the draft so typing and starters behave as with the real view model. */
    private fun show(initial: ChatPanelState, calls: Calls = Calls()): Calls {
        Locale.setDefault(Locale.forLanguageTag("vi-VN"))
        composeRule.activity.setContent {
            AsaTheme {
                Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    androidx.compose.runtime.key(initial) {
                        var state by remember { mutableStateOf(initial) }
                        Sheet(state, calls) { state = state.copy(draft = it) }
                    }
                }
            }
        }
        composeRule.waitForIdle()
        return calls
    }

    @Composable
    private fun Sheet(state: ChatPanelState, calls: Calls, onDraft: (String) -> Unit) {
        ChatSheet(
            state = state,
            onDismiss = { calls.dismiss += 1 },
            onDraftChange = {
                calls.drafts += it
                onDraft(it)
            },
            onSend = { calls.sends += 1 },
            onRetry = { calls.retries += 1 },
            onSpeak = {},
            onStopSpeech = { calls.stops += 1 },
        )
    }

    private fun none(tag: String) = composeRule.onAllNodes(hasTestTag(tag)).fetchSemanticsNodes().isEmpty()

    @Test
    fun actionCard_buttonsSendTheMessageId_andASavedCardHasNoButtons() {
        Locale.setDefault(Locale.forLanguageTag("vi-VN"))
        val taps = mutableListOf<String>()
        val offered = ChatMessage(
            "a9", "assistant", "Ok nè", 2L,
            action = io.github.tavantuan24.asalife.domain.chat.ChatAlarmAction.Create("Uống thuốc", 14, 0, 0),
        )
        var state by mutableStateOf(ChatPanelState(lines = listOf(offered)))
        composeRule.activity.setContent {
            AsaTheme {
                ChatSheet(
                    state = state,
                    onDismiss = {},
                    onDraftChange = {},
                    onSend = {},
                    onRetry = {},
                    onSpeak = {},
                    onStopSpeech = {},
                    actions = io.github.tavantuan24.asalife.feature.home.ChatActionCallbacks(
                        onConfirm = { taps += "save:$it" },
                        onDismiss = { taps += "dismiss:$it" },
                        onEdit = { taps += "edit:$it" },
                    ),
                )
            }
        }
        // The card sits in the dialog box, with Asa's latest line.
        composeRule.onNodeWithTag("chat_story_line").assertTextContains("Ok nè")
        composeRule.onNodeWithText("Báo thức mới").assertIsDisplayed()
        composeRule.onNodeWithTag("chat_action_time", useUnmergedTree = true).assertTextEquals("14:00")
        composeRule.onNodeWithText("Một lần · Uống thuốc").assertIsDisplayed()
        composeRule.onNodeWithTag("chat_action_save").performClick()
        composeRule.onNodeWithTag("chat_action_edit").performClick()
        composeRule.onNodeWithTag("chat_action_dismiss").performClick()
        assertEquals(listOf("save:a9", "edit:a9", "dismiss:a9"), taps)
        state = state.copy(actionStates = mapOf("a9" to io.github.tavantuan24.asalife.feature.chat.ChatActionState.SAVED))
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("chat_action_status").assertTextContains("Đã lưu", substring = true)
        assertTrue(none("chat_action_save"))
        state = state.copy(actionStates = mapOf("a9" to io.github.tavantuan24.asalife.feature.chat.ChatActionState.DISMISSED))
        composeRule.waitForIdle()
        assertTrue(none("chat_action_card"))
    }

    @Test
    @GraphicsMode(GraphicsMode.Mode.NATIVE) // real text measuring, so the reply really fills the box
    fun longReply_keepsTheActionCardButtonsInsideTheStoryBox() {
        val long = "Được luôn! Mình thêm lịch học tiếng Anh 19:00–20:00 vào thứ Hai và thứ Tư hằng tuần nhé. " +
            "Bạn nhớ để ý khoảng nghỉ giữa buổi học và giờ ăn tối cho thoải mái nha. ".repeat(3)
        show(
            ChatPanelState(
                lines = listOf(
                    ChatMessage(
                        "a7", "assistant", long, 2L,
                        action = io.github.tavantuan24.asalife.domain.chat.ChatAlarmAction.Create("Học tiếng Anh", 19, 0, 0),
                    ),
                ),
            ),
        )
        val box = composeRule.onNodeWithTag("chat_story_box").getUnclippedBoundsInRoot()
        listOf("chat_action_save", "chat_action_edit", "chat_action_dismiss").forEach { tag ->
            val b = composeRule.onNodeWithTag(tag).getUnclippedBoundsInRoot()
            assertTrue(b.top >= box.top - 1.dp && b.bottom <= box.bottom + 1.dp, "$tag scrolled out of the story box: $b in $box")
        }
    }

    @Test
    fun memoryNote_showsSavedThenUndone() {
        Locale.setDefault(Locale.forLanguageTag("vi-VN"))
        val taps = mutableListOf<String>()
        val note = io.github.tavantuan24.asalife.domain.chat.ChatMemoryNote.Saved(
            "mem-1", io.github.tavantuan24.asalife.domain.chat.ChatMemoryKind.CALL_USER, "anh Tuấn",
        )
        var state by mutableStateOf(
            ChatPanelState(
                lines = listOf(ChatMessage("a7", "assistant", "Dạ, Asa nhớ rồi nha", 2L)),
                memoryNotes = mapOf("a7" to listOf(io.github.tavantuan24.asalife.feature.chat.ChatMemoryNoteUi(note))),
            ),
        )
        composeRule.activity.setContent {
            AsaTheme {
                ChatSheet(
                    state = state,
                    onDismiss = {},
                    onDraftChange = {},
                    onSend = {},
                    onRetry = {},
                    onSpeak = {},
                    onStopSpeech = {},
                    actions = io.github.tavantuan24.asalife.feature.home.ChatActionCallbacks(
                        onUndoMemory = { message, memory -> taps += "$message:$memory" },
                    ),
                )
            }
        }
        composeRule.onNodeWithText("Asa đã ghi nhớ: gọi bạn là anh Tuấn").assertIsDisplayed()
        composeRule.onNodeWithTag("chat_memory_undo").performClick()
        assertEquals(listOf("a7:mem-1"), taps)
        state = state.copy(
            memoryNotes = mapOf("a7" to listOf(io.github.tavantuan24.asalife.feature.chat.ChatMemoryNoteUi(note, undone = true))),
        )
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Đã bỏ").assertIsDisplayed()
        assertEquals(0, composeRule.onAllNodes(hasTestTag("chat_memory_undo")).fetchSemanticsNodes().size)
        state = state.copy(
            memoryNotes = mapOf("a7" to listOf(io.github.tavantuan24.asalife.feature.chat.ChatMemoryNoteUi(note, changed = true))),
        )
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Đã đổi trong Cài đặt").assertIsDisplayed()
        assertEquals(0, composeRule.onAllNodes(hasTestTag("chat_memory_undo")).fetchSemanticsNodes().size)
    }

    @Test
    fun scheduleCard_showsTheBlock_andItsOwnGoneNote() {
        Locale.setDefault(Locale.forLanguageTag("vi-VN"))
        val block = io.github.tavantuan24.asalife.domain.schedule.ScheduleInterval(
            id = "rule-1",
            title = "Làm việc",
            category = io.github.tavantuan24.asalife.domain.schedule.ScheduleCategory.WORK,
            weekdaysMask = 1,
            startMinute = 510,
            endMinute = 720,
        )
        val ref = io.github.tavantuan24.asalife.domain.chat.ChatScheduleRef("s1", block)
        val offered = ChatMessage(
            "a8", "assistant", "Ok nè", 2L,
            action = io.github.tavantuan24.asalife.domain.chat.ChatScheduleAction.Delete(ref),
        )
        composeRule.activity.setContent {
            AsaTheme {
                ChatSheet(
                    state = ChatPanelState(
                        lines = listOf(offered),
                        actionStates = mapOf("a8" to io.github.tavantuan24.asalife.feature.chat.ChatActionState.GONE),
                    ),
                    onDismiss = {},
                    onDraftChange = {},
                    onSend = {},
                    onRetry = {},
                    onSpeak = {},
                    onStopSpeech = {},
                )
            }
        }
        composeRule.onNodeWithText("Xoá khỏi lịch").assertIsDisplayed()
        composeRule.onNodeWithTag("chat_action_time", useUnmergedTree = true).assertTextEquals("08:30–12:00")
        composeRule.onNodeWithText("T2 · Làm việc (Công việc)").assertIsDisplayed()
        composeRule.onNodeWithTag("chat_action_status").assertTextContains("không còn trong lịch", substring = true)
    }

    @Test
    fun topBar_hasHistoryAndClose_andNoOfflineSwitch() {
        val calls = show(ChatPanelState(onlineAvailable = true))
        composeRule.onNodeWithTag("chat_sheet_title").assertTextContains("Asa")
        composeRule.onNodeWithTag("chat_history").assertTextContains("Lịch sử")
        assertTrue(composeRule.onAllNodes(hasText("ngoại tuyến", substring = true)).fetchSemanticsNodes().isEmpty())
        assertTrue(composeRule.onAllNodes(hasText("trực tuyến", substring = true)).fetchSemanticsNodes().isEmpty())
        composeRule.onNodeWithTag("chat_sheet_close").performClick()
        assertEquals(1, calls.dismiss)
    }

    @Test
    fun starters_fillComposerWithoutSending() {
        val calls = show(ChatPanelState())
        composeRule.onNodeWithTag("chat_greeting").assertTextContains("Chào bạn, mình là Asa. Bạn muốn nói gì nào?")
        composeRule.onNodeWithTag("chat_starter_1").assertTextContains("Động viên mình một chút.").performClick()
        composeRule.waitForIdle()
        assertEquals(listOf("Động viên mình một chút."), calls.drafts)
        assertEquals(0, calls.sends)
        composeRule.onNodeWithTag("chat_input").assertTextContains("Động viên mình một chút.")
        composeRule.onNodeWithTag("chat_send").assertIsEnabled()
    }

    @Test
    fun composerEditableWhileWaiting_sendDisabled() {
        val calls = show(ChatPanelState(sending = true, draft = "", lines = listOf(ChatMessage("u1", "user", "chào", 1L))))
        composeRule.onNodeWithTag("chat_typing").assertTextContains("Asa đang trả lời…")
        composeRule.onNodeWithTag("chat_input").assertIsEnabled().performTextInput("câu tiếp")
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("chat_input").assertTextContains("câu tiếp")
        composeRule.onNodeWithTag("chat_send").assertIsNotEnabled().performClick()
        assertEquals(0, calls.sends)
    }

    @Test
    fun latestReplyInTheBox_earlierLinesFadeBelowAsasChin() {
        val lines = (1..6).map { ChatMessage("m$it", if (it % 2 == 1) "user" else "assistant", "Tin $it", it.toLong()) }
        show(ChatPanelState(lines = lines))
        // Asa's last line is in the box, not in the fading lines.
        composeRule.onNodeWithTag("chat_story_line").assertTextContains("Tin 6")
        assertTrue(none("chat_line_m6"))
        composeRule.onNodeWithTag("chat_line_m5").assertIsDisplayed()
        val stage = composeRule.onNodeWithTag("chat_stage").getUnclippedBoundsInRoot()
        val transcript = composeRule.onNodeWithTag("chat_transcript").getUnclippedBoundsInRoot()
        val chin = stage.top + (ChatAsaFigure.Live2D.chinY(stage.width.value, stage.height.value)).dp
        assertTrue(transcript.top >= chin, "faded lines start at ${transcript.top}, above Asa's chin at $chin")
    }

    @Test
    @GraphicsMode(GraphicsMode.Mode.NATIVE) // real text measuring: the legacy mode never overflows two lines
    fun longEarlierLine_foldsToTwoLines_andOpensOnTap() {
        val long = "Tuan ơi, bạn đã mở app lên và hỏi mình rồi, vậy là đang tự chăm sóc bản thân rồi đó nha! " +
            "Mỗi bước nhỏ đều đáng ghi nhận, không cần phải hoàn hảo mới là tiến bộ."
        show(
            ChatPanelState(
                lines = listOf(
                    ChatMessage("m1", "assistant", long, 1L),
                    ChatMessage("m2", "user", "ok", 2L),
                    ChatMessage("m3", "assistant", "Tin 3", 3L),
                ),
            ),
        )
        val bubble = composeRule.onNode(hasText(long), useUnmergedTree = false)
        val folded = composeRule.onNodeWithTag("chat_line_m1").getUnclippedBoundsInRoot().height
        bubble.assert(SemanticsMatcher("offers Xem đầy đủ") { it.config.getOrNull(SemanticsActions.OnClick)?.label == "Xem đầy đủ" })
        bubble.performClick()
        composeRule.waitForIdle()
        val opened = composeRule.onNodeWithTag("chat_line_m1").getUnclippedBoundsInRoot().height
        assertTrue(opened > folded, "opened $opened should be taller than folded $folded")
        bubble.assert(SemanticsMatcher("offers Thu gọn") { it.config.getOrNull(SemanticsActions.OnClick)?.label == "Thu gọn" })
        bubble.performClick()
        composeRule.waitForIdle()
        assertEquals(folded, composeRule.onNodeWithTag("chat_line_m1").getUnclippedBoundsInRoot().height)
        // A short line is not a button.
        assertTrue(composeRule.onNode(hasText("ok")).fetchSemanticsNode().config.getOrNull(SemanticsActions.OnClick) == null)
    }

    @Test
    fun failedSend_marksTheLineAndOffersResend() {
        val calls = show(
            ChatPanelState(
                lines = listOf(ChatMessage("u1", "user", "chào", 1L)),
                canRetry = true,
                notice = ChatNotice.SEND_FAILED,
            ),
        )
        composeRule.onNodeWithTag("chat_not_sent").assertTextContains("Chưa gửi được")
        composeRule.onNodeWithTag("chat_send_failed").assertTextContains("kết nối", substring = true)
        composeRule.onNodeWithTag("chat_retry").performClick()
        assertEquals(1, calls.retries)
    }

    @Test
    fun history_listsEveryLineUnfaded_andClosesAlone() {
        val lines = (1..9).map { ChatMessage("m$it", if (it % 2 == 1) "user" else "assistant", "Tin $it", it.toLong()) }
        val calls = show(ChatPanelState(lines = lines))
        composeRule.onNodeWithTag("chat_history").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("chat_history_sheet").assertIsDisplayed()
        composeRule.onNodeWithText("Lịch sử trò chuyện").assertIsDisplayed()
        // Tin 1 has long faded off the stage; only Lịch sử still shows it.
        composeRule.onNodeWithText("Tin 1").assertExists()
        composeRule.onNodeWithTag("chat_history_close").performClick()
        composeRule.waitForIdle()
        assertTrue(none("chat_history_sheet"))
        assertEquals(0, calls.dismiss)
        composeRule.onNodeWithTag("chat_input").assertExists()
    }

    @Test
    fun closingSheet_stopsSpeechAndKeepsDraft() {
        var stops = 0
        var draft by mutableStateOf("nháp còn đó")
        composeRule.activity.setContent {
            io.github.tavantuan24.asalife.app.theme.AsaV2Theme {
                Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    io.github.tavantuan24.asalife.feature.home.HomeScreen(
                        state = io.github.tavantuan24.asalife.feature.home.HomeUiState.Content(
                            io.github.tavantuan24.asalife.domain.model.UserProfile("p", "Bạn", "UNSET", 0L),
                            0L,
                        ),
                        onRetry = {},
                        onOpenSettings = {},
                        motionAllowed = false,
                        chatState = ChatPanelState(draft = draft, speakingId = "a1"),
                        onChatDraftChange = { draft = it },
                        onChatStopSpeech = { stops += 1 },
                    )
                }
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("home_chat").performClick()
        composeRule.waitForIdle()
        // Home's own chips make way for the chat's top bar.
        assertTrue(none("open_settings"))
        composeRule.onNodeWithTag("chat_sheet_close").performClick()
        composeRule.waitForIdle()
        assertTrue(stops >= 1)
        assertTrue(none("chat_sheet"))
        composeRule.onNodeWithTag("open_settings").assertExists()
        composeRule.onNodeWithTag("home_chat").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("chat_input").assertTextContains("nháp còn đó")
    }

    @Test
    fun actions_at360And411_200_withAndWithoutIme_areReachable() {
        listOf("w360dp-h640dp-mdpi" to 240, "w411dp-h891dp-mdpi" to 320).forEach { (qualifiers, ime) ->
            RuntimeEnvironment.setQualifiers(qualifiers)
            RuntimeEnvironment.setFontScale(2f)
            show(
                ChatPanelState(
                    draft = "chào",
                    lines = listOf(ChatMessage("u1", "user", "một câu khá dài để kiểm tra xuống dòng", 1L)),
                    canRetry = true,
                    notice = ChatNotice.SEND_FAILED,
                ),
            )
            assertReachable(qualifiers)
            dispatchImeTo(composeRule.activity.window.decorView, ime)
            composeRule.waitForIdle()
            assertReachable("$qualifiers ime")
        }
    }

    private fun assertReachable(label: String) {
        val window = composeRule.onNodeWithTag("chat_sheet").getUnclippedBoundsInRoot()
        listOf("chat_sheet_close", "chat_history", "chat_send", "chat_retry").forEach { tag ->
            val b = composeRule.onNodeWithTag(tag).getUnclippedBoundsInRoot()
            assertTrue(b.height >= 48.dp && b.width >= 48.dp, "$tag small at $label: $b")
            assertTrue(b.top >= window.top - 1.dp && b.bottom <= window.bottom + 1.dp, "$tag outside the chat at $label")
        }
        // The failure line sits beside Gửi lại and stays whole, not scrolled out of the story box.
        val box = composeRule.onNodeWithTag("chat_story_box").getUnclippedBoundsInRoot()
        val failed = composeRule.onNodeWithTag("chat_send_failed").getUnclippedBoundsInRoot()
        assertTrue(failed.top >= box.top - 1.dp && failed.bottom <= box.bottom + 1.dp, "failure line cut at $label: $failed in $box")
    }

    @Test
    fun failedReply_thenResend_staysOneTurn() {
        Locale.setDefault(Locale.forLanguageTag("vi-VN"))
        val history = MemoryChatHistoryStore()
        var calls = 0
        val gateway = object : CompanionChatGateway {
            override suspend fun reply(messages: List<ChatMessage>, context: CompanionContext): ChatResult {
                calls += 1
                return if (calls == 1) {
                    ChatResult.Failure("down")
                } else {
                    ChatResult.Success(ChatMessage("srv-1", "assistant", "đã nối lại", 3L))
                }
            }
        }
        val viewModel = ChatViewModel(
            history = history,
            contextLoader = ChatContextLoader { CompanionContext("Bạn", 15L, null, "Chưa có tóm tắt nhiệm vụ.") },
            gateway = gateway,
            speech = object : SpeechEngine {
                override suspend fun speak(text: String): SpeechResult = SpeechResult.Success
                override fun stop() = Unit
            },
            deleteRemote = { true },
            onlineAvailable = true,
            ids = { "user-1" },
            clock = { 1L },
        )
        composeRule.activity.setContent {
            val state by viewModel.state.collectAsState()
            AsaTheme {
                Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    ChatSheet(
                        state = state,
                        onDismiss = {},
                        onDraftChange = viewModel::onDraftChange,
                        onSend = viewModel::send,
                        onRetry = viewModel::retry,
                        onSpeak = {},
                        onStopSpeech = viewModel::stopSpeech,
                    )
                }
            }
        }
        composeRule.onNodeWithTag("chat_input").performTextInput("chào")
        composeRule.onNodeWithTag("chat_send").performClick()
        settle { viewModel.state.value.notice == ChatNotice.SEND_FAILED && viewModel.state.value.canRetry }
        composeRule.onNodeWithTag("chat_not_sent").assertExists()
        composeRule.onNodeWithTag("chat_input").performTextInput("câu sau")
        composeRule.onNodeWithTag("chat_retry").performClick()
        settle { viewModel.state.value.lines.any { it.content == "đã nối lại" } }
        assertEquals(2, calls)
        composeRule.onNodeWithTag("chat_story_line").assertTextContains("đã nối lại")
        assertEquals("câu sau", viewModel.state.value.draft)
        assertTrue(none("chat_retry"))
        assertEquals(listOf("user-1", "srv-1"), runBlocking { history.lines().map { it.id } })
    }

    private fun dispatchImeTo(view: android.view.View, imePx: Int) {
        val insets = android.view.WindowInsets.Builder()
            .setInsets(android.view.WindowInsets.Type.ime(), android.graphics.Insets.of(0, 0, 0, imePx))
            .setVisible(android.view.WindowInsets.Type.ime(), true)
            .build()
        composeRule.runOnUiThread { view.dispatchApplyWindowInsets(insets) }
    }

    private fun settle(ready: () -> Boolean) {
        val deadline = System.nanoTime() + 20_000_000_000L
        while (!ready() && System.nanoTime() < deadline) {
            ShadowLooper.idleMainLooper(50, java.util.concurrent.TimeUnit.MILLISECONDS)
            composeRule.waitForIdle()
        }
        assertTrue(ready())
    }
}
