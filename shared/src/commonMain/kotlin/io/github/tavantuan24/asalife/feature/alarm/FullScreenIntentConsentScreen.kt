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
import io.github.tavantuan24.asalife.resources.alarms_fullscreen_allow
import io.github.tavantuan24.asalife.resources.alarms_fullscreen_body
import io.github.tavantuan24.asalife.resources.alarms_fullscreen_decline
import io.github.tavantuan24.asalife.resources.alarms_fullscreen_off
import io.github.tavantuan24.asalife.resources.alarms_fullscreen_title
import io.github.tavantuan24.asalife.resources.back
import org.jetbrains.compose.resources.stringResource

@Composable
fun FullScreenIntentConsentScreen(
    onAllow: () -> Unit,
    onDecline: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    AlarmScaffold(title = stringResource(Res.string.alarms_fullscreen_title), onBack = onBack, modifier = modifier) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text(
                text = stringResource(Res.string.alarms_fullscreen_body),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onBackground,
            )
            Text(stringResource(Res.string.alarms_fullscreen_off), style = MaterialTheme.typography.bodyMedium)
            Button(
                onClick = onAllow,
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("fullscreen_allow"),
            ) {
                Text(stringResource(Res.string.alarms_fullscreen_allow))
            }
            Button(
                onClick = onDecline,
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("fullscreen_decline"),
            ) {
                Text(stringResource(Res.string.alarms_fullscreen_decline))
            }
            TextButton(onClick = onBack, modifier = Modifier.heightIn(min = 48.dp)) {
                Text(stringResource(Res.string.back))
            }
        }
    }
}
