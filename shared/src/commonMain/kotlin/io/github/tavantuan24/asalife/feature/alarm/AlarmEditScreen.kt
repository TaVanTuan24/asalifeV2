package io.github.tavantuan24.asalife.feature.alarm

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import io.github.tavantuan24.asalife.domain.alarm.formatClock
import io.github.tavantuan24.asalife.domain.model.AlarmDraft
import io.github.tavantuan24.asalife.resources.Res
import io.github.tavantuan24.asalife.resources.alarms_hour_down
import io.github.tavantuan24.asalife.resources.alarms_hour_up
import io.github.tavantuan24.asalife.resources.alarms_label
import io.github.tavantuan24.asalife.resources.alarms_minute_down
import io.github.tavantuan24.asalife.resources.alarms_minute_up
import io.github.tavantuan24.asalife.resources.alarms_once
import io.github.tavantuan24.asalife.resources.alarms_repeat
import io.github.tavantuan24.asalife.resources.alarms_save
import io.github.tavantuan24.asalife.resources.title_alarms
import org.jetbrains.compose.resources.stringResource

@Composable
fun AlarmEditScreen(
    draft: AlarmDraft,
    onChange: (AlarmDraft) -> Unit,
    onSave: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    AlarmScaffold(title = stringResource(Res.string.title_alarms), onBack = onBack, modifier = modifier) {
        Column(
            modifier = Modifier
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(formatClock(draft.hour, draft.minute), style = MaterialTheme.typography.displaySmall, modifier = Modifier.testTag("edit_clock"))
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Stepper(stringResource(Res.string.alarms_hour_down), "hour_down") {
                    onChange(draft.copy(hour = (draft.hour + 23) % 24))
                }
                Stepper(stringResource(Res.string.alarms_hour_up), "hour_up") {
                    onChange(draft.copy(hour = (draft.hour + 1) % 24))
                }
                Stepper(stringResource(Res.string.alarms_minute_down), "minute_down") {
                    onChange(draft.copy(minute = (draft.minute + 59) % 60))
                }
                Stepper(stringResource(Res.string.alarms_minute_up), "minute_up") {
                    onChange(draft.copy(minute = (draft.minute + 1) % 60))
                }
            }
            Text(
                text = if (draft.weekdays == 0) stringResource(Res.string.alarms_once) else stringResource(Res.string.alarms_repeat),
                style = MaterialTheme.typography.bodyLarge,
            )
            WeekdayRow(mask = draft.weekdays, onChange = { onChange(draft.copy(weekdays = it)) })
            OutlinedTextField(
                value = draft.label,
                onValueChange = { onChange(draft.copy(label = it)) },
                label = { Text(stringResource(Res.string.alarms_label)) },
                modifier = Modifier.fillMaxWidth().testTag("alarm_label"),
                singleLine = true,
            )
            Button(onClick = onSave, modifier = Modifier.heightIn(min = 48.dp).testTag("save_alarm")) {
                Text(stringResource(Res.string.alarms_save))
            }
        }
    }
}

@Composable
private fun Stepper(description: String, tag: String, onClick: () -> Unit) {
    IconButton(onClick = onClick, modifier = Modifier.size(48.dp).testTag(tag)) {
        Text(description, style = MaterialTheme.typography.labelSmall)
    }
}
