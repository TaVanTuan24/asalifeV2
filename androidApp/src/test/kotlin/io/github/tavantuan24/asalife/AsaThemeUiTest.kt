package io.github.tavantuan24.asalife

import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.tavantuan24.asalife.app.theme.AsaDesign
import io.github.tavantuan24.asalife.app.theme.AsaTheme
import io.github.tavantuan24.asalife.app.theme.AsaV2Theme
import io.github.tavantuan24.asalife.fixtures.RenderHostApplication
import io.github.tavantuan24.asalife.fixtures.Wp1DecomposedName
import io.github.tavantuan24.asalife.fixtures.Wp1MixedLine
import io.github.tavantuan24.asalife.fixtures.Wp1NfcName
import io.github.tavantuan24.asalife.fixtures.Wp1Specimen
import io.github.tavantuan24.asalife.resources.Res
import java.security.MessageDigest
import java.util.Locale
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue
import kotlinx.coroutines.runBlocking
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], application = RenderHostApplication::class, qualifiers = "w411dp-h891dp-mdpi")
class AsaThemeUiTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    @Before
    fun locale() {
        Locale.setDefault(Locale.forLanguageTag("vi-VN"))
    }

    @Test
    fun bundledResources_matchPinnedHashes_andRenderVietnameseWeights() {
        val expected = listOf(
            "font/be_vietnam_pro_regular.ttf" to (132948 to "cd1ef6e9d7db28ad5cdb88a65ccbe693870e60d340b791f349d248342b4fe4c3"),
            "font/be_vietnam_pro_medium.ttf" to (135980 to "b60832bfa0fcd015158112c64d7e3fdad3b0c6287d1823f85a3103636e845268"),
            "font/be_vietnam_pro_semibold.ttf" to (136736 to "bd8e27eb02720b9d91e59e4f10a90878643219f25ce6a8d9a4f06a8a88d3bb71"),
            "files/licenses/be_vietnam_pro/OFL.txt" to (4397 to "6b7f8f73609a25ea78c891e34cf37b06f8a676b7ea986e941e43b009110f2a85"),
            "font/nunito_variable.ttf" to (276932 to "bb55a5ca5c2042335b3991af27c4d0705d0ef41cac6164ac737fd8f2a1e85207"),
            "files/licenses/nunito/OFL.txt" to (4385 to "580df76c95a1ec5ab878ceb25bb3d85c6a076804e9c970c8c6972aea775fdf65"),
        )
        runBlocking {
            expected.forEach { (path, sizeAndHash) ->
                val bytes = Res.readBytes(path)
                assertEquals(sizeAndHash.first, bytes.size, path)
                assertEquals(sizeAndHash.second, sha256(bytes), path)
            }
        }
        composeRule.activity.setContent {
            AsaV2Theme {
                Column {
                    Text(Wp1Specimen, style = MaterialTheme.typography.bodyLarge)
                    Text(Wp1Specimen, style = MaterialTheme.typography.titleSmall)
                    Text(Wp1Specimen, style = MaterialTheme.typography.titleMedium)
                }
            }
        }
        composeRule.waitForIdle()
        val specimen = composeRule.onAllNodesWithText(Wp1Specimen)
        assertEquals(3, specimen.fetchSemanticsNodes().size)
        repeat(3) { specimen[it].assertIsDisplayed() }
    }

    @Test
    fun systemFontFallback_rendersVietnameseWhenRequested() {
        composeRule.activity.setContent {
            AsaV2Theme(useSystemFont = true) {
                Column {
                    Text(Wp1NfcName, style = MaterialTheme.typography.bodyLarge)
                    Text(Wp1DecomposedName, style = MaterialTheme.typography.bodyLarge)
                    Text(Wp1MixedLine, style = MaterialTheme.typography.bodyLarge)
                    Text("07:00", style = MaterialTheme.typography.displayLarge)
                }
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithText(Wp1NfcName).assertIsDisplayed()
        composeRule.onNodeWithText(Wp1DecomposedName).assertIsDisplayed()
        composeRule.onNodeWithText(Wp1MixedLine).assertIsDisplayed()
        composeRule.onNodeWithText("07:00").assertIsDisplayed()
        val seen = ThemeHolder()
        composeRule.activity.setContent {
            AsaV2Theme(useSystemFont = true) {
                val snap = snap()
                SideEffect { seen.inner = snap }
                Text(Wp1MixedLine)
            }
        }
        composeRule.waitForIdle()
        val snap = seen.inner ?: error("missing system font snapshot")
        assertEquals(FontFamily.Default, snap.family)
        assertEquals(15.sp, snap.labelSize)
    }

    @Test
    fun v2Theme_isOptIn_andRestoresTheOuterLegacyTheme() {
        listOf(false, true).forEach { dark ->
            val holder = ThemeHolder()
            composeRule.activity.setContent {
                AsaTheme(darkTheme = dark) {
                    val outer = snap()
                    var inner: ThemeSnap? = null
                    AsaV2Theme(darkTheme = dark) {
                        inner = snap()
                        AsaDesign.colors.surfaceRaised
                    }
                    val after = snap()
                    SideEffect {
                        holder.outer = outer
                        holder.inner = inner
                        holder.after = after
                    }
                }
            }
            composeRule.waitForIdle()
            val outer = holder.outer ?: error("missing outer")
            val inner = holder.inner ?: error("missing inner")
            val after = holder.after ?: error("missing after")
            assertEquals(outer, after)
            if (dark) {
                assertEquals(Color(0xFF1C1224), outer.background)
                assertEquals(Color(0xFFFFB1C6), outer.secondary)
                assertEquals(Color(0xFF17131D), inner.background)
                assertEquals(Color(0xFFF2B7CE), inner.secondary)
            } else {
                assertEquals(Color(0xFFFFF8F1), outer.background)
                assertEquals(Color(0xFFB85B78), outer.secondary)
                assertEquals(Color(0xFFBA1A1A), outer.error)
                assertEquals(Color(0xFFFBF5EF), inner.background)
                assertEquals(Color(0xFF9A4565), inner.secondary)
                assertEquals(Color(0xFFAA3346), inner.error)
                assertEquals(Color(0xFF6F5AA8), outer.primary)
                assertEquals(Color(0xFF6F5AA8), inner.primary)
            }
            assertEquals(15.sp, inner.labelSize)
            assertNotEquals(15.sp, outer.labelSize)
            assertEquals(RoundedCornerShape(16.dp), inner.medium)
            assertEquals(Shapes().medium, outer.medium)
            assertNotEquals(outer.medium, inner.medium)
            assertNotEquals(FontFamily.Default, inner.family)
            assertEquals(outer.family, after.family)
        }
        composeRule.activity.setContent { AsaTheme { Text("Asa") } }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Asa").assertIsDisplayed()
        composeRule.activity.setContent {
            AsaTheme {
                Text(AsaDesign.colors.divider.toString())
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithText(Color(0xFFDED7E6).toString()).assertIsDisplayed()
    }

    @Test
    fun asaDesignColors_resolveUnderLegacyAsaTheme() {
        listOf(false, true).forEach { dark ->
            var divider: Color? = null
            var primary: Color? = null
            composeRule.activity.setContent {
                AsaTheme(darkTheme = dark) {
                    divider = AsaDesign.colors.divider
                    primary = MaterialTheme.colorScheme.primary
                    Text("legacy")
                }
            }
            composeRule.waitForIdle()
            composeRule.onNodeWithText("legacy").assertIsDisplayed()
            assertEquals(if (dark) Color(0xFF483F52) else Color(0xFFDED7E6), divider)
            assertEquals(if (dark) Color(0xFFD4C4FF) else Color(0xFF6F5AA8), primary)
        }
    }

    @Composable
    private fun snap() = ThemeSnap(
        primary = MaterialTheme.colorScheme.primary,
        secondary = MaterialTheme.colorScheme.secondary,
        background = MaterialTheme.colorScheme.background,
        error = MaterialTheme.colorScheme.error,
        labelSize = MaterialTheme.typography.labelLarge.fontSize,
        family = MaterialTheme.typography.bodyLarge.fontFamily,
        medium = MaterialTheme.shapes.medium,
    )

    private fun sha256(bytes: ByteArray): String =
        MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }
}

private class ThemeHolder {
    var outer: ThemeSnap? = null
    var inner: ThemeSnap? = null
    var after: ThemeSnap? = null
}

private data class ThemeSnap(
    val primary: Color,
    val secondary: Color,
    val background: Color,
    val error: Color,
    val labelSize: TextUnit,
    val family: FontFamily?,
    val medium: Shape,
)
