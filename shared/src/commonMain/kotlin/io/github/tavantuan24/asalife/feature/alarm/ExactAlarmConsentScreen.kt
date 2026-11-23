package io.github.tavantuan24.asalife.feature.alarm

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
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import io.github.tavantuan24.asalife.app.components.AsaMessageTone
import io.github.tavantuan24.asalife.app.components.AsaPrimaryButton
import io.github.tavantuan24.asalife.app.components.AsaStatusMessage
import io.github.tavantuan24.asalife.app.components.AsaSecondaryButton
import io.github.tavantuan24.asalife.app.components.AsaTextButton
import io.github.tavantuan24.asalife.app.components.TimeScreenScaffold
import io.github.tavantuan24.asalife.app.theme.AsaSpacing
import io.github.tavantuan24.asalife.resources.Res
import io.github.tavantuan24.asalife.resources.back
import io.github.tavantuan24.asalife.resources.wp4_exact_body
import io.github.tavantuan24.asalife.resources.wp4_exact_limit
import io.github.tavantuan24.asalife.resources.wp4_exact_title
import io.github.tavantuan24.asalife.resources.wp9_inexact_silent
import io.github.tavantuan24.asalife.resources.wp4_inexact
import io.github.tavantuan24.asalife.resources.wp4_open_settings
import org.jetbrains.compose.resources.stringResource

@Composable
fun ExactAlarmConsentScreen(
    onAllow: () -> Unit,
    onDecline: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    notificationsEnabled: Boolean = true,
) {
    TimeScreenScaffold(
        title = stringResource(Res.string.wp4_exact_title),
        onBack = onBack,
        modifier = modifier,
        backTag = "consent_back",
        actions = {
            AsaPrimaryButton(
                label = stringResource(Res.string.wp4_open_settings),
                onClick = onAllow,
                modifier = Modifier.fillMaxWidth().testTag("consent_allow"),
            )
            AsaSecondaryButton(
                label = stringResource(Res.string.wp4_inexact),
                onClick = onDecline,
                modifier = Modifier.fillMaxWidth().testTag("consent_decline"),
            )
        },
    ) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).testTag("editor_body_scroll").padding(AsaSpacing.md),
            verticalArrangement = Arrangement.spacedBy(AsaSpacing.md),
        ) {
            Text(stringResource(Res.string.wp4_exact_body), style = MaterialTheme.typography.bodyLarge)
            if (notificationsEnabled) {
                Text(stringResource(Res.string.wp4_exact_limit), style = MaterialTheme.typography.bodyLarge)
            } else {
                AsaStatusMessage(
                    text = stringResource(Res.string.wp9_inexact_silent),
                    tone = AsaMessageTone.Error,
                    modifier = Modifier.testTag("consent_silent_warning"),
                )
            }
            AsaTextButton(stringResource(Res.string.back), onBack, Modifier.testTag("consent_back_text"))
        }
    }
}
