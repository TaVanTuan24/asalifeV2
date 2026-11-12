package io.github.tavantuan24.asalife

import android.graphics.BitmapFactory
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.dp
import com.github.takahirom.roborazzi.captureRoboImage
import io.github.tavantuan24.asalife.app.theme.AsaV2Theme
import io.github.tavantuan24.asalife.domain.overlay.BubbleEdge
import io.github.tavantuan24.asalife.domain.overlay.BubbleSize
import io.github.tavantuan24.asalife.feature.home.DialogueLineId
import io.github.tavantuan24.asalife.feature.overlay.FloatingAsaBubble
import io.github.tavantuan24.asalife.feature.overlay.FloatingAsaSettingsSection
import io.github.tavantuan24.asalife.feature.overlay.FloatingAsaUiState
import io.github.tavantuan24.asalife.feature.overlay.OverlayConsentScreen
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

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], application = RenderHostApplication::class, qualifiers = "w360dp-h640dp-mdpi")
class Wp7GoldenTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    @After
    fun reset() = resetWp5Environment()

    private fun matrix(block: (Wp3Viewport, Boolean, Float) -> Unit) {
        listOf(Wp3Compact, Wp3Wide).forEach { v ->
            listOf(false, true).forEach { d -> listOf(1f, 2f).forEach { s -> block(v, d, s) } }
        }
    }

    private fun render(v: Wp3Viewport, dark: Boolean, scale: Float, specimen: String, tag: String, content: @Composable () -> Unit) {
        Locale.setDefault(Locale.forLanguageTag("vi-VN"))
        RuntimeEnvironment.setQualifiers("w${v.widthDp}dp-h${v.heightDp}dp${if (dark) "-night" else ""}-mdpi")
        RuntimeEnvironment.setFontScale(scale)
        composeRule.activity.setContent {
            key(v, dark, scale, specimen) {
                AsaV2Theme(darkTheme = dark) {
                    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) { content() }
                }
            }
        }
        composeRule.waitForIdle()
        val theme = if (dark) "dark" else "light"
        val fs = if (scale >= 1.5f) "200" else "100"
        val path = "src/test/screenshots/wp7_${specimen}_${v.widthDp}x${v.heightDp}_${theme}_fs${fs}.png"
        composeRule.onNodeWithTag(tag).captureRoboImage(path)
        val bitmap = BitmapFactory.decodeFile(File(path).absolutePath)
        assertEquals(true, bitmap.width > 0 && bitmap.height > 0)
    }

    private fun section(v: Wp3Viewport, d: Boolean, s: Float, specimen: String, state: FloatingAsaUiState) =
        render(v, d, s, specimen, "wp7_section") {
            Column(Modifier.verticalScroll(rememberScrollState()).padding(16.dp).testTag("wp7_section")) {
                FloatingAsaSettingsSection(state = state, onToggle = {}, onSize = {})
            }
        }

    @Test
    fun consent_360And411_lightDark_100And200() = matrix { v, d, s ->
        render(v, d, s, "consent", "overlay_consent_root") {
            OverlayConsentScreen(onAllow = {}, onLater = {}, onBack = {})
        }
    }

    @Test
    fun settingsStates_360And411_lightDark_100And200() = matrix { v, d, s ->
        section(v, d, s, "settings_off", FloatingAsaUiState())
        section(v, d, s, "settings_waiting", FloatingAsaUiState(awaitingConsent = true, size = BubbleSize.S))
        section(v, d, s, "settings_on", FloatingAsaUiState(enabled = true, size = BubbleSize.L))
        section(v, d, s, "settings_revoked", FloatingAsaUiState(revoked = true))
    }

    @Test
    fun panel_360And411_lightDark_100And200() = matrix { v, d, s ->
        render(v, d, s, "panel", "floating_asa_bubble") {
            Box(Modifier.padding(16.dp)) {
                FloatingAsaBubble(
                    size = BubbleSize.M,
                    edge = BubbleEdge.RIGHT,
                    panelOpen = true,
                    line = DialogueLineId.TAP_1,
                    motionAllowed = false,
                    onTap = {},
                    onDrag = { _, _ -> },
                    onDragEnd = {},
                    onAction = {},
                    onGreetingFinished = {},
                )
            }
        }
    }
}
