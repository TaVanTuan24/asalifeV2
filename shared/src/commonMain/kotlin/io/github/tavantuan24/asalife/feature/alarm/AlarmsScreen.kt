package io.github.tavantuan24.asalife.feature.alarm

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import io.github.tavantuan24.asalife.app.components.AsaMessageTone
import io.github.tavantuan24.asalife.app.components.AsaPrimaryButton
import io.github.tavantuan24.asalife.app.components.AsaSecondaryButton
import io.github.tavantuan24.asalife.app.components.AsaStatusMessage
import io.github.tavantuan24.asalife.app.components.TimeScreenScaffold
import io.github.tavantuan24.asalife.app.theme.AsaSpacing
import io.github.tavantuan24.asalife.app.theme.Wp4Layout
import io.github.tavantuan24.asalife.resources.Res
import io.github.tavantuan24.asalife.resources.alarm_trial
import io.github.tavantuan24.asalife.resources.alarms_disabled
import io.github.tavantuan24.asalife.resources.title_alarms
import io.github.tavantuan24.asalife.resources.wp4_add_alarm
import io.github.tavantuan24.asalife.resources.wp4_alarm_deleted
import io.github.tavantuan24.asalife.resources.wp4_alarm_empty
import io.github.tavantuan24.asalife.resources.wp4_alarm_first
import io.github.tavantuan24.asalife.resources.wp4_invalid_time
import io.github.tavantuan24.asalife.resources.wp4_alarm_limit
import io.github.tavantuan24.asalife.resources.wp4_alarm_load_failed
import io.github.tavantuan24.asalife.resources.wp4_alarm_next_heading
import io.github.tavantuan24.asalife.resources.wp4_alarm_unsupported
import io.github.tavantuan24.asalife.resources.wp4_label_too_long
import io.github.tavantuan24.asalife.resources.wp4_loading
import io.github.tavantuan24.asalife.resources.wp4_off
import io.github.tavantuan24.asalife.resources.wp4_on
import io.github.tavantuan24.asalife.resources.wp4_save_failed
import io.github.tavantuan24.asalife.resources.wp4_schedule_retry
import io.github.tavantuan24.asalife.resources.wp4_switch_label
import io.github.tavantuan24.asalife.resources.retry
import org.jetbrains.compose.resources.stringResource

@Composable
fun AlarmsScreen(
    state: AlarmsUiState,
    onBack: () -> Unit,
    onAdd: () -> Unit,
    onToggle: (String, Boolean) -> Unit,
    onEdit: (String) -> Unit,
    onOpenExactConsent: () -> Unit,
    onOpenNotificationSettings: () -> Unit,
    onOpenFullScreenConsent: () -> Unit,
    onOpenBatterySettings: () -> Unit,
    onRetry: () -> Unit = {},
    modifier: Modifier = Modifier,
    onTrial: (() -> Unit)? = null,
) {
    val next = state.alarms.firstOrNull { it.id == state.nextAlarmId }
    var capabilityExpanded by rememberSaveable { mutableStateOf(false) }
    TimeScreenScaffold(
        title = stringResource(Res.string.title_alarms),
        onBack = onBack,
        modifier = modifier,
        actions = {
            if (state.supported) {
                AsaPrimaryButton(
                    label = if (state.alarms.isEmpty()) stringResource(Res.string.wp4_alarm_first) else stringResource(Res.string.wp4_add_alarm),
                    onClick = onAdd,
                    enabled = !state.atLimit && !state.loading,
                    modifier = Modifier.fillMaxWidth().testTag("add_alarm"),
                )
                if (onTrial != null) {
                    AsaSecondaryButton(
                        label = stringResource(Res.string.alarm_trial),
                        onClick = onTrial,
                        enabled = !state.atLimit && !state.loading,
                        modifier = Modifier.fillMaxWidth().testTag("trial_alarm"),
                    )
                }
            }
        },
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(horizontal = AsaSpacing.md).testTag("alarm_list"),
            contentPadding = padding,
            verticalArrangement = Arrangement.spacedBy(Wp4Layout.rowGap),
        ) {
            if (!state.supported) {
                item {
                    AsaStatusMessage(stringResource(Res.string.wp4_alarm_unsupported), AsaMessageTone.Info, modifier = Modifier.testTag("alarm_unsupported"))
                }
            }
            if (state.loading) {
                item { Text(stringResource(Res.string.wp4_loading), modifier = Modifier.testTag("alarm_loading")) }
            }
            if (state.loadError) {
                item {
                    Column {
                        AsaStatusMessage(stringResource(Res.string.wp4_alarm_load_failed), AsaMessageTone.Error, announce = true, modifier = Modifier.testTag("alarm_load_error"))
                        AsaPrimaryButton(stringResource(Res.string.retry), onRetry, Modifier.testTag("alarm_retry"))
                    }
                }
            }
            state.message?.let { code ->
                item {
                    AsaStatusMessage(alarmMessage(code), AsaMessageTone.Error, announce = true, modifier = Modifier.testTag("alarm_save_error"))
                }
            }
            if (state.atLimit) {
                item { Text(stringResource(Res.string.wp4_alarm_limit), style = MaterialTheme.typography.bodyLarge) }
            }
            if (next != null) {
                item {
                    Column(Modifier.testTag("alarm_next_summary")) {
                        Text(stringResource(Res.string.wp4_alarm_next_heading), style = MaterialTheme.typography.titleLarge)
                        Text((next.nextTrigger ?: next.clock) + " · " + next.label, style = MaterialTheme.typography.bodyLarge)
                    }
                }
            }
            if (state.supported && state.alarms.isEmpty() && !state.loadError) {
                item { Text(stringResource(Res.string.wp4_alarm_empty), style = MaterialTheme.typography.bodyLarge, modifier = Modifier.testTag("alarm_empty")) }
            }
            items(state.alarms.size) { index ->
                AlarmRow(state.alarms[index], state.supported, onToggle, onEdit)
            }
            if (state.supported) {
                alarmCapabilityItems(
                    permissions = state.permissions,
                    expanded = capabilityExpanded,
                    onToggle = { capabilityExpanded = !capabilityExpanded },
                    onExact = onOpenExactConsent,
                    onNotifications = onOpenNotificationSettings,
                    onFullScreen = onOpenFullScreenConsent,
                    onBattery = onOpenBatterySettings,
                )
            }
        }
    }
}

@Composable
private fun AlarmRow(
    alarm: AlarmRowUi,
    supported: Boolean,
    onToggle: (String, Boolean) -> Unit,
    onEdit: (String) -> Unit,
) {
    val wide = LocalDensity.current.fontScale >= 2f
    val switchLabel = stringResource(Res.string.wp4_switch_label, alarm.clock, alarm.label)
    val stateLabel = if (alarm.enabled) stringResource(Res.string.wp4_on) else stringResource(Res.string.wp4_off)
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        if (wide) {
            EditBlock(alarm, onEdit)
            SwitchBlock(alarm, supported, switchLabel, stateLabel, onToggle)
        } else {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(AsaSpacing.sm)) {
                EditBlock(alarm, onEdit, Modifier.weight(1f))
                SwitchBlock(alarm, supported, switchLabel, stateLabel, onToggle)
            }
        }
        Text(
            text = if (alarm.enabled && alarm.nextTrigger != null) alarm.nextTrigger else stringResource(Res.string.alarms_disabled),
            style = MaterialTheme.typography.bodyMedium,
        )
    }
}

@Composable
private fun EditBlock(alarm: AlarmRowUi, onEdit: (String) -> Unit, modifier: Modifier = Modifier) {
    Column(
        modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clickable { onEdit(alarm.id) }
            .testTag("alarm_" + alarm.id),
    ) {
        Text(alarm.clock, style = MaterialTheme.typography.headlineLarge)
        Text(alarm.label, style = MaterialTheme.typography.titleMedium)
        Text(alarm.repeat, style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
private fun SwitchBlock(
    alarm: AlarmRowUi,
    supported: Boolean,
    switchLabel: String,
    stateLabel: String,
    onToggle: (String, Boolean) -> Unit,
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(stateLabel, style = MaterialTheme.typography.labelLarge)
        Switch(
            checked = alarm.enabled,
            onCheckedChange = { if (supported) onToggle(alarm.id, it) },
            enabled = supported,
            modifier = Modifier
                .heightIn(min = 48.dp)
                .testTag("toggle_" + alarm.id)
                .semantics {
                    contentDescription = switchLabel
                    stateDescription = stateLabel
                },
        )
    }
}

@Composable
private fun alarmMessage(code: String): String = when (code) {
    "limit" -> stringResource(Res.string.wp4_alarm_limit)
    "invalid_time" -> stringResource(Res.string.wp4_invalid_time)
    "label" -> stringResource(Res.string.wp4_label_too_long)
    "deleted" -> stringResource(Res.string.wp4_alarm_deleted)
    "schedule_failed" -> stringResource(Res.string.wp4_schedule_retry)
    else -> stringResource(Res.string.wp4_save_failed)
}
