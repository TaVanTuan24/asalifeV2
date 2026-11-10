package io.github.tavantuan24.asalife.fixtures

import android.graphics.BitmapFactory
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.junit4.AndroidComposeTestRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.rules.ActivityScenarioRule
import com.github.takahirom.roborazzi.captureRoboImage
import io.github.tavantuan24.asalife.MainActivity
import io.github.tavantuan24.asalife.app.AppTab
import io.github.tavantuan24.asalife.app.AsaBottomBar
import io.github.tavantuan24.asalife.app.theme.AsaV2Theme
import io.github.tavantuan24.asalife.app.theme.AsaTheme
import java.io.File
import java.util.Locale
import kotlin.test.assertEquals
import org.robolectric.RuntimeEnvironment

data class Wp3Viewport(val widthDp: Int, val heightDp: Int)

val Wp3Compact = Wp3Viewport(360, 640)
val Wp3Wide = Wp3Viewport(411, 891)

fun AndroidComposeTestRule<ActivityScenarioRule<MainActivity>, MainActivity>.showWp3(
    viewport: Wp3Viewport,
    dark: Boolean,
    fontScale: Float,
    useSystemFont: Boolean = false,
    selected: AppTab = AppTab.Today,
    legacyTheme: Boolean = false,
    content: @Composable () -> Unit,
) {
    Locale.setDefault(Locale.forLanguageTag("vi-VN"))
    val night = if (dark) "-night" else ""
    RuntimeEnvironment.setQualifiers("w" + viewport.widthDp + "dp-h" + viewport.heightDp + "dp" + night + "-mdpi")
    RuntimeEnvironment.setFontScale(fontScale)
    activity.setContent {
        key(dark, fontScale, useSystemFont, viewport, selected, legacyTheme) {
            val frame: @Composable (@Composable () -> Unit) -> Unit = if (legacyTheme) {
                { inner -> AsaTheme(darkTheme = dark) { inner() } }
            } else {
                { inner -> AsaV2Theme(darkTheme = dark, useSystemFont = useSystemFont) { inner() } }
            }
            frame {
                Surface(color = MaterialTheme.colorScheme.background) {
                    Column(
                        Modifier.size(viewport.widthDp.dp, viewport.heightDp.dp).testTag("wp3_sample"),
                    ) {
                        Box(Modifier.weight(1f).fillMaxWidth().padding(top = 24.dp)) { content() }
                        AsaV2Theme(darkTheme = dark, useSystemFont = useSystemFont) {
                            AsaBottomBar(selected = selected, onSelect = {})
                        }
                        Box(Modifier.fillMaxWidth().padding(bottom = 24.dp))
                    }
                }
            }
        }
    }
    waitForIdle()
}

fun AndroidComposeTestRule<ActivityScenarioRule<MainActivity>, MainActivity>.captureWp3(
    viewport: Wp3Viewport,
    dark: Boolean,
    fontScale: Float,
    specimen: String,
    anchor: String,
    scrollTo: String? = null,
    useSystemFont: Boolean = false,
    selected: AppTab = AppTab.Today,
    legacyTheme: Boolean = false,
    afterShow: (() -> Unit)? = null,
    content: @Composable () -> Unit,
) {
    showWp3(viewport, dark, fontScale, useSystemFont, selected, legacyTheme, content)
    afterShow?.invoke()
    if (scrollTo != null) {
        onNodeWithTag(scrollTo).performScrollTo()
        waitForIdle()
    }
    val theme = if (dark) "dark" else "light"
    val scale = if (fontScale >= 1.5f) "200" else "100"
    val name = "wp3_" + specimen + "_" + viewport.widthDp + "x" + viewport.heightDp + "_" + theme + "_fs" + scale + "_" + anchor + ".png"
    val path = "src/test/screenshots/" + name
    onNodeWithTag("wp3_sample").captureRoboImage(path)
    val bitmap = BitmapFactory.decodeFile(File(path).absolutePath)
    assertEquals(viewport.widthDp, bitmap.width)
    assertEquals(viewport.heightDp, bitmap.height)
}
