package io.github.tavantuan24.asalife.fixtures

import androidx.activity.compose.setContent

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.rules.ActivityScenarioRule
import androidx.compose.ui.test.junit4.AndroidComposeTestRule
import io.github.tavantuan24.asalife.MainActivity
import io.github.tavantuan24.asalife.app.theme.AsaTheme
import io.github.tavantuan24.asalife.app.theme.AsaV2Theme
import io.github.tavantuan24.asalife.domain.model.Gender
import io.github.tavantuan24.asalife.domain.model.ProfileDraft
import io.github.tavantuan24.asalife.domain.model.ProfileFieldError
import io.github.tavantuan24.asalife.feature.onboarding.ProfileForm
import io.github.tavantuan24.asalife.feature.onboarding.StartDestination
import io.github.tavantuan24.asalife.feature.onboarding.StartupScreen
import io.github.tavantuan24.asalife.feature.onboarding.WelcomeSaveFailure
import io.github.tavantuan24.asalife.feature.onboarding.WelcomeScreen
import io.github.tavantuan24.asalife.feature.onboarding.WelcomeUiState
import java.util.Locale
import org.robolectric.RuntimeEnvironment

internal data class Wp2Viewport(val widthDp: Int, val heightDp: Int)

internal val Wp2Compact = Wp2Viewport(360, 640)
internal val Wp2Wide = Wp2Viewport(411, 891)

internal fun welcomeIdle() = WelcomeUiState(loading = false)

internal fun welcomeNamed() = WelcomeUiState(loading = false, nameExpanded = true, name = "Nguyễn Minh Anh")

internal fun welcomeNameError() = WelcomeUiState(
    loading = false,
    nameExpanded = true,
    name = "Nguyễn".repeat(7),
    nameError = ProfileFieldError.NAME_TOO_LONG,
)

internal fun welcomeSaving() = WelcomeUiState(loading = false, nameExpanded = true, name = "Nguyễn Minh Anh", saving = true)

internal fun welcomeSaveError() = WelcomeUiState(
    loading = false,
    nameExpanded = true,
    name = "Nguyễn Minh Anh",
    saveFailure = WelcomeSaveFailure.Named,
)

internal fun AndroidComposeTestRule<ActivityScenarioRule<MainActivity>, MainActivity>.showWp2(
    viewport: Wp2Viewport,
    dark: Boolean,
    fontScale: Float,
    useSystemFont: Boolean = false,
    legacy: Boolean = false,
    content: @Composable () -> Unit,
) {
    Locale.setDefault(Locale.forLanguageTag("vi-VN"))
    val night = if (dark) "-night" else ""
    RuntimeEnvironment.setQualifiers("w" + viewport.widthDp + "dp-h" + viewport.heightDp + "dp" + night + "-mdpi")
    RuntimeEnvironment.setFontScale(fontScale)
    activity.setContent {
        key(dark, fontScale, useSystemFont, legacy, viewport) {
            val body = @Composable {
                Surface(
                    modifier = Modifier.size(viewport.widthDp.dp, viewport.heightDp.dp).testTag("wp2_capture_root"),
                    color = MaterialTheme.colorScheme.background,
                    contentColor = MaterialTheme.colorScheme.onBackground,
                ) {
                    content()
                }
            }
            if (legacy) AsaTheme(darkTheme = dark) { body() } else AsaV2Theme(darkTheme = dark, useSystemFont = useSystemFont) { body() }
        }
    }
    waitForIdle()
}

@Composable
internal fun Wp2Welcome(state: WelcomeUiState) {
    WelcomeScreen(
        state = state,
        onExpandName = {},
        onCollapseName = {},
        onNameChange = {},
        onContinue = {},
        onContinueWithoutName = {},
        onRetryInitialization = {},
        modifier = Modifier.fillMaxSize(),
    )
}

@Composable
internal fun Wp2Startup(destination: StartDestination) {
    StartupScreen(destination = destination, onRetry = {}, modifier = Modifier.fillMaxSize())
}

@Composable
internal fun Wp2Profile(failed: Boolean) {
    Box(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        ProfileForm(
            draft = ProfileDraft(displayName = "Bạn", gender = Gender.FEMALE),
            errors = emptySet(),
            onDraftChange = {},
            onSave = {},
            showFallbackAffordance = true,
            confirmFallbackName = true,
            onConfirmFallbackName = {},
            saveFailed = failed,
        )
    }
}
