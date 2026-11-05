package io.github.tavantuan24.asalife.feature.alarm

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.tavantuan24.asalife.resources.Res
import io.github.tavantuan24.asalife.resources.alarms_add
import io.github.tavantuan24.asalife.resources.alarms_battery_ok
import io.github.tavantuan24.asalife.resources.alarms_battery_restricted
import io.github.tavantuan24.asalife.resources.alarms_delete
import io.github.tavantuan24.asalife.resources.alarms_disabled
import io.github.tavantuan24.asalife.resources.alarms_edit
import io.github.tavantuan24.asalife.resources.alarms_empty
import io.github.tavantuan24.asalife.resources.alarms_exact
import io.github.tavantuan24.asalife.resources.alarms_fullscreen_off
import io.github.tavantuan24.asalife.resources.alarms_fullscreen_on
import io.github.tavantuan24.asalife.resources.alarms_inexact
import io.github.tavantuan24.asalife.resources.alarms_limit
import io.github.tavantuan24.asalife.resources.alarms_next
import io.github.tavantuan24.asalife.resources.alarms_notifications_off
import io.github.tavantuan24.asalife.resources.alarms_notifications_on
import io.github.tavantuan24.asalife.resources.alarms_open_battery
import io.github.tavantuan24.asalife.resources.alarms_open_exact
import io.github.tavantuan24.asalife.resources.alarms_open_fullscreen
import io.github.tavantuan24.asalife.resources.alarms_open_notifications
import io.github.tavantuan24.asalife.resources.alarms_status
import io.github.tavantuan24.asalife.resources.title_alarms
import org.jetbrains.compose.resources.stringResource

@Composable
fun AlarmsScreen(
    state: AlarmsUiState,
    onBack: () -> Unit,
    onAdd: () -> Unit,
    onToggle: (String, Boolean) -> Unit,
    onEdit: (String) -> Unit,
    onDelete: (String) -> Unit,
    onOpenExactConsent: () -> Unit,
    onOpenNotificationSettings: () -> Unit,
    onOpenFullScreenConsent: () -> Unit,
    onOpenBatterySettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    AlarmScaffold(title = stringResource(Res.string.title_alarms), onBack = onBack, modifier = modifier) {
        Column(
            modifier = Modifier
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = if (state.permissions.exactGranted) {
                    stringResource(Res.string.alarms_exact)
                } else {
                    stringResource(Res.string.alarms_inexact)
                },
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.testTag("alarm_capability"),
            )
            if (!state.permissions.exactGranted) {
                Button(onClick = onOpenExactConsent, modifier = Modifier.heightIn(min = 48.dp).testTag("open_exact_consent")) {
                    Text(stringResource(Res.string.alarms_open_exact))
                }
            }
            if (state.atLimit) {
                Text(stringResource(Res.string.alarms_limit), color = MaterialTheme.colorScheme.error)
            }
            Button(
                onClick = onAdd,
                enabled = !state.atLimit,
                modifier = Modifier.heightIn(min = 48.dp).testTag("add_alarm"),
            ) {
                Text(stringResource(Res.string.alarms_add))
            }
            if (state.alarms.isEmpty()) {
                Text(stringResource(Res.string.alarms_empty), style = MaterialTheme.typography.bodyLarge)
            }
            state.alarms.forEach { alarm ->
                AlarmRow(alarm, onToggle, onEdit, onDelete)
            }
            AlarmStatusSection(
                state,
                onOpenNotificationSettings,
                onOpenFullScreenConsent,
                onOpenBatterySettings,
            )
        }
    }
}

@Composable
private fun AlarmRow(
    alarm: AlarmRowUi,
    onToggle: (String, Boolean) -> Unit,
    onEdit: (String) -> Unit,
    onDelete: (String) -> Unit,
) {
    Column(modifier = Modifier.fillMaxWidth().testTag("alarm_" + alarm.id), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    alarm.clock,
                    style = clockTextStyle(MaterialTheme.typography.headlineSmall),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(alarm.label, style = MaterialTheme.typography.bodyLarge)
                Text(alarm.repeat, style = MaterialTheme.typography.bodyMedium)
            }
            Switch(
                checked = alarm.enabled,
                onCheckedChange = { onToggle(alarm.id, it) },
                modifier = Modifier.testTag("toggle_" + alarm.id),
            )
        }
        if (alarm.enabled && alarm.nextTrigger != null) {
            Text(stringResource(Res.string.alarms_next, alarm.nextTrigger))
        } else {
            Text(stringResource(Res.string.alarms_disabled))
        }
        Row {
            TextButton(onClick = { onEdit(alarm.id) }, modifier = Modifier.heightIn(min = 48.dp)) {
                Text(stringResource(Res.string.alarms_edit))
            }
            TextButton(onClick = { onDelete(alarm.id) }, modifier = Modifier.heightIn(min = 48.dp).testTag("delete_" + alarm.id)) {
                Text(stringResource(Res.string.alarms_delete))
            }
        }
    }
}

@Composable
private fun AlarmStatusSection(
    state: AlarmsUiState,
    onOpenNotificationSettings: () -> Unit,
    onOpenFullScreenConsent: () -> Unit,
    onOpenBatterySettings: () -> Unit,
) {
    Text(stringResource(Res.string.alarms_status), style = MaterialTheme.typography.titleMedium, modifier = Modifier.testTag("alarm_status"))
    Text(
        if (state.permissions.notificationsEnabled) {
            stringResource(Res.string.alarms_notifications_on)
        } else {
            stringResource(Res.string.alarms_notifications_off)
        },
    )
    if (!state.permissions.notificationsEnabled) {
        Button(onClick = onOpenNotificationSettings, modifier = Modifier.heightIn(min = 48.dp)) {
            Text(stringResource(Res.string.alarms_open_notifications))
        }
    }
    Text(
        if (state.permissions.fullScreenIntentAllowed) {
            stringResource(Res.string.alarms_fullscreen_on)
        } else {
            stringResource(Res.string.alarms_fullscreen_off)
        },
    )
    if (!state.permissions.fullScreenIntentAllowed) {
        Button(onClick = onOpenFullScreenConsent, modifier = Modifier.heightIn(min = 48.dp).testTag("open_fullscreen_consent")) {
            Text(stringResource(Res.string.alarms_open_fullscreen))
        }
    }
    Text(
        if (state.permissions.batteryUnrestricted) {
            stringResource(Res.string.alarms_battery_ok)
        } else {
            stringResource(Res.string.alarms_battery_restricted)
        },
    )
    if (!state.permissions.batteryUnrestricted) {
        Button(onClick = onOpenBatterySettings, modifier = Modifier.heightIn(min = 48.dp)) {
            Text(stringResource(Res.string.alarms_open_battery))
        }
    }
}
