package io.github.tavantuan24.asalife.feature.overlay

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import io.github.tavantuan24.asalife.feature.alarm.AlarmScaffold
import io.github.tavantuan24.asalife.resources.Res
import io.github.tavantuan24.asalife.resources.back
import io.github.tavantuan24.asalife.resources.overlay_consent_allow
import io.github.tavantuan24.asalife.resources.overlay_consent_body
import io.github.tavantuan24.asalife.resources.overlay_consent_later
import io.github.tavantuan24.asalife.resources.overlay_consent_title
import org.jetbrains.compose.resources.stringResource

@Composable
fun OverlayConsentScreen(
    onAllow: () -> Unit,
    onLater: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    AlarmScaffold(title = stringResource(Res.string.overlay_consent_title), onBack = onBack, modifier = modifier) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text(
                text = stringResource(Res.string.overlay_consent_body),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onBackground,
            )
            Button(
                onClick = onAllow,
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("overlay_consent_allow"),
            ) {
                Text(stringResource(Res.string.overlay_consent_allow))
            }
            Button(
                onClick = onLater,
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("overlay_consent_later"),
            ) {
                Text(stringResource(Res.string.overlay_consent_later))
            }
            TextButton(onClick = onBack, modifier = Modifier.heightIn(min = 48.dp).testTag("overlay_consent_back")) {
                Text(stringResource(Res.string.back))
            }
        }
    }
}
