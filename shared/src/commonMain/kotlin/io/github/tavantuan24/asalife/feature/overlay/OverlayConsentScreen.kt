package io.github.tavantuan24.asalife.feature.overlay

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import io.github.tavantuan24.asalife.app.theme.AsaSizes
import io.github.tavantuan24.asalife.app.theme.AsaSpacing
import io.github.tavantuan24.asalife.domain.overlay.BubbleSize
import io.github.tavantuan24.asalife.feature.alarm.AlarmScaffold
import io.github.tavantuan24.asalife.resources.Res
import io.github.tavantuan24.asalife.resources.overlay_consent_title
import io.github.tavantuan24.asalife.resources.wp7_consent_allow
import io.github.tavantuan24.asalife.resources.wp7_consent_body
import io.github.tavantuan24.asalife.resources.wp7_consent_controls
import io.github.tavantuan24.asalife.resources.wp7_consent_later
import io.github.tavantuan24.asalife.resources.wp7_consent_next
import io.github.tavantuan24.asalife.resources.wp7_consent_title
import org.jetbrains.compose.resources.stringResource

/** Consent for Asa nổi (§6.29): only `SYSTEM_ALERT_WINDOW`, one primary and one secondary choice. */
@Composable
fun OverlayConsentScreen(
    onAllow: () -> Unit,
    onLater: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    size: BubbleSize = BubbleSize.M,
) {
    AlarmScaffold(
        title = stringResource(Res.string.overlay_consent_title),
        onBack = onBack,
        modifier = modifier.background(MaterialTheme.colorScheme.background).testTag("overlay_consent_root"),
    ) {
        Column(
            modifier = Modifier
                .verticalScroll(rememberScrollState())
                .padding(AsaSpacing.md)
                .testTag("overlay_consent_scroll"),
            verticalArrangement = Arrangement.spacedBy(AsaSpacing.md),
        ) {
            Text(
                text = stringResource(Res.string.wp7_consent_title),
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.semantics { heading() }.testTag("overlay_consent_title"),
            )
            FloatingAsaPreview(size)
            Text(
                text = stringResource(Res.string.wp7_consent_body),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onBackground,
            )
            Text(
                text = stringResource(Res.string.wp7_consent_controls),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onBackground,
            )
            Text(
                text = stringResource(Res.string.wp7_consent_next),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Button(
                onClick = onAllow,
                modifier = Modifier.fillMaxWidth().heightIn(min = AsaSizes.primaryMinHeight).testTag("overlay_consent_allow"),
            ) {
                Text(stringResource(Res.string.wp7_consent_allow))
            }
            OutlinedButton(
                onClick = onLater,
                modifier = Modifier.fillMaxWidth().heightIn(min = AsaSizes.controlMinHeight).testTag("overlay_consent_later"),
            ) {
                Text(stringResource(Res.string.wp7_consent_later))
            }
        }
    }
}
