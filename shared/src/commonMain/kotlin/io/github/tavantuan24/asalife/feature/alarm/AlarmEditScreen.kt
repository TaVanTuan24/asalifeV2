package io.github.tavantuan24.asalife.feature.alarm

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import io.github.tavantuan24.asalife.app.components.AsaMessageTone
import io.github.tavantuan24.asalife.app.components.AsaPrimaryButton
import io.github.tavantuan24.asalife.app.components.AsaStatusMessage
import io.github.tavantuan24.asalife.app.components.AsaTextButton
import io.github.tavantuan24.asalife.app.components.AsaWeekdayPicker
import io.github.tavantuan24.asalife.app.components.TimeScreenScaffold
import io.github.tavantuan24.asalife.app.theme.AsaSpacing
import io.github.tavantuan24.asalife.app.theme.Wp4Layout
import io.github.tavantuan24.asalife.domain.model.AlarmDraft
import io.github.tavantuan24.asalife.domain.model.AsaWakeUp
import io.github.tavantuan24.asalife.feature.schedule.talkBackEnabled
import io.github.tavantuan24.asalife.resources.Res
import io.github.tavantuan24.asalife.feature.settings.ToggleRow
import io.github.tavantuan24.asalife.resources.alarm_challenge_help
import io.github.tavantuan24.asalife.resources.alarm_challenge_label
import io.github.tavantuan24.asalife.resources.alarm_asa_wake_up_help
import io.github.tavantuan24.asalife.resources.alarm_asa_wake_up_label
import io.github.tavantuan24.asalife.resources.alarm_weather_city_help
import io.github.tavantuan24.asalife.resources.alarm_weather_city_label
import io.github.tavantuan24.asalife.resources.alarms_label
import io.github.tavantuan24.asalife.resources.wp4_delete_alarm
import io.github.tavantuan24.asalife.resources.wp4_edit_alarm
import io.github.tavantuan24.asalife.resources.wp4_label_limit
import io.github.tavantuan24.asalife.resources.wp4_once
import io.github.tavantuan24.asalife.resources.wp4_save_alarm
import io.github.tavantuan24.asalife.resources.wp4_weekday_preset
import io.github.tavantuan24.asalife.resources.wp4_alarm_next_editor
import io.github.tavantuan24.asalife.resources.wp4_alarm_deleted
import io.github.tavantuan24.asalife.resources.wp4_alarm_limit
import io.github.tavantuan24.asalife.resources.wp4_invalid_time
import io.github.tavantuan24.asalife.resources.wp4_label_too_long
import io.github.tavantuan24.asalife.resources.wp4_save_failed
import io.github.tavantuan24.asalife.resources.wp4_schedule_retry
import org.jetbrains.compose.resources.stringResource

@Composable
fun AlarmEditScreen(
    state: AlarmsUiState,
    onChange: (AlarmDraft) -> Unit,
    onTimeInput: (AlarmTimeInput) -> Unit,
    onSave: () -> Unit,
    onBack: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
    showChallenge: Boolean = false,
) {
    val draft = state.draft
    val busy = state.saving || state.deleting
    TimeScreenScaffold(
        title = stringResource(Res.string.wp4_edit_alarm),
        onBack = onBack,
        modifier = modifier,
        actions = {
            AsaPrimaryButton(
                label = stringResource(Res.string.wp4_save_alarm),
                onClick = onSave,
                enabled = !busy,
                loading = state.saving,
                modifier = Modifier.fillMaxWidth().testTag("save_alarm"),
            )
        },
    ) { padding ->
        BoxWithConstraints(Modifier.fillMaxSize()) {
            val preferNumeric = maxHeight < Wp4Layout.compactHeight ||
                LocalDensity.current.fontScale >= Wp4Layout.compactFontScale ||
                talkBackEnabled()
            Column(
                Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .verticalScroll(rememberScrollState())
                    .testTag("editor_body_scroll")
                    .padding(AsaSpacing.md),
                verticalArrangement = Arrangement.spacedBy(AsaSpacing.sm),
            ) {
                AlarmTimePicker(
                    value = state.timeInput,
                    onValueChange = onTimeInput,
                    enabled = !busy,
                    preferNumeric = preferNumeric,
                )
                state.draftNextTrigger?.let { next ->
                    Text(
                        stringResource(Res.string.wp4_alarm_next_editor) + " · " + next,
                        style = MaterialTheme.typography.bodyLarge,
                        modifier = Modifier.testTag("alarm_next_trigger"),
                    )
                }
                AsaTextButton(
                    label = stringResource(Res.string.wp4_once),
                    onClick = { onChange(draft.copy(weekdays = 0)) },
                    enabled = !busy,
                    modifier = Modifier.testTag("alarm_once"),
                )
                AsaWeekdayPicker(
                    mask = draft.weekdays,
                    onChange = { onChange(draft.copy(weekdays = it)) },
                    enabled = !busy,
                    dayTagPrefix = "alarm_weekday",
                )
                AsaTextButton(
                    label = stringResource(Res.string.wp4_weekday_preset),
                    onClick = { onChange(draft.copy(weekdays = 31)) },
                    enabled = !busy,
                    modifier = Modifier.testTag("alarm_weekday_preset"),
                )
                OutlinedTextField(
                    value = draft.label,
                    onValueChange = { onChange(draft.copy(label = it)) },
                    label = { Text(stringResource(Res.string.alarms_label)) },
                    supportingText = { Text(stringResource(Res.string.wp4_label_limit)) },
                    modifier = Modifier.fillMaxWidth().testTag("alarm_label"),
                )
                if (showChallenge) {
                    ToggleRow(Res.string.alarm_challenge_label, draft.dismissChallenge, "alarm_challenge") {
                        if (!busy) onChange(draft.copy(dismissChallenge = it))
                    }
                    Text(
                        stringResource(Res.string.alarm_challenge_help),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                ToggleRow(Res.string.alarm_asa_wake_up_label, draft.asaWakeUp.enabled, "alarm_asa_wake_up") {
                    if (!busy) onChange(draft.copy(asaWakeUp = draft.asaWakeUp.copy(enabled = it)))
                }
                Text(
                    stringResource(Res.string.alarm_asa_wake_up_help),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (draft.asaWakeUp.enabled) {
                    OutlinedTextField(
                        value = draft.asaWakeUp.weatherCity,
                        onValueChange = {
                            onChange(draft.copy(asaWakeUp = draft.asaWakeUp.copy(
                                weatherCity = it.take(AsaWakeUp.MAX_CITY_LENGTH),
                            )))
                        },
                        label = { Text(stringResource(Res.string.alarm_weather_city_label)) },
                        supportingText = { Text(stringResource(Res.string.alarm_weather_city_help)) },
                        singleLine = true,
                        enabled = !busy,
                        modifier = Modifier.fillMaxWidth().testTag("alarm_weather_city"),
                    )
                }
                state.message?.let { code ->
                    AsaStatusMessage(
                        text = alarmEditMessage(code),
                        tone = AsaMessageTone.Error,
                        announce = true,
                        modifier = Modifier.testTag("alarm_save_error"),
                    )
                }
                if (!state.creating) {
                    AsaTextButton(
                        label = stringResource(Res.string.wp4_delete_alarm),
                        onClick = onDelete,
                        enabled = !busy,
                        modifier = Modifier.testTag("delete_alarm"),
                    )
                }
            }
        }
    }
}

@Composable
private fun alarmEditMessage(code: String): String = when (code) {
    "invalid_time" -> stringResource(Res.string.wp4_invalid_time)
    "label" -> stringResource(Res.string.wp4_label_too_long)
    "limit" -> stringResource(Res.string.wp4_alarm_limit)
    "schedule_failed" -> stringResource(Res.string.wp4_schedule_retry)
    "deleted" -> stringResource(Res.string.wp4_alarm_deleted)
    else -> stringResource(Res.string.wp4_save_failed)
}
