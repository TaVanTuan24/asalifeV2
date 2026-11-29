package io.github.tavantuan24.asalife.feature.alarm

import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import kotlinx.coroutines.flow.drop
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import io.github.tavantuan24.asalife.app.components.AsaChoiceChip
import io.github.tavantuan24.asalife.app.components.AsaPrimaryButton
import io.github.tavantuan24.asalife.app.components.AsaTextButton
import io.github.tavantuan24.asalife.app.theme.Wp4Layout
import io.github.tavantuan24.asalife.resources.Res
import io.github.tavantuan24.asalife.resources.alarm_time_wheel
import io.github.tavantuan24.asalife.resources.wp4_dial_cancel
import io.github.tavantuan24.asalife.resources.wp4_dial_confirm
import io.github.tavantuan24.asalife.resources.wp4_hour
import io.github.tavantuan24.asalife.resources.wp4_minute
import io.github.tavantuan24.asalife.resources.wp4_time_dial
import io.github.tavantuan24.asalife.resources.wp4_time_input
import io.github.tavantuan24.asalife.feature.schedule.talkBackEnabled
import org.jetbrains.compose.resources.stringResource

data class AlarmTimeInput(
    val hourText: String = "07",
    val minuteText: String = "00",
)

internal fun parseAlarmHour(text: String): Int? = parseAlarmField(text, 23)

internal fun parseAlarmMinute(text: String): Int? = parseAlarmField(text, 59)

private fun parseAlarmField(text: String, max: Int): Int? {
    if (text.length !in 1..2 || text.any { it !in '0'..'9' }) return null
    val value = text.toIntOrNull() ?: return null
    return value.takeIf { it in 0..max }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
internal fun AlarmTimePicker(
    value: AlarmTimeInput,
    onValueChange: (AlarmTimeInput) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    preferNumeric: Boolean = false,
    /** Apply dial moves at once and drop confirm/cancel; for forms where closing the picker means done. */
    liveCommit: Boolean = false,
    /** Scroll columns in place of the dial; they always apply at once. */
    wheel: Boolean = false,
    numericOnly: Boolean = false,
) {
    var mode by rememberSaveable { mutableStateOf(if (preferNumeric) "numeric" else "auto") }
    val numeric = numericOnly || when (mode) {
        "numeric" -> true
        "dial" -> false
        else -> preferNumeric || LocalDensity.current.fontScale >= Wp4Layout.compactFontScale || talkBackEnabled()
    }
    Column(modifier, verticalArrangement = Arrangement.spacedBy(Wp4Layout.actionGap)) {
        if (!numericOnly) FlowRow(horizontalArrangement = Arrangement.spacedBy(Wp4Layout.actionGap)) {
            AsaChoiceChip(
                label = stringResource(if (wheel) Res.string.alarm_time_wheel else Res.string.wp4_time_dial),
                selected = !numeric,
                enabled = enabled,
                onClick = { mode = "dial" },
                modifier = Modifier.testTag("alarm_time_dial_mode"),
            )
            AsaChoiceChip(
                label = stringResource(Res.string.wp4_time_input),
                selected = numeric,
                enabled = enabled,
                onClick = { mode = "numeric" },
                modifier = Modifier.testTag("alarm_time_numeric_mode"),
            )
        }
        if (numeric) {
            OutlinedTextField(
                value = value.hourText,
                onValueChange = { onValueChange(value.copy(hourText = it)) },
                enabled = enabled,
                label = { Text(stringResource(Res.string.wp4_hour)) },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.fillMaxWidth().testTag("alarm_hour_input"),
            )
            OutlinedTextField(
                value = value.minuteText,
                onValueChange = { onValueChange(value.copy(minuteText = it)) },
                enabled = enabled,
                label = { Text(stringResource(Res.string.wp4_minute)) },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.fillMaxWidth().testTag("alarm_minute_input"),
            )
        } else if (wheel) {
            AlarmTimeWheel(value, onValueChange, enabled)
        } else {
            val hour = parseAlarmHour(value.hourText) ?: 7
            val minute = parseAlarmMinute(value.minuteText) ?: 0
            val picker = rememberTimePickerState(initialHour = hour, initialMinute = minute, is24Hour = true)
            TimePicker(state = picker, modifier = Modifier.testTag("alarm_time_dial"))
            if (liveCommit) {
                val apply by rememberUpdatedState(onValueChange)
                LaunchedEffect(picker) {
                    snapshotFlow { picker.hour to picker.minute }.drop(1).collect { (h, m) ->
                        apply(AlarmTimeInput(hourText = h.toString().padStart(2, '0'), minuteText = m.toString().padStart(2, '0')))
                    }
                }
            } else {
            AsaPrimaryButton(
                label = stringResource(Res.string.wp4_dial_confirm),
                onClick = {
                    onValueChange(
                        AlarmTimeInput(
                            hourText = picker.hour.toString().padStart(2, '0'),
                            minuteText = picker.minute.toString().padStart(2, '0'),
                        ),
                    )
                },
                enabled = enabled,
                modifier = Modifier.testTag("alarm_time_dial_confirm"),
            )
            AsaTextButton(
                label = stringResource(Res.string.wp4_dial_cancel),
                onClick = { mode = "numeric" },
                enabled = enabled,
            )
            }
        }
    }
}
