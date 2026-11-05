package io.github.tavantuan24.asalife.feature.alarm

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
import io.github.tavantuan24.asalife.resources.Res
import io.github.tavantuan24.asalife.resources.alarms_consent_allow
import io.github.tavantuan24.asalife.resources.alarms_inexact
import io.github.tavantuan24.asalife.resources.alarms_consent_body
import io.github.tavantuan24.asalife.resources.alarms_consent_decline
import io.github.tavantuan24.asalife.resources.alarms_consent_title
import io.github.tavantuan24.asalife.resources.back
import org.jetbrains.compose.resources.stringResource

@Composable
fun ExactAlarmConsentScreen(
    onAllow: () -> Unit,
    onDecline: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    AlarmScaffold(title = stringResource(Res.string.alarms_consent_title), onBack = onBack, modifier = modifier) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text(
                text = stringResource(Res.string.alarms_consent_body),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onBackground,
            )
            Text(
                text = stringResource(Res.string.alarms_inexact),
                style = MaterialTheme.typography.bodyMedium,
            )
            Button(
                onClick = onAllow,
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("consent_allow"),
            ) {
                Text(stringResource(Res.string.alarms_consent_allow))
            }
            Button(
                onClick = onDecline,
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("consent_decline"),
            ) {
                Text(stringResource(Res.string.alarms_consent_decline))
            }
            TextButton(onClick = onBack, modifier = Modifier.heightIn(min = 48.dp).testTag("consent_back")) {
                Text(stringResource(Res.string.back))
            }
        }
    }
}
