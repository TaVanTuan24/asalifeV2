package io.github.tavantuan24.asalife

import android.graphics.BitmapFactory
import android.provider.Settings
import androidx.compose.runtime.Composable
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import com.github.takahirom.roborazzi.captureRoboImage
import io.github.tavantuan24.asalife.feature.onboarding.StartDestination
import io.github.tavantuan24.asalife.fixtures.RenderHostApplication
import io.github.tavantuan24.asalife.fixtures.Wp2Compact
import io.github.tavantuan24.asalife.fixtures.Wp2Profile
import io.github.tavantuan24.asalife.fixtures.Wp2Startup
import io.github.tavantuan24.asalife.fixtures.Wp2Viewport
import io.github.tavantuan24.asalife.fixtures.Wp2Welcome
import io.github.tavantuan24.asalife.fixtures.Wp2Wide
import io.github.tavantuan24.asalife.fixtures.showWp2
import io.github.tavantuan24.asalife.fixtures.welcomeIdle
import io.github.tavantuan24.asalife.fixtures.welcomeNameError
import io.github.tavantuan24.asalife.fixtures.welcomeNamed
import io.github.tavantuan24.asalife.fixtures.welcomeSaveError
import io.github.tavantuan24.asalife.fixtures.welcomeSaving
import java.util.Locale
import kotlin.test.assertEquals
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
class Wp2WelcomeGoldenTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()
    private val savedLocale = Locale.getDefault()

    @Before fun locale() {
        Locale.setDefault(Locale.forLanguageTag("vi-VN"))
        animator(0f)
    }

    @After fun restore() {
        Locale.setDefault(savedLocale)
        RuntimeEnvironment.setFontScale(1f)
        RuntimeEnvironment.setQualifiers("w360dp-h640dp-mdpi")
        animator(1f)
    }

    @Test fun welcome_360_100_lightAndDark() = welcomePair(Wp2Compact, 1f)
    @Test fun welcome_360_200_lightAndDark() = welcomePair(Wp2Compact, 2f)
    @Test fun welcome_411_100_lightAndDark() = welcomePair(Wp2Wide, 1f)
    @Test fun welcome_411_200_lightAndDark() = welcomePair(Wp2Wide, 2f)

    @Test fun nameStates_360_200_lightAndDark() {
        listOf("name" to welcomeNamed(), "name_error" to welcomeNameError(), "saving" to welcomeSaving(), "save_error" to welcomeSaveError()).forEach { (specimen, state) ->
            themes(Wp2Compact, 2f, specimen, bottom = true) { Wp2Welcome(state) }
        }
        themes(Wp2Compact, 2f, "name_ime", bottom = true, ime = true) { Wp2Welcome(welcomeNamed()) }
    }

    @Test fun nameStates_411_200_lightAndDark() {
        listOf("name" to welcomeNamed(), "name_error" to welcomeNameError(), "saving" to welcomeSaving(), "save_error" to welcomeSaveError()).forEach { (specimen, state) ->
            themes(Wp2Wide, 2f, specimen, bottom = true) { Wp2Welcome(state) }
        }
    }

    @Test fun startupStates_360And411_200_lightAndDark() {
        listOf(Wp2Compact, Wp2Wide).forEach { viewport ->
            themes(viewport, 2f, "loading", bottom = false) { Wp2Startup(StartDestination.Loading) }
            themes(viewport, 2f, "startup_error", bottom = false) { Wp2Startup(StartDestination.Error) }
        }
    }

    @Test fun optionalProfile_360And411_200_lightAndDark() {
        listOf(Wp2Compact, Wp2Wide).forEach { viewport ->
            themes(viewport, 2f, "profile_selected", bottom = false, legacy = true, anchor = "gender_FEMALE") { Wp2Profile(false) }
            themes(
                viewport,
                2f,
                "profile_error",
                bottom = true,
                legacy = true,
                anchor = "profile_schedule",
                alsoInside = listOf("profile_save_error", "onboarding_save"),
            ) { Wp2Profile(true) }
        }
    }

    @Test fun systemFallbackAndReducedMotion_360_200_lightAndDark() {
        themes(Wp2Compact, 2f, "fallback", bottom = true, systemFont = true) { Wp2Welcome(welcomeIdle()) }
    }

    private fun welcomePair(viewport: Wp2Viewport, scale: Float) {
        themes(viewport, scale, "welcome_top", bottom = false) { Wp2Welcome(welcomeIdle()) }
        themes(viewport, scale, "welcome_bottom", bottom = true) { Wp2Welcome(welcomeIdle()) }
    }

    private fun themes(
        viewport: Wp2Viewport,
        scale: Float,
        specimen: String,
        bottom: Boolean,
        legacy: Boolean = false,
        systemFont: Boolean = false,
        ime: Boolean = false,
        anchor: String? = null,
        alsoInside: List<String> = emptyList(),
        content: @Composable () -> Unit,
    ) {
        listOf(false, true).forEach { dark ->
            composeRule.showWp2(viewport, dark, scale, useSystemFont = systemFont, legacy = legacy, content = content)
            if (ime) dispatchIme(IME_DP)
            val scrollTag = anchor ?: if (bottom) "welcome_bottom" else if (specimen == "loading") "startup_loading" else if (specimen == "startup_error") "startup_error" else "welcome_top"
            val node = composeRule.onNodeWithTag(scrollTag)
            if (specimen == "loading" || specimen == "startup_error") node.assertIsDisplayed() else node.performScrollTo().assertIsDisplayed()
            assertInside(scrollTag)
            alsoInside.forEach { tag -> assertInside(tag) }
            if (ime) (listOf(scrollTag) + alsoInside).forEach { tag -> assertAboveIme(tag) }
            capture(fileName(specimen, viewport, dark, scale), viewport)
        }
    }

    private fun dispatchIme(dp: Int) {
        val insets = android.view.WindowInsets.Builder()
            .setInsets(android.view.WindowInsets.Type.ime(), android.graphics.Insets.of(0, 0, 0, dp))
            .setVisible(android.view.WindowInsets.Type.ime(), true)
            .build()
        composeRule.runOnUiThread { composeRule.activity.window.decorView.dispatchApplyWindowInsets(insets) }
        composeRule.waitForIdle()
    }

    private fun assertInside(tag: String) {
        val node = composeRule.onNodeWithTag(tag).getUnclippedBoundsInRoot()
        val root = composeRule.onNodeWithTag("wp2_capture_root").getUnclippedBoundsInRoot()
        assertTrue(node.top >= root.top - 1.dp && node.bottom <= root.bottom + 1.dp, tag)
        assertTrue(node.left >= root.left - 1.dp && node.right <= root.right + 1.dp, tag)
    }

    /** The whole control must sit above the keyboard, not merely inside the window. */
    private fun assertAboveIme(tag: String) {
        val node = composeRule.onNodeWithTag(tag).getUnclippedBoundsInRoot()
        val root = composeRule.onNodeWithTag("wp2_capture_root").getUnclippedBoundsInRoot()
        assertTrue(node.bottom <= root.bottom - IME_DP.dp + 1.dp, tag + " under the keyboard: " + node)
    }

    private fun capture(name: String, viewport: Wp2Viewport) {
        val path = "src/test/screenshots/" + name
        composeRule.onNodeWithTag("wp2_capture_root").captureRoboImage(path)
        val bitmap = BitmapFactory.decodeFile(path) ?: error("missing " + path)
        assertEquals(viewport.widthDp, bitmap.width, name)
        assertEquals(viewport.heightDp, bitmap.height, name)
    }

    private fun fileName(specimen: String, viewport: Wp2Viewport, dark: Boolean, scale: Float): String {
        val fs = if (scale == 1f) "100" else "200"
        val mode = if (dark) "dark" else "light"
        return "wp2_" + specimen + "_" + viewport.widthDp + "x" + viewport.heightDp + "_" + mode + "_fs" + fs + ".png"
    }

    private fun animator(scale: Float) {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        Settings.Global.putFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, scale)
    }
}

private const val IME_DP = 240
