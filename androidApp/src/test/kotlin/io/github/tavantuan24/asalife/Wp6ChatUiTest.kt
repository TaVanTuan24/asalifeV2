package io.github.tavantuan24.asalife

import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeDown
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.height
import androidx.compose.ui.unit.width
import io.github.tavantuan24.asalife.app.theme.AsaTheme
import io.github.tavantuan24.asalife.data.remote.ChatContextLoader
import io.github.tavantuan24.asalife.domain.repository.CHAT_CONSENT_VERSION
import io.github.tavantuan24.asalife.domain.repository.ChatPreferences
import io.github.tavantuan24.asalife.domain.repository.MemoryChatHistoryStore
import io.github.tavantuan24.asalife.feature.chat.ChatMode
import io.github.tavantuan24.asalife.feature.chat.ChatNotice
import io.github.tavantuan24.asalife.feature.chat.ChatPanelState
import io.github.tavantuan24.asalife.feature.chat.ChatPreferencesStatus
import io.github.tavantuan24.asalife.feature.chat.ChatViewModel
import io.github.tavantuan24.asalife.feature.home.ChatSheet
import io.github.tavantuan24.asalife.platform.ChatMessage
import io.github.tavantuan24.asalife.platform.ChatResult
import io.github.tavantuan24.asalife.platform.CompanionChatGateway
import io.github.tavantuan24.asalife.platform.CompanionContext
import io.github.tavantuan24.asalife.platform.ScriptedCompanionChatGateway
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
        var dismiss = 0
        var online = 0
        var offline = 0
        var accept = 0
        var decline = 0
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
                    onAcceptPrivacy = {},
                    onDismissPrivacy = {},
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
        composeRule.onNodeWithText("Báo thức mới").assertIsDisplayed()
        composeRule.onNodeWithText("14:00 · Một lần · Uống thuốc").assertIsDisplayed()
        composeRule.onNodeWithTag("chat_action_save").performClick()
        composeRule.onNodeWithTag("chat_action_edit").performClick()
        composeRule.onNodeWithTag("chat_action_dismiss").performClick()
        assertEquals(listOf("save:a9", "edit:a9", "dismiss:a9"), taps)
        state = state.copy(actionStates = mapOf("a9" to io.github.tavantuan24.asalife.feature.chat.ChatActionState.SAVED))
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("chat_action_status").assertTextContains("Đã lưu", substring = true)
        assertEquals(0, composeRule.onAllNodes(hasTestTag("chat_action_save")).fetchSemanticsNodes().size)
        state = state.copy(actionStates = mapOf("a9" to io.github.tavantuan24.asalife.feature.chat.ChatActionState.DISMISSED))
        composeRule.waitForIdle()
        assertEquals(0, composeRule.onAllNodes(hasTestTag("chat_action_card")).fetchSemanticsNodes().size)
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
                    onAcceptPrivacy = {},
                    onDismissPrivacy = {},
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
                    onAcceptPrivacy = {},
                    onDismissPrivacy = {},
                    onSpeak = {},
                    onStopSpeech = {},
                )
            }
        }
        composeRule.onNodeWithText("Xoá khỏi lịch").assertIsDisplayed()
        composeRule.onNodeWithText("08:30–12:00 · T2 · Làm việc (Công việc)").assertIsDisplayed()
        composeRule.onNodeWithTag("chat_action_status").assertTextContains("không còn trong lịch", substring = true)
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
            onRetry = {},
            onAcceptPrivacy = { calls.accept += 1 },
            onDismissPrivacy = { calls.decline += 1 },
            onSpeak = {},
            onStopSpeech = { calls.stops += 1 },
            onRequestOnline = { calls.online += 1 },
            onUseOffline = { calls.offline += 1 },
        )
    }

    @Test
    fun header_showsModeAndClose() {
        val calls = show(ChatPanelState())
        composeRule.onNodeWithTag("chat_sheet_title").assertTextContains("Asa")
        composeRule.onNodeWithTag("chat_mode").assertTextContains("Ngoại tuyến · câu trả lời có sẵn trên máy")
        composeRule.onNodeWithTag("chat_sheet_close").performClick()
        assertEquals(1, calls.dismiss)
        show(ChatPanelState(onlineAvailable = true, mode = ChatMode.ONLINE, consentGiven = true))
        composeRule.onNodeWithTag("chat_mode").assertTextContains("Trực tuyến")
        composeRule.onNodeWithTag("chat_mode_switch").assertTextContains("Dùng ngoại tuyến")
    }

    @Test
    fun starters_fillComposerWithoutSending() {
        val calls = show(ChatPanelState())
        composeRule.onNodeWithText("Chào bạn, mình là Asa. Bạn muốn nói gì nào?").assertIsDisplayed()
        composeRule.onNodeWithTag("chat_starter_1").assertTextContains("Động viên mình một chút.").performClick()
        composeRule.waitForIdle()
        assertEquals(listOf("Động viên mình một chút."), calls.drafts)
        assertEquals(0, calls.sends)
        composeRule.onNodeWithTag("chat_input").assertTextContains("Động viên mình một chút.")
        composeRule.onNodeWithTag("chat_send").assertIsEnabled()
    }

    @Test
    fun composerEditableWhileWaiting_sendDisabled() {
        val calls = show(ChatPanelState(sending = true, draft = ""))
        composeRule.onNodeWithTag("chat_typing").assertTextContains("Asa đang trả lời…")
        composeRule.onNodeWithTag("chat_input").assertIsEnabled().performTextInput("câu tiếp")
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("chat_input").assertTextContains("câu tiếp")
        composeRule.onNodeWithTag("chat_send").assertIsNotEnabled().performClick()
        assertEquals(0, calls.sends)
    }

    @Test
    fun consent_onlyWhenChoosingOnline() {
        val calls = show(ChatPanelState(onlineAvailable = true, draft = "chào"))
        assertTrue(composeRule.onAllNodes(hasTestTag("chat_privacy_sheet")).fetchSemanticsNodes().isEmpty())
        composeRule.onNodeWithTag("chat_mode_switch").assertTextContains("Bật trò chuyện trực tuyến").performClick()
        assertEquals(1, calls.online)
        val prompted = show(ChatPanelState(onlineAvailable = true, draft = "chào", privacyPrompt = true, pendingSend = true))
        composeRule.onNodeWithText("Gửi tin nhắn trực tuyến?").assertIsDisplayed()
        composeRule.onNodeWithTag("chat_consent_scope").assertTextContains("mã cài đặt", substring = true)
        composeRule.onNodeWithTag("chat_privacy_accept").assertTextContains("Đồng ý và gửi")
        composeRule.onNodeWithTag("chat_privacy_later").assertTextContains("Dùng ngoại tuyến").performClick()
        assertEquals(1, prompted.decline)
        assertEquals(0, prompted.accept)
        show(ChatPanelState(onlineAvailable = true, privacyPrompt = true, pendingSend = false))
        composeRule.onNodeWithTag("chat_privacy_accept").assertTextContains("Đồng ý")
    }

    @Test
    fun offlineBuild_hasNoOnlineControls() {
        show(ChatPanelState(onlineAvailable = false, draft = "chào"))
        assertTrue(composeRule.onAllNodes(hasTestTag("chat_mode_switch")).fetchSemanticsNodes().isEmpty())
        assertTrue(composeRule.onAllNodes(hasText("Bật trò chuyện trực tuyến")).fetchSemanticsNodes().isEmpty())
        assertTrue(composeRule.onAllNodes(hasTestTag("chat_privacy_sheet")).fetchSemanticsNodes().isEmpty())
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
        composeRule.onNodeWithTag("chat_sheet_close").performClick()
        composeRule.waitForIdle()
        assertTrue(stops >= 1)
        assertTrue(composeRule.onAllNodes(hasTestTag("chat_sheet")).fetchSemanticsNodes().isEmpty())
        composeRule.onNodeWithTag("home_chat").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("chat_input").assertTextContains("nháp còn đó")
    }

    @Test
    fun actions_at360And411_200_areReachable() {
        listOf("w360dp-h640dp-mdpi", "w411dp-h891dp-mdpi").forEach { qualifiers ->
            RuntimeEnvironment.setQualifiers(qualifiers)
            RuntimeEnvironment.setFontScale(2f)
            show(ChatPanelState(onlineAvailable = true, draft = "chào"))
            val window = composeRule.onNodeWithTag("chat_sheet").getUnclippedBoundsInRoot()
            listOf("chat_sheet_close", "chat_send", "chat_mode_switch", "chat_starter_0").forEach { tag ->
                val b = composeRule.onNodeWithTag(tag).getUnclippedBoundsInRoot()
                assertTrue(b.height >= 48.dp && b.width >= 48.dp, "$tag small at $qualifiers")
                assertTrue(b.top >= window.top - 1.dp && b.bottom <= window.bottom + 1.dp, "$tag outside the sheet at $qualifiers")
            }
        }
    }

    @Test
    fun preferenceError_keepsRetryAndSendReachable() {
        val viewports = listOf(
            "w360dp-h640dp-mdpi",
            "w360dp-h640dp-night-mdpi",
            "w411dp-h891dp-mdpi",
            "w411dp-h891dp-night-mdpi",
        )
        viewports.forEach { qualifiers ->
            RuntimeEnvironment.setQualifiers(qualifiers)
            RuntimeEnvironment.setFontScale(2f)
            show(
                ChatPanelState(
                    onlineAvailable = true,
                    preferencesStatus = if (qualifiers.contains("411")) {
                        ChatPreferencesStatus.LOAD_FAILED
                    } else {
                        ChatPreferencesStatus.UNSAVED
                    },
                    draft = "xin chào bạn",
                    lines = listOf(ChatMessage("u1", "user", "đã gửi một câu khá dài để kiểm tra xuống dòng", 1L)),
                ),
            )
            assertPreferenceActionsInside(qualifiers)
        }
        RuntimeEnvironment.setQualifiers("w360dp-h640dp-mdpi")
        RuntimeEnvironment.setFontScale(2f)
        show(
            ChatPanelState(
                onlineAvailable = true,
                preferencesStatus = ChatPreferencesStatus.UNSAVED,
                draft = "xin chào bạn",
                lines = listOf(ChatMessage("u1", "user", "đã gửi", 1L)),
            ),
        )
        dispatchImeTo(composeRule.activity.window.decorView, 240)
        composeRule.waitForIdle()
        assertPreferenceActionsInside("360 compact ime")
        RuntimeEnvironment.setQualifiers("w411dp-h891dp-night-mdpi")
        RuntimeEnvironment.setFontScale(2f)
        show(
            ChatPanelState(
                onlineAvailable = true,
                preferencesStatus = ChatPreferencesStatus.LOAD_FAILED,
                draft = "xin chào bạn",
                lines = listOf(ChatMessage("u1", "user", "đã gửi", 1L)),
            ),
        )
        dispatchImeTo(composeRule.activity.window.decorView, 320)
        composeRule.waitForIdle()
        assertPreferenceActionsInside("411 dark ime")
        // Tall enough, and below the large-text threshold, so the sheet stays at its compact fraction.
        listOf("w411dp-h891dp-mdpi", "w411dp-h891dp-night-mdpi").forEach { qualifiers ->
            RuntimeEnvironment.setQualifiers(qualifiers)
            RuntimeEnvironment.setFontScale(1f)
            show(
                ChatPanelState(
                    onlineAvailable = true,
                    preferencesStatus = if (qualifiers.contains("night")) {
                        ChatPreferencesStatus.LOAD_FAILED
                    } else {
                        ChatPreferencesStatus.UNSAVED
                    },
                    draft = "xin chào bạn",
                    lines = listOf(ChatMessage("u1", "user", "đã gửi một câu khá dài để kiểm tra xuống dòng", 1L)),
                ),
            )
            assertPreferenceActionsInside("compact $qualifiers")
        }
    }

    private fun assertPreferenceActionsInside(label: String) {
        val sheet = composeRule.onNodeWithTag("chat_sheet").getUnclippedBoundsInRoot()
        val error = composeRule.onNodeWithTag("chat_prefs_error").getUnclippedBoundsInRoot()
        assertTrue(error.left >= sheet.left - 1.dp && error.right <= sheet.right + 1.dp, "error text overflows at $label")
        assertTrue(error.top >= sheet.top - 1.dp && error.bottom <= sheet.bottom + 1.dp, "error text clipped at $label")
        assertTrue(error.width > 0.dp && error.height > 0.dp, "error text has no bounds at $label")
        listOf("chat_prefs_retry", "chat_send").forEach { tag ->
            val bounds = composeRule.onNodeWithTag(tag).getUnclippedBoundsInRoot()
            assertTrue(bounds.height >= 48.dp && bounds.width >= 48.dp, "$tag small at $label")
            assertTrue(
                bounds.top >= sheet.top - 1.dp && bounds.bottom <= sheet.bottom + 1.dp,
                "$tag outside the sheet at $label",
            )
        }
    }

    @Test
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun imeShowHide_restoresNaturalHeaderAndLazyTranscript() {
        val lines = (1..6).map { ChatMessage("m$it", if (it % 2 == 1) "user" else "assistant", "Tin $it", it.toLong()) }
        // Portrait 360dp at 200%, and a short landscape window at 100% (rotation-equivalent). At 411x891 the
        // natural layout already fits above the keyboard, so there is nothing to restore there.
        listOf(
            Triple("w360dp-h640dp-mdpi", 2f, 240),
            Triple("w720dp-h400dp-land-mdpi", 1f, 260),
        ).forEach { (qualifiers, scale, imePx) ->
            RuntimeEnvironment.setQualifiers(qualifiers)
            RuntimeEnvironment.setFontScale(scale)
            val calls = show(crampedFixture(lines, "Nháp còn đó"))
            assertNaturalLayout("$qualifiers before ime")
            dispatchImeTo(composeRule.activity.window.decorView, imePx)
            composeRule.waitForIdle()
            assertCompactLayout("$qualifiers ime shown")
            hideIme(composeRule.activity.window.decorView)
            composeRule.waitForIdle()
            assertNaturalLayout("$qualifiers ime hidden")
            composeRule.onNodeWithTag("chat_input").assertTextContains("Nháp còn đó", substring = true)
            composeRule.onNodeWithTag("chat_sheet_close").assertIsDisplayed()
            assertEquals(0, calls.dismiss, qualifiers)
            assertEquals(0, calls.sends, qualifiers)
        }
    }

    @Test
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun imeShowHide_keepsTranscriptPositionAndNextDraft() {
        RuntimeEnvironment.setQualifiers("w360dp-h640dp-mdpi")
        RuntimeEnvironment.setFontScale(2f)
        val lines = (1..30).map { ChatMessage("m$it", if (it % 2 == 1) "user" else "assistant", "Tin số $it", it.toLong()) }
        val calls = show(crampedFixture(lines, ""))
        assertNaturalLayout("before ime")
        composeRule.onNodeWithTag("chat_transcript").performScrollToIndex(20)
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Tin số 21").assertIsDisplayed()
        composeRule.onNodeWithTag("chat_input").performTextInput("câu tiếp theo\nvà dòng hai")
        dispatchImeTo(composeRule.activity.window.decorView, 240)
        composeRule.waitForIdle()
        assertCompactLayout("ime shown")
        hideIme(composeRule.activity.window.decorView)
        composeRule.waitForIdle()
        assertNaturalLayout("ime hidden")
        // Back on the lazy list at the same place, with the unsent next draft intact.
        composeRule.onNodeWithText("Tin số 21").assertIsDisplayed()
        composeRule.onNodeWithTag("chat_input").assertTextContains("câu tiếp theo", substring = true)
        assertEquals(0, calls.sends)
        assertEquals(0, calls.dismiss)
    }

    /** A failed online turn: notice, Retry and a two-line draft make the footer tall enough to compact above the IME. */
    private fun crampedFixture(lines: List<ChatMessage>, draft: String) = ChatPanelState(
        onlineAvailable = true,
        mode = ChatMode.ONLINE,
        consentGiven = true,
        canRetry = true,
        notice = ChatNotice.SEND_FAILED,
        draft = if (draft.isEmpty()) "" else draft + "\n" + "Dòng thứ hai của nháp.",
        lines = lines,
    )

    /** Natural layout: drag handle above the title, lazy transcript. */
    private fun assertNaturalLayout(label: String) {
        val transcript = composeRule.onNodeWithTag("chat_transcript").fetchSemanticsNode()
        assertTrue(transcript.config.contains(SemanticsProperties.CollectionInfo), "lazy transcript at $label")
        val handle = composeRule.onNodeWithTag("chat_sheet_handle").getUnclippedBoundsInRoot()
        val title = composeRule.onNodeWithTag("chat_sheet_title").getUnclippedBoundsInRoot()
        assertTrue(handle.bottom <= title.top + 1.dp, "separate handle row at $label")
    }

    /** Compact layout: the title row is the drag handle and the transcript scrolls with the notice. */
    private fun assertCompactLayout(label: String) {
        val transcript = composeRule.onNodeWithTag("chat_transcript").fetchSemanticsNode()
        assertTrue(!transcript.config.contains(SemanticsProperties.CollectionInfo), "eager transcript at $label")
        val handle = composeRule.onNodeWithTag("chat_sheet_handle").getUnclippedBoundsInRoot()
        val title = composeRule.onNodeWithTag("chat_sheet_title").getUnclippedBoundsInRoot()
        assertTrue(title.top >= handle.top - 1.dp && title.bottom <= handle.bottom + 1.dp, "title inside handle at $label")
    }

    private fun hideIme(view: android.view.View) {
        val insets = android.view.WindowInsets.Builder()
            .setInsets(android.view.WindowInsets.Type.ime(), android.graphics.Insets.NONE)
            .setVisible(android.view.WindowInsets.Type.ime(), false)
            .build()
        composeRule.runOnUiThread {
            view.dispatchApplyWindowInsets(insets)
        }
    }

    private fun dispatchImeTo(view: android.view.View, imePx: Int) {
        val insets = android.view.WindowInsets.Builder()
            .setInsets(
                android.view.WindowInsets.Type.ime(),
                android.graphics.Insets.of(0, 0, 0, imePx),
            )
            .setVisible(android.view.WindowInsets.Type.ime(), true)
            .build()
        composeRule.runOnUiThread {
            view.dispatchApplyWindowInsets(insets)
        }
    }

    @Test
    fun onlineFallback_retryAndSendStayInside() {
        val state = ChatPanelState(
            lines = listOf(
                ChatMessage("u1", "user", "Hôm nay mình hơi mệt.", 1L),
                ChatMessage("a1", "assistant", "Mình hiểu mà. Nghỉ một chút rồi làm tiếp từng việc nhỏ nhé.", 2L),
            ),
            onlineAvailable = true,
            mode = ChatMode.ONLINE,
            consentGiven = true,
            notice = ChatNotice.OFFLINE,
            canRetry = true,
            draft = "câu sau",
        )
        listOf(
            "w360dp-h640dp-mdpi",
            "w360dp-h640dp-night-mdpi",
            "w411dp-h891dp-mdpi",
            "w411dp-h891dp-night-mdpi",
        ).forEach { qualifiers ->
            RuntimeEnvironment.setQualifiers(qualifiers)
            RuntimeEnvironment.setFontScale(2f)
            show(state)
            assertRetryAndSendInside(qualifiers)
        }
        RuntimeEnvironment.setQualifiers("w360dp-h640dp-mdpi")
        RuntimeEnvironment.setFontScale(2f)
        show(state)
        dispatchImeTo(composeRule.activity.window.decorView, 240)
        composeRule.waitForIdle()
        assertRetryAndSendInside("360 ime")
        RuntimeEnvironment.setQualifiers("w411dp-h891dp-night-mdpi")
        RuntimeEnvironment.setFontScale(2f)
        show(state)
        dispatchImeTo(composeRule.activity.window.decorView, 320)
        composeRule.waitForIdle()
        assertRetryAndSendInside("411 dark ime")
    }

    @Test
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun compactAndExpanded_actionsStayAboveIme_at200Percent() {
        val draft = "Một dòng nháp khá dài để xuống dòng." + "\n" + "Dòng thứ hai vẫn phải nằm trên bàn phím."
        val offline = ChatPanelState(onlineAvailable = false, draft = draft)
        // A send in progress clears retry and the failure notice. Those are separate states.
        val waiting = ChatPanelState(
            onlineAvailable = true,
            mode = ChatMode.ONLINE,
            consentGiven = true,
            sending = true,
            draft = draft,
            lines = listOf(ChatMessage("u1", "user", "da gui", 1L)),
        )
        val failed = ChatPanelState(
            onlineAvailable = true,
            mode = ChatMode.ONLINE,
            consentGiven = true,
            sending = false,
            canRetry = true,
            notice = ChatNotice.SEND_FAILED,
            draft = draft,
            lines = listOf(ChatMessage("u1", "user", "da gui", 1L)),
        )
        class Fixture(val name: String, val state: ChatPanelState, val retry: Boolean, val sendEnabled: Boolean)
        val fixtures = listOf(
            Fixture("offline", offline, retry = false, sendEnabled = true),
            Fixture("waiting", waiting, retry = false, sendEnabled = false),
            Fixture("failed", failed, retry = true, sendEnabled = true),
        )
        listOf("w360dp-h640dp-mdpi" to 240, "w411dp-h891dp-mdpi" to 280).forEach { (qualifiers, imePx) ->
            fixtures.forEach { fixture ->
                RuntimeEnvironment.setQualifiers(qualifiers)
                RuntimeEnvironment.setFontScale(2f)
                show(fixture.state)
                dispatchImeTo(composeRule.activity.window.decorView, imePx)
                composeRule.waitForIdle()
                val where = fixture.name + " " + qualifiers + " expanded"
                composeRule.onNodeWithTag("chat_sheet_handle")
                    .assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "Đang mở rộng"))
                assertChatActionsAboveIme(
                    where,
                    imePx,
                    online = fixture.state.onlineAvailable,
                    retry = fixture.retry,
                    sendEnabled = fixture.sendEnabled,
                )
                composeRule.onNodeWithTag("chat_input").assertTextContains("Dòng thứ hai", substring = true)
                if (fixture.retry) {
                    if (qualifiers.startsWith("w411")) {
                        composeRule.wp4LabelFits("chat_notice")
                    } else {
                        // Known issue: at 360dp, 200% and an open keyboard the cramped body is shorter than one
                        // line, so the notice is only reachable by scrolling it (docs/KNOWN_ISSUES.md).
                        assertTrue(
                            composeRule.onAllNodes(
                                hasTestTag("chat_notice") and androidx.compose.ui.test.hasAnyAncestor(
                                    SemanticsMatcher.keyIsDefined(SemanticsProperties.VerticalScrollAxisRange),
                                ),
                            ).fetchSemanticsNodes().size == 1,
                            "notice reachable in the scrolling body at " + where,
                        )
                    }
                }
                collapseChatSheet()
                composeRule.onNodeWithTag("chat_sheet_handle")
                    .assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "Đang thu gọn"))
                assertChatActionsAboveIme(
                    fixture.name + " " + qualifiers + " compact",
                    imePx,
                    online = fixture.state.onlineAvailable,
                    retry = fixture.retry,
                    sendEnabled = fixture.sendEnabled,
                )
                composeRule.onNodeWithTag("chat_input").assertTextContains("Dòng thứ hai", substring = true)
            }
        }
    }

    private fun assertChatActionsAboveIme(
        label: String,
        imePx: Int,
        online: Boolean,
        retry: Boolean,
        sendEnabled: Boolean,
    ) {
        val tags = mutableListOf("chat_send", "chat_input", "chat_sheet_close")
        if (online) tags += "chat_mode_switch"
        if (retry) tags += "chat_retry"
        val sheet = composeRule.onNodeWithTag("chat_sheet").getUnclippedBoundsInRoot()
        tags.forEach { tag ->
            val full = composeRule.onNodeWithTag(tag).getUnclippedBoundsInRoot()
            val visible = composeRule.onNodeWithTag(tag).getBoundsInRoot()
            assertTrue(full.height >= 48.dp && full.width >= 48.dp, tag + " small at " + label)
            assertTrue(full.top >= sheet.top - 1.dp && full.bottom <= sheet.bottom + 1.dp, tag + " outside the sheet at " + label)
            assertTrue(visible.height + 1.dp >= full.height && visible.width + 1.dp >= full.width, tag + " clipped at " + label)
            composeRule.wp4AboveIme(tag, imePx)
            composeRule.wp4LabelFits(tag)
        }
        val separated = mutableListOf("chat_sheet_close", "chat_send")
        if (online) separated += "chat_mode_switch"
        if (retry) separated += "chat_retry"
        composeRule.wp4NoOverlap(separated)
        val send = composeRule.onNodeWithTag("chat_send")
        if (sendEnabled) send.assertIsEnabled() else send.assertIsNotEnabled()
        if (retry) {
            composeRule.onNodeWithTag("chat_retry").assertIsEnabled()
        } else {
            assertTrue(
                composeRule.onAllNodes(hasTestTag("chat_retry")).fetchSemanticsNodes().isEmpty(),
                "retry shown at " + label,
            )
        }
    }

    private fun collapseChatSheet() {
        composeRule.onNodeWithTag("chat_sheet_handle").performTouchInput {
            swipeDown(startY = centerY, endY = centerY + 420f, durationMillis = 300)
        }
        composeRule.mainClock.advanceTimeBy(400)
        composeRule.waitForIdle()
    }

    private fun assertRetryAndSendInside(label: String) {
        val sheet = composeRule.onNodeWithTag("chat_sheet").getUnclippedBoundsInRoot()
        composeRule.onNodeWithTag("chat_retry").assertTextContains("Thử lại")
        composeRule.onNodeWithTag("chat_send").assert(hasContentDescription("Gửi"))
        listOf("chat_retry", "chat_send").forEach { tag ->
            val bounds = composeRule.onNodeWithTag(tag).getUnclippedBoundsInRoot()
            assertTrue(bounds.height >= 48.dp && bounds.width >= 48.dp, "$tag small at $label: $bounds")
            assertTrue(
                bounds.left >= sheet.left - 1.dp && bounds.right <= sheet.right + 1.dp,
                "$tag overflows at $label: $bounds sheet $sheet",
            )
            assertTrue(
                bounds.top >= sheet.top - 1.dp && bounds.bottom <= sheet.bottom + 1.dp,
                "$tag outside the sheet at $label: $bounds sheet $sheet",
            )
        }
    }

    @Test
    fun onlineFallback_showsWorkingRetry() {
        Locale.setDefault(Locale.forLanguageTag("vi-VN"))
        val history = MemoryChatHistoryStore()
        runBlocking {
            history.setChatPreferences(ChatPreferences(online = true, consentVersion = CHAT_CONSENT_VERSION))
        }
        var calls = 0
        val scripted = ScriptedCompanionChatGateway(ids = { "fb-1" }, clock = { 2L })
        val gateway = object : CompanionChatGateway {
            override suspend fun reply(messages: List<ChatMessage>, context: CompanionContext): ChatResult {
                calls += 1
                return if (calls == 1) {
                    val local = scripted.reply(messages, context) as ChatResult.Success
                    ChatResult.OfflineFallback(local.message)
                } else {
                    ChatResult.Success(ChatMessage("srv-1", "assistant", "đã nối lại", 3L))
                }
            }
        }
        val viewModel = ChatViewModel(
            history = history,
            contextLoader = ChatContextLoader {
                CompanionContext("Bạn", 15L, null, "Chưa có tóm tắt nhiệm vụ.")
            },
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
                        onAcceptPrivacy = {},
                        onDismissPrivacy = {},
                        onSpeak = {},
                        onStopSpeech = viewModel::stopSpeech,
                        onRequestOnline = {},
                        onUseOffline = viewModel::useOffline,
                    )
                }
            }
        }
        settle { viewModel.state.value.mode == ChatMode.ONLINE && viewModel.state.value.preferencesStatus == ChatPreferencesStatus.SAVED }
        composeRule.onNodeWithTag("chat_input").performTextInput("chào")
        composeRule.onNodeWithTag("chat_send").performClick()
        settle { viewModel.state.value.notice == ChatNotice.OFFLINE && viewModel.state.value.canRetry }
        composeRule.onNodeWithTag("chat_notice").assertTextContains("Bạn có thể thử lại", substring = true)
        composeRule.onNodeWithTag("chat_retry").assertTextContains("Thử lại", substring = true)
        composeRule.onNodeWithTag("chat_input").performTextInput("câu sau")
        composeRule.onNodeWithTag("chat_retry").performClick()
        settle { viewModel.state.value.lines.any { it.content == "đã nối lại" } }
        assertEquals(2, calls)
        assertEquals(listOf("user-1"), viewModel.state.value.lines.filter { it.role == "user" }.map { it.id })
        assertEquals(listOf("đã nối lại"), viewModel.state.value.lines.filter { it.role == "assistant" }.map { it.content })
        assertEquals("câu sau", viewModel.state.value.draft)
        composeRule.onNodeWithTag("chat_input").assertTextContains("câu sau")
        assertTrue(composeRule.onAllNodes(hasTestTag("chat_retry")).fetchSemanticsNodes().isEmpty())
        assertEquals(listOf("user-1", "srv-1"), runBlocking { history.lines().map { it.id } })
    }

    private fun settle(ready: () -> Boolean) {
        val deadline = System.nanoTime() + 5_000_000_000L
        while (!ready() && System.nanoTime() < deadline) {
            ShadowLooper.idleMainLooper(50, java.util.concurrent.TimeUnit.MILLISECONDS)
            composeRule.waitForIdle()
        }
        assertTrue(ready())
    }
}
