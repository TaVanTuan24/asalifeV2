package io.github.tavantuan24.asalife

import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollTo
import io.github.tavantuan24.asalife.app.theme.AsaTheme
import io.github.tavantuan24.asalife.feature.settings.AmiDownloadPhase
import io.github.tavantuan24.asalife.feature.settings.AmiPackProblem
import io.github.tavantuan24.asalife.feature.settings.AmiVoiceChoice
import io.github.tavantuan24.asalife.feature.settings.AmiVoiceUiState
import io.github.tavantuan24.asalife.feature.settings.SettingsScreen
import io.github.tavantuan24.asalife.fixtures.RenderHostApplication
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Settings is composed under the app's legacy [AsaTheme]. The Ami block must
 * still render after a pack download, when status messages are on screen.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], application = RenderHostApplication::class, qualifiers = "w411dp-h1400dp-xxhdpi")
class AmiVoiceSettingsThemeTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    @Test
    fun settingsAmiSection_rendersEveryPackStateUnderTheAppTheme() {
        val cases = listOf(
            amiState(AmiDownloadPhase.IDLE) to "Tải xuống",
            amiState(AmiDownloadPhase.DOWNLOADING, bytesDone = 20_000_000L) to "Tạm dừng",
            amiState(AmiDownloadPhase.PAUSED, bytesDone = 40_000_000L) to "Tiếp tục",
            amiState(AmiDownloadPhase.VERIFYING, bytesDone = 520_663_442L) to "Đang kiểm tra gói…",
            amiState(AmiDownloadPhase.READY, ready = true) to "Đã tải và xác minh",
            amiState(AmiDownloadPhase.FAILED, problem = AmiPackProblem.HTML_INTERSTITIAL) to
                "Google Drive trả về trang xác nhận thay vì file. Hãy kiểm tra quyền chia sẻ rồi thử lại.",
            amiState(AmiDownloadPhase.FAILED, problem = AmiPackProblem.CORRUPT) to
                "Gói trên máy không đủ file. Asa dùng giọng hệ thống. Hãy xóa và tải lại.",
        )
        for (dark in listOf(false, true)) {
            for ((state, visible) in cases) {
                composeRule.activity.setContent {
                    AsaTheme(darkTheme = dark) {
                        Surface(Modifier.fillMaxSize()) {
                            SettingsScreen(
                                soundEnabled = true,
                                onSoundChange = {},
                                onBack = {},
                                ami = state,
                            )
                        }
                    }
                }
                composeRule.waitForIdle()
                composeRule.onNodeWithText("Giọng Ami (offline)").performScrollTo().assertIsDisplayed()
                composeRule.onNodeWithText(visible).performScrollTo().assertIsDisplayed()
            }
        }
    }

    private fun amiState(
        phase: AmiDownloadPhase,
        ready: Boolean = false,
        problem: AmiPackProblem? = null,
        bytesDone: Long = 0L,
    ) = AmiVoiceUiState(
        packBytes = 520_663_442L,
        approxMegabytes = 497,
        packReady = ready,
        voice = if (ready) AmiVoiceChoice.AMI else AmiVoiceChoice.SYSTEM,
        effectiveVoice = if (ready) AmiVoiceChoice.AMI else AmiVoiceChoice.SYSTEM,
        wifiOnly = true,
        phase = phase,
        bytesDone = bytesDone,
        bytesTotal = 520_663_442L,
        freeBytes = 2_000_000_000L,
        problem = problem,
        showSourceField = false,
        sourceTemplate = "",
    )
}
