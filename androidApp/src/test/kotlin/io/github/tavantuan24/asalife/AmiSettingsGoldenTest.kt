package io.github.tavantuan24.asalife

import android.graphics.BitmapFactory
import androidx.activity.compose.setContent
import androidx.compose.runtime.key
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performScrollTo
import com.github.takahirom.roborazzi.captureRoboImage
import io.github.tavantuan24.asalife.feature.settings.SettingsPage
import io.github.tavantuan24.asalife.app.theme.AsaV2Theme
import io.github.tavantuan24.asalife.feature.settings.AmiDownloadPhase
import io.github.tavantuan24.asalife.feature.settings.AmiFastPackUi
import io.github.tavantuan24.asalife.feature.settings.AmiPackProblem
import io.github.tavantuan24.asalife.feature.settings.AmiVoiceChoice
import io.github.tavantuan24.asalife.feature.settings.AmiVoiceUiState
import io.github.tavantuan24.asalife.feature.settings.SettingsScreen
import io.github.tavantuan24.asalife.fixtures.RenderHostApplication
import io.github.tavantuan24.asalife.fixtures.Wp3Compact
import io.github.tavantuan24.asalife.fixtures.Wp3Viewport
import io.github.tavantuan24.asalife.fixtures.Wp3Wide
import io.github.tavantuan24.asalife.fixtures.resetWp5Environment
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

/** The Giọng Asa block inside the Âm thanh group of Cài đặt V2. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], application = RenderHostApplication::class, qualifiers = "w360dp-h640dp-mdpi")
class AmiSettingsGoldenTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    @After
    fun reset() = resetWp5Environment()

    @Test
    fun amiSection_360And411_lightDark_100And200() {
        listOf(Wp3Compact, Wp3Wide).forEach { v ->
            listOf(false, true).forEach { dark ->
                listOf(1f, 2f).forEach { scale ->
                    shot(v, dark, scale, "idle", state(AmiDownloadPhase.IDLE), "settings_ami_download")
                    shot(v, dark, scale, "downloading", state(AmiDownloadPhase.DOWNLOADING, bytesDone = 210_000_000L), "settings_ami_pause")
                    if (scale >= 2f) {
                        shot(v, dark, scale, "failed", state(AmiDownloadPhase.FAILED, problem = AmiPackProblem.HTML_INTERSTITIAL), "settings_ami_download")
                    } else {
                        val ready = state(AmiDownloadPhase.READY, ready = true)
                            .copy(showQuality = true, fast = AmiFastPackUi(bytesTotal = 117_179_199L, approxMegabytes = 112))
                        shot(v, dark, scale, "ready", ready, "settings_ami_quality")
                    }
                }
            }
        }
    }

    private fun shot(v: Wp3Viewport, dark: Boolean, scale: Float, specimen: String, ami: AmiVoiceUiState, action: String) {
        Locale.setDefault(Locale.forLanguageTag("vi-VN"))
        val night = if (dark) "-night" else ""
        RuntimeEnvironment.setQualifiers("w${v.widthDp}dp-h${v.heightDp}dp$night-mdpi")
        RuntimeEnvironment.setFontScale(scale)
        composeRule.activity.setContent {
            key(v, dark, scale, specimen) {
                AsaV2Theme(darkTheme = dark) {
                    SettingsScreen(soundEnabled = true, onSoundChange = {}, onBack = {}, startPage = SettingsPage.VOICE, ami = ami)
                }
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("settings_ami_heading").performScrollTo()
        store(v, dark, scale, specimen, "top")
        composeRule.onNodeWithTag(action).performScrollTo()
        store(v, dark, scale, specimen, "action")
    }

    private fun store(v: Wp3Viewport, dark: Boolean, scale: Float, specimen: String, anchor: String) {
        val theme = if (dark) "dark" else "light"
        val fs = if (scale >= 1.5f) "200" else "100"
        val path = "src/test/screenshots/ami_${specimen}_${v.widthDp}x${v.heightDp}_${theme}_fs${fs}_$anchor.png"
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("settings_root").captureRoboImage(path)
        val bitmap = BitmapFactory.decodeFile(File(path).absolutePath)
        assertEquals(v.widthDp, bitmap.width)
    }

    private fun state(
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
