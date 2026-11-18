package io.github.tavantuan24.asalife

import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.height
import androidx.compose.ui.unit.width
import io.github.tavantuan24.asalife.app.theme.AsaTheme
import io.github.tavantuan24.asalife.feature.chat.ChatMode
import io.github.tavantuan24.asalife.feature.chat.ChatPanelState
import io.github.tavantuan24.asalife.feature.chat.ChatPreferencesStatus
import io.github.tavantuan24.asalife.feature.home.ChatSheet
import io.github.tavantuan24.asalife.platform.ChatMessage
import io.github.tavantuan24.asalife.fixtures.RenderHostApplication
import io.github.tavantuan24.asalife.fixtures.resetWp5Environment
import java.util.Locale
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import org.junit.After
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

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
                        onOpenAlarms = {},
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
}
