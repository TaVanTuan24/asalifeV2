package io.github.tavantuan24.asalife

import android.graphics.BitmapFactory
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.key
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performScrollTo
import com.github.takahirom.roborazzi.captureRoboImage
import io.github.tavantuan24.asalife.app.theme.AsaTheme
import io.github.tavantuan24.asalife.app.theme.AsaThemeChoice
import io.github.tavantuan24.asalife.app.theme.AsaV2Theme
import io.github.tavantuan24.asalife.feature.chat.ChatMode
import io.github.tavantuan24.asalife.feature.chat.ChatNotice
import io.github.tavantuan24.asalife.feature.chat.ChatPanelState
import io.github.tavantuan24.asalife.feature.home.ChatSheet
import io.github.tavantuan24.asalife.feature.settings.SettingsChatState
import io.github.tavantuan24.asalife.feature.settings.SettingsScreen
import io.github.tavantuan24.asalife.fixtures.RenderHostApplication
import io.github.tavantuan24.asalife.fixtures.Wp3Compact
import io.github.tavantuan24.asalife.fixtures.Wp3Viewport
import io.github.tavantuan24.asalife.fixtures.Wp3Wide
import io.github.tavantuan24.asalife.fixtures.resetWp5Environment
import io.github.tavantuan24.asalife.platform.CharacterRenderMode
import io.github.tavantuan24.asalife.platform.ChatMessage
import java.io.File
import java.util.Locale
import kotlin.test.assertEquals
import org.junit.After
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], application = RenderHostApplication::class, qualifiers = "w360dp-h640dp-mdpi")
class Wp6GoldenTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    @After
    fun reset() = resetWp5Environment()

    private fun matrix(block: (Wp3Viewport, Boolean, Float) -> Unit) {
        listOf(Wp3Compact, Wp3Wide).forEach { v ->
            listOf(false, true).forEach { d -> listOf(1f, 2f).forEach { s -> block(v, d, s) } }
        }
    }

    private fun environment(v: Wp3Viewport, dark: Boolean, scale: Float) {
        Locale.setDefault(Locale.forLanguageTag("vi-VN"))
        val night = if (dark) "-night" else ""
        RuntimeEnvironment.setQualifiers("w${v.widthDp}dp-h${v.heightDp}dp$night-mdpi")
        RuntimeEnvironment.setFontScale(scale)
    }

    private fun store(tag: String, v: Wp3Viewport, dark: Boolean, scale: Float, specimen: String, anchor: String) {
        val theme = if (dark) "dark" else "light"
        val fs = if (scale >= 1.5f) "200" else "100"
        val path = "src/test/screenshots/wp6_${specimen}_${v.widthDp}x${v.heightDp}_${theme}_fs${fs}_$anchor.png"
        composeRule.waitForIdle()
        composeRule.onNodeWithTag(tag).captureRoboImage(path)
        val bitmap = BitmapFactory.decodeFile(File(path).absolutePath)
        assertEquals(true, bitmap.width > 0 && bitmap.height > 0)
    }

    private fun chat(v: Wp3Viewport, dark: Boolean, scale: Float, specimen: String, state: ChatPanelState, tag: String = "chat_sheet_root") {
        environment(v, dark, scale)
        composeRule.activity.setContent {
            key(v, dark, scale, specimen) {
                AsaTheme(darkTheme = dark) {
                    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                        ChatSheet(state, {}, {}, {}, {}, {}, {}, {}, {})
                    }
                }
            }
        }
        store(tag, v, dark, scale, specimen, "top")
    }

    private val lines = listOf(
        ChatMessage("u1", "user", "Hôm nay mình hơi mệt.", 1L),
        ChatMessage("a1", "assistant", "Mình hiểu mà. Nghỉ một chút rồi làm tiếp từng việc nhỏ nhé.", 2L),
    )

    @Test
    fun chatStates_360And411_lightDark_100And200() = matrix { v, d, s ->
        chat(v, d, s, "chat_empty", ChatPanelState())
        chat(v, d, s, "chat_waiting", ChatPanelState(lines = lines.take(1), sending = true, draft = "câu tiếp"))
        chat(
            v, d, s, "chat_online_fallback",
            ChatPanelState(
                lines = lines,
                onlineAvailable = true,
                mode = ChatMode.ONLINE,
                consentGiven = true,
                notice = ChatNotice.OFFLINE,
                canRetry = true,
            ),
        )
        chat(v, d, s, "chat_error", ChatPanelState(lines = lines.take(1), notice = ChatNotice.SEND_FAILED, canRetry = true))
        chat(
            v, d, s, "chat_action_card",
            ChatPanelState(
                lines = listOf(
                    ChatMessage("u2", "user", "Nhắc mình uống thuốc lúc 2h chiều nha", 1L),
                    ChatMessage(
                        "a2", "assistant", "Ok nè, Asa đặt giúp bạn nha!", 2L,
                        action = io.github.tavantuan24.asalife.domain.chat.ChatAlarmAction.Create("Uống thuốc", 14, 0, 0),
                    ),
                ),
                onlineAvailable = true,
                mode = ChatMode.ONLINE,
                consentGiven = true,
            ),
        )
        chat(
            v, d, s, "chat_memory_note",
            ChatPanelState(
                lines = listOf(
                    ChatMessage("u3", "user", "Từ giờ gọi mình là anh Tuấn nha", 1L),
                    ChatMessage("a3", "assistant", "Dạ, em nhớ rồi nha anh Tuấn!", 2L),
                ),
                onlineAvailable = true,
                mode = ChatMode.ONLINE,
                consentGiven = true,
                memoryNotes = mapOf(
                    "a3" to listOf(
                        io.github.tavantuan24.asalife.feature.chat.ChatMemoryNoteUi(
                            io.github.tavantuan24.asalife.domain.chat.ChatMemoryNote.Saved(
                                "mem-1", io.github.tavantuan24.asalife.domain.chat.ChatMemoryKind.CALL_USER, "anh Tuấn",
                            ),
                        ),
                    ),
                ),
            ),
        )
        chat(
            v, d, s, "chat_consent",
            ChatPanelState(onlineAvailable = true, draft = "chào", privacyPrompt = true, pendingSend = true),
            tag = "chat_privacy_sheet",
        )
    }

    @Test
    fun settingsGroups_360And411_lightDark_100And200() = matrix { v, d, s ->
        environment(v, d, s)
        composeRule.activity.setContent {
            key(v, d, s) {
                AsaV2Theme(darkTheme = d) {
                    SettingsScreen(
                        soundEnabled = true,
                        onSoundChange = {},
                        onBack = {},
                        characterRenderMode = CharacterRenderMode.LIVE2D,
                        live2dAvailable = true,
                        chat = SettingsChatState(
                            autoRead = false,
                            onlineAvailable = false,
                            mode = ChatMode.OFFLINE,
                            shareProfile = false,
                            consentGiven = false,
                            deleteOutcome = io.github.tavantuan24.asalife.feature.chat.ChatDeleteOutcome.LOCAL_ONLY,
                        ),
                        showProfile = true,
                        displayName = "Lan",
                        nudgesEnabled = false,
                        themeChoice = AsaThemeChoice.SYSTEM,
                        appVersion = "0.1.0",
                    )
                }
            }
        }
        store("settings_root", v, d, s, "settings", "top")
        composeRule.onNodeWithTag("settings_chat_notice").performScrollTo()
        store("settings_root", v, d, s, "settings", "data")
    }
}
