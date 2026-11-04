package io.github.tavantuan24.asalife.feature.alarm

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.tavantuan24.asalife.art.AsaCharacter
import io.github.tavantuan24.asalife.art.AsaExpression
import io.github.tavantuan24.asalife.resources.Res
import io.github.tavantuan24.asalife.resources.alarms_close
import io.github.tavantuan24.asalife.resources.asa_happy_description
import io.github.tavantuan24.asalife.resources.alarms_dismiss
import io.github.tavantuan24.asalife.resources.alarms_no_session
import io.github.tavantuan24.asalife.resources.alarms_ring_title
import io.github.tavantuan24.asalife.resources.alarms_snooze
import io.github.tavantuan24.asalife.resources.alarms_snooze_count
import io.github.tavantuan24.asalife.resources.alarms_snooze_hidden
import org.jetbrains.compose.resources.stringResource

@Composable
fun AlarmRingingScreen(
    state: RingingUiState,
    onDismiss: () -> Unit,
    onSnooze: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.fillMaxSize().padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        if (state.empty) {
            Text(stringResource(Res.string.alarms_no_session), style = MaterialTheme.typography.bodyLarge)
            Button(onClick = onClose, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                Text(stringResource(Res.string.alarms_close))
            }
        } else {
            AsaCharacter(
                expression = AsaExpression.HAPPY,
                modifier = Modifier.size(width = 220.dp, height = 260.dp).testTag("ringing_asa"),
                contentDescription = stringResource(Res.string.asa_happy_description),
                motionAllowed = false,
            )
            Text(state.label, style = MaterialTheme.typography.titleLarge)
            Text(
                state.clock,
                style = clockTextStyle(MaterialTheme.typography.displayLarge),
                modifier = Modifier.testTag("ringing_clock"),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(stringResource(Res.string.alarms_ring_title), style = MaterialTheme.typography.headlineSmall)
            Button(
                onClick = onDismiss,
                modifier = Modifier.fillMaxWidth().heightIn(min = 64.dp).testTag("dismiss_alarm"),
            ) {
                Text(stringResource(Res.string.alarms_dismiss), style = MaterialTheme.typography.titleLarge)
            }
            if (state.snoozeAllowed) {
                OutlinedButton(
                    onClick = onSnooze,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("snooze_alarm"),
                ) {
                    Text(stringResource(Res.string.alarms_snooze), style = MaterialTheme.typography.titleLarge)
                }
                Text(stringResource(Res.string.alarms_snooze_count, state.snoozeCount.toString()))
            } else {
                Text(stringResource(Res.string.alarms_snooze_hidden), modifier = Modifier.testTag("snooze_hidden"))
            }
        }
    }
}
