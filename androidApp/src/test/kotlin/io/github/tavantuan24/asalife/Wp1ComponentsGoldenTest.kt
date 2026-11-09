package io.github.tavantuan24.asalife

import android.graphics.BitmapFactory
import android.provider.Settings
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import com.github.takahirom.roborazzi.captureRoboImage
import io.github.tavantuan24.asalife.fixtures.RenderHostApplication
import io.github.tavantuan24.asalife.fixtures.Wp1Compact
import io.github.tavantuan24.asalife.fixtures.Wp1Failure
import io.github.tavantuan24.asalife.fixtures.Wp1PrimaryLabel
import io.github.tavantuan24.asalife.fixtures.Wp1SamplePage
import io.github.tavantuan24.asalife.fixtures.Wp1Viewport
import io.github.tavantuan24.asalife.fixtures.Wp1Wide
import io.github.tavantuan24.asalife.fixtures.showWp1Sample
import java.io.File
import java.util.Locale
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import org.junit.After
import org.junit.Before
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
class Wp1ComponentsGoldenTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    private val savedLocale = Locale.getDefault()

    @Before
    fun locale() {
        Locale.setDefault(Locale.forLanguageTag("vi-VN"))
    }

    @After
    fun restore() {
        Locale.setDefault(savedLocale)
        RuntimeEnvironment.setFontScale(1f)
        RuntimeEnvironment.setQualifiers("w360dp-h640dp-mdpi")
        animatorScale(1f)
    }

    @Test fun typography_360_100_lightAndDark() = anchored(Wp1SamplePage.Typography, Wp1Compact, 1f, "typography_top", "typography_bottom")
    @Test fun typography_360_200_lightAndDark() = anchored(Wp1SamplePage.Typography, Wp1Compact, 2f, "typography_top", "typography_bottom")
    @Test fun typography_411_100_lightAndDark() = anchored(Wp1SamplePage.Typography, Wp1Wide, 1f, "typography_top", "typography_bottom")
    @Test fun typography_411_200_lightAndDark() = anchored(Wp1SamplePage.Typography, Wp1Wide, 2f, "typography_top", "typography_bottom")
    @Test fun controls_360_100_lightAndDark() = anchored(Wp1SamplePage.Controls, Wp1Compact, 1f, "controls_top", "controls_bottom")
    @Test fun controls_360_200_lightAndDark() = anchored(Wp1SamplePage.Controls, Wp1Compact, 2f, "controls_top", "controls_bottom")
    @Test fun controls_411_100_lightAndDark() = anchored(Wp1SamplePage.Controls, Wp1Wide, 1f, "controls_top", "controls_bottom")
    @Test fun controls_411_200_lightAndDark() = anchored(Wp1SamplePage.Controls, Wp1Wide, 2f, "controls_top", "controls_bottom")
    @Test fun states_360_100_lightAndDark() = states(Wp1Compact, 1f)
    @Test fun states_360_200_lightAndDark() = states(Wp1Compact, 2f)
    @Test fun states_411_100_lightAndDark() = states(Wp1Wide, 1f)
    @Test fun states_411_200_lightAndDark() = states(Wp1Wide, 2f)

    @Test
    fun fallbackAndDisabledMotion_360_200_lightAndDark() {
        animatorScale(0f)
        listOf(false, true).forEach { dark ->
            composeRule.showWp1Sample(Wp1Compact, dark, 2f, Wp1SamplePage.Controls, useSystemFont = true)
            composeRule.onNodeWithTag("wp1_bottom").performScrollTo().assertIsDisplayed()
            assertInside("wp1_bottom")
            assertTextFits(Wp1PrimaryLabel)
            capture("wp1_fallback_360x640_" + mode(dark) + "_fs200.png", Wp1Compact)
        }
    }

    private fun anchored(page: Wp1SamplePage, viewport: Wp1Viewport, scale: Float, top: String, bottom: String) {
        listOf(false, true).forEach { dark ->
            composeRule.showWp1Sample(viewport, dark, scale, page)
            composeRule.onNodeWithTag("wp1_top").assertIsDisplayed()
            assertInside("wp1_top")
            if (page == Wp1SamplePage.Controls) assertTextFits(Wp1PrimaryLabel)
            if (page == Wp1SamplePage.Typography) composeRule.onNodeWithText("07:00").assertIsDisplayed()
            capture(name(top, viewport, dark, scale), viewport)
            composeRule.onNodeWithTag("wp1_bottom").performScrollTo().assertIsDisplayed()
            assertInside("wp1_bottom")
            capture(name(bottom, viewport, dark, scale), viewport)
        }
    }

    private fun states(viewport: Wp1Viewport, scale: Float) {
        listOf(false, true).forEach { dark ->
            composeRule.showWp1Sample(viewport, dark, scale, Wp1SamplePage.Status)
            listOf("Đã lưu thay đổi.", "Một số tính năng đang bị giới hạn.", Wp1Failure, "Bạn có thể thay đổi sau.").forEach {
                composeRule.onNodeWithText(it).assertExists()
            }
            capture(name("status", viewport, dark, scale), viewport)
            composeRule.showWp1Sample(viewport, dark, scale, Wp1SamplePage.Empty)
            composeRule.onNodeWithText("Thêm việc đầu tiên").performScrollTo().assertIsDisplayed()
            assertInsideText("Thêm việc đầu tiên")
            assertTextFits("Thêm việc đầu tiên")
            capture(name("empty", viewport, dark, scale), viewport)
            composeRule.showWp1Sample(viewport, dark, scale, Wp1SamplePage.Error)
            composeRule.onNodeWithText("Thử lại").performScrollTo().assertIsDisplayed()
            assertInsideText("Thử lại")
            assertTextFits("Thử lại")
            assertTextFits(Wp1Failure)
            capture(name("error", viewport, dark, scale), viewport)
        }
    }

    private fun assertTextFits(label: String) {
        val count = composeRule.onAllNodesWithText(label, useUnmergedTree = true).fetchSemanticsNodes().size
        var checked = 0
        for (index in 0 until count) {
            val results = mutableListOf<TextLayoutResult>()
            val ran = runCatching {
                composeRule.onAllNodesWithText(label, useUnmergedTree = true)[index].performSemanticsAction(SemanticsActions.GetTextLayoutResult) {
                    it(results)
                }
            }
            if (ran.isSuccess && results.isNotEmpty()) {
                val layout = results.single()
                assertFalse(layout.didOverflowHeight, label)
                val limit = layout.layoutInput.constraints.maxWidth.toFloat()
                for (line in 0 until layout.lineCount) {
                    assertFalse(layout.isLineEllipsized(line), label)
                    assertTrue(layout.getLineRight(line) <= limit + 1f, label)
                }
                checked += 1
            }
        }
        assertTrue(checked > 0, label)
    }

    private fun assertInside(tag: String) {
        val node = composeRule.onNodeWithTag(tag).getUnclippedBoundsInRoot()
        val root = composeRule.onNodeWithTag("wp1_sample").getUnclippedBoundsInRoot()
        assertTrue(node.top >= root.top - 1.dp && node.bottom <= root.bottom + 1.dp, tag)
        assertTrue(node.left >= root.left - 1.dp && node.right <= root.right + 1.dp, tag)
    }

    private fun assertInsideText(label: String) {
        val node = composeRule.onNodeWithText(label).getUnclippedBoundsInRoot()
        val root = composeRule.onNodeWithTag("wp1_sample").getUnclippedBoundsInRoot()
        assertTrue(node.top >= root.top - 1.dp && node.bottom <= root.bottom + 1.dp, label)
    }

    private fun capture(fileName: String, viewport: Wp1Viewport) {
        val path = "src/test/screenshots/" + fileName
        composeRule.onNodeWithTag("wp1_sample").captureRoboImage(path)
        val file = File(path)
        val bitmap = BitmapFactory.decodeFile(file.path) ?: error("missing " + file.absolutePath)
        assertEquals(viewport.widthDp, bitmap.width, fileName)
        assertEquals(viewport.heightDp, bitmap.height, fileName)
    }

    private fun name(specimen: String, viewport: Wp1Viewport, dark: Boolean, scale: Float): String {
        val size = viewport.widthDp.toString() + "x" + viewport.heightDp
        val fs = if (scale == 1f) "100" else "200"
        return "wp1_" + specimen + "_" + size + "_" + mode(dark) + "_fs" + fs + ".png"
    }

    private fun mode(dark: Boolean) = if (dark) "dark" else "light"

    private fun animatorScale(scale: Float) {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        Settings.Global.putFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, scale)
    }
}
