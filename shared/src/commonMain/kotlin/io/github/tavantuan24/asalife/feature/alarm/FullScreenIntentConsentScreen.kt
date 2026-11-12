package io.github.tavantuan24.asalife.feature.alarm

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import io.github.tavantuan24.asalife.app.components.AsaPrimaryButton
import io.github.tavantuan24.asalife.app.components.AsaSecondaryButton
import io.github.tavantuan24.asalife.app.components.TimeScreenScaffold
import io.github.tavantuan24.asalife.app.theme.AsaSpacing
import io.github.tavantuan24.asalife.resources.Res
import io.github.tavantuan24.asalife.resources.wp4_fullscreen_body
import io.github.tavantuan24.asalife.resources.wp4_fullscreen_title
import io.github.tavantuan24.asalife.resources.wp4_later
import io.github.tavantuan24.asalife.resources.wp4_open_settings
import org.jetbrains.compose.resources.stringResource

@Composable
fun FullScreenIntentConsentScreen(
    onAllow: () -> Unit,
    onDecline: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    TimeScreenScaffold(
        title = stringResource(Res.string.wp4_fullscreen_title),
        onBack = onBack,
        modifier = modifier,
        actions = {
            AsaPrimaryButton(
                label = stringResource(Res.string.wp4_open_settings),
                onClick = onAllow,
                modifier = Modifier.fillMaxWidth().testTag("fullscreen_allow"),
            )
            AsaSecondaryButton(
                label = stringResource(Res.string.wp4_later),
                onClick = onDecline,
                modifier = Modifier.fillMaxWidth().testTag("fullscreen_decline"),
            )
        },
    ) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(AsaSpacing.md),
            verticalArrangement = Arrangement.spacedBy(AsaSpacing.md),
        ) {
            Text(stringResource(Res.string.wp4_fullscreen_body), style = MaterialTheme.typography.bodyLarge)
        }
    }
}
