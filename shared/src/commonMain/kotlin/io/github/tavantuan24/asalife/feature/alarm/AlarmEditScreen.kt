package io.github.tavantuan24.asalife.feature.alarm

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedIconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import io.github.tavantuan24.asalife.app.components.AsaCard
import io.github.tavantuan24.asalife.app.components.AsaChoiceChip
import io.github.tavantuan24.asalife.app.components.AsaMessageTone
import io.github.tavantuan24.asalife.app.components.AsaPrimaryButton
import io.github.tavantuan24.asalife.app.components.AsaStatusMessage
import io.github.tavantuan24.asalife.app.components.AsaWeekdayPicker
import io.github.tavantuan24.asalife.app.components.TimeScreenScaffold
import io.github.tavantuan24.asalife.app.theme.AsaSpacing
import io.github.tavantuan24.asalife.app.theme.Wp4Layout
import io.github.tavantuan24.asalife.art.AsaSpritePreview
import io.github.tavantuan24.asalife.domain.alarm.AsaRingKind
import io.github.tavantuan24.asalife.domain.alarm.WeekdayMask
import io.github.tavantuan24.asalife.domain.model.AlarmDraft
import io.github.tavantuan24.asalife.domain.model.AsaWakeUp
import io.github.tavantuan24.asalife.app.components.talkBackEnabled
import io.github.tavantuan24.asalife.resources.Res
import io.github.tavantuan24.asalife.app.components.ToggleRow
import io.github.tavantuan24.asalife.resources.alarm_challenge_help
import io.github.tavantuan24.asalife.resources.alarm_challenge_label
import io.github.tavantuan24.asalife.resources.alarm_asa_remind_hint_all
import io.github.tavantuan24.asalife.resources.alarm_asa_remind_hint_some
import io.github.tavantuan24.asalife.resources.alarm_asa_wake_up_help
import io.github.tavantuan24.asalife.resources.alarm_asa_wake_up_label
import io.github.tavantuan24.asalife.resources.alarm_weather_city_help
import io.github.tavantuan24.asalife.resources.alarm_weather_city_label
import io.github.tavantuan24.asalife.resources.alarm_repeat_everyday
import io.github.tavantuan24.asalife.resources.alarm_repeat_weekend
import io.github.tavantuan24.asalife.resources.alarms_label
import io.github.tavantuan24.asalife.resources.alarms_repeat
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
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

private const val WEEKDAYS = WeekdayMask.MONDAY or WeekdayMask.TUESDAY or WeekdayMask.WEDNESDAY or
    WeekdayMask.THURSDAY or WeekdayMask.FRIDAY
private const val WEEKEND = WeekdayMask.SATURDAY or WeekdayMask.SUNDAY
private const val EVERY_DAY = WEEKDAYS or WEEKEND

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
    /** How the draft would ring on its days, from the user's schedule. */
    ringPreview: (AlarmDraft) -> Set<AsaRingKind> = { emptySet() },
    onOpenNotificationSettings: () -> Unit = {},
) {
    val draft = state.draft
    val busy = state.saving || state.deleting
    TimeScreenScaffold(
        title = stringResource(Res.string.wp4_edit_alarm),
        onBack = onBack,
        modifier = modifier,
        actions = {
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(AsaSpacing.sm),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (!state.creating) DeleteButton(onDelete, enabled = !busy)
                AsaPrimaryButton(
                    label = stringResource(Res.string.wp4_save_alarm),
                    onClick = onSave,
                    enabled = !busy,
                    loading = state.saving,
                    modifier = Modifier.weight(1f).testTag("save_alarm"),
                )
            }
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
                if (state.supported && alarmCapability(state.permissions) == AlarmCapability.SILENT) {
                    SilentAlarmCard(onOpenNotificationSettings)
                }
                AsaCard(Modifier.fillMaxWidth()) {
                    AlarmTimePicker(
                        value = state.timeInput,
                        onValueChange = onTimeInput,
                        enabled = !busy,
                        preferNumeric = preferNumeric,
                        wheel = true,
                    )
                    state.draftNextTrigger?.let { next ->
                        Text(
                            stringResource(Res.string.wp4_alarm_next_editor) + " · " + next,
                            style = MaterialTheme.typography.bodyLarge,
                            modifier = Modifier.padding(top = AsaSpacing.xs).testTag("alarm_next_trigger"),
                        )
                    }
                }
                AsaCard(Modifier.fillMaxWidth()) {
                    RepeatSection(draft, onChange, enabled = !busy)
                }
                AsaCard(Modifier.fillMaxWidth()) {
                    OutlinedTextField(
                        value = draft.label,
                        onValueChange = { onChange(draft.copy(label = it)) },
                        label = { Text(stringResource(Res.string.alarms_label)) },
                        supportingText = { Text(stringResource(Res.string.wp4_label_limit)) },
                        modifier = Modifier.fillMaxWidth().testTag("alarm_label"),
                    )
                }
                if (showChallenge) {
                    AsaCard(Modifier.fillMaxWidth()) {
                        ChallengeSection(draft.dismissChallenge) { if (!busy) onChange(draft.copy(dismissChallenge = it)) }
                    }
                }
                AsaCard(Modifier.fillMaxWidth()) {
                    val kinds = remember(draft.hour, draft.minute, draft.weekdays, ringPreview) { ringPreview(draft) }
                    WakeUpSection(draft.asaWakeUp, kinds, enabled = !busy) { onChange(draft.copy(asaWakeUp = it)) }
                }
                state.message?.let { code ->
                    AsaStatusMessage(
                        text = alarmEditMessage(code),
                        tone = AsaMessageTone.Error,
                        announce = true,
                        modifier = Modifier.testTag("alarm_save_error"),
                    )
                }
            }
        }
    }
}

/** Common patterns in one tap, then the days themselves. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun RepeatSection(draft: AlarmDraft, onChange: (AlarmDraft) -> Unit, enabled: Boolean) {
    Column(verticalArrangement = Arrangement.spacedBy(AsaSpacing.sm)) {
        Text(
            stringResource(Res.string.alarms_repeat),
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.semantics { heading() },
        )
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(AsaSpacing.xs),
            verticalArrangement = Arrangement.spacedBy(AsaSpacing.xs),
        ) {
            listOf(
                Triple(Res.string.wp4_once, 0, "alarm_once"),
                Triple(Res.string.wp4_weekday_preset, WEEKDAYS, "alarm_weekday_preset"),
                Triple(Res.string.alarm_repeat_everyday, EVERY_DAY, "alarm_everyday"),
                Triple(Res.string.alarm_repeat_weekend, WEEKEND, "alarm_weekend"),
            ).forEach { (label: StringResource, mask, tag) ->
                AsaChoiceChip(
                    label = stringResource(label),
                    selected = draft.weekdays == mask,
                    enabled = enabled,
                    onClick = { onChange(draft.copy(weekdays = mask)) },
                    modifier = Modifier.testTag(tag),
                )
            }
        }
        AsaWeekdayPicker(
            mask = draft.weekdays,
            onChange = { onChange(draft.copy(weekdays = it)) },
            enabled = enabled,
            dayTagPrefix = "alarm_weekday",
        )
    }
}

@Composable
private fun ChallengeSection(checked: Boolean, onChange: (Boolean) -> Unit) {
    // At large text Asa would squeeze the words, so she steps aside.
    val showAsa = LocalDensity.current.fontScale < 1.5f
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(AsaSpacing.sm)) {
        if (showAsa) {
            AsaSpritePreview(
                resourceName = "chibi_default_idle_6f_384",
                modifier = Modifier.size(64.dp).clearAndSetSemantics { },
            )
        }
        Column(Modifier.weight(1f)) {
            ToggleRow(Res.string.alarm_challenge_label, checked, "alarm_challenge", onChange)
            Text(
                stringResource(Res.string.alarm_challenge_help),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/** Asa says the time, today's schedule, the weather and what to wear. */
@Composable
private fun WakeUpSection(value: AsaWakeUp, kinds: Set<AsaRingKind>, enabled: Boolean, onChange: (AsaWakeUp) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(AsaSpacing.xs)) {
        ToggleRow(Res.string.alarm_asa_wake_up_label, value.enabled, "alarm_asa_wake_up", onChange = {
            if (enabled) onChange(value.copy(enabled = it))
        })
        Text(
            stringResource(Res.string.alarm_asa_wake_up_help),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (value.enabled && AsaRingKind.REMIND in kinds) {
            Text(
                stringResource(
                    if (kinds.size == 1) Res.string.alarm_asa_remind_hint_all else Res.string.alarm_asa_remind_hint_some,
                ),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.testTag("alarm_asa_remind_hint"),
            )
        }
        if (value.enabled) {
            OutlinedTextField(
                value = value.weatherCity,
                onValueChange = { onChange(value.copy(weatherCity = it.take(AsaWakeUp.MAX_CITY_LENGTH))) },
                label = { Text(stringResource(Res.string.alarm_weather_city_label)) },
                supportingText = { Text(stringResource(Res.string.alarm_weather_city_help)) },
                singleLine = true,
                enabled = enabled,
                modifier = Modifier.fillMaxWidth().testTag("alarm_weather_city"),
            )
        }
    }
}

@Composable
private fun DeleteButton(onClick: () -> Unit, enabled: Boolean) {
    val label = stringResource(Res.string.wp4_delete_alarm)
    val tint = if (enabled) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
    OutlinedIconButton(
        onClick = onClick,
        enabled = enabled,
        border = BorderStroke(2.dp, tint.copy(alpha = 0.5f)),
        modifier = Modifier
            .size(56.dp)
            .semantics { contentDescription = label }
            .testTag("delete_alarm"),
    ) {
        // A bin: lid, handle and body.
        Canvas(Modifier.size(22.dp)) {
            val w = size.width
            val h = size.height
            val stroke = 2.dp.toPx()
            drawLine(tint, Offset(w * 0.12f, h * 0.26f), Offset(w * 0.88f, h * 0.26f), stroke, StrokeCap.Round)
            drawLine(tint, Offset(w * 0.38f, h * 0.26f), Offset(w * 0.38f, h * 0.1f), stroke, StrokeCap.Round)
            drawLine(tint, Offset(w * 0.38f, h * 0.1f), Offset(w * 0.62f, h * 0.1f), stroke, StrokeCap.Round)
            drawLine(tint, Offset(w * 0.62f, h * 0.1f), Offset(w * 0.62f, h * 0.26f), stroke, StrokeCap.Round)
            val body = androidx.compose.ui.graphics.Path().apply {
                moveTo(w * 0.22f, h * 0.26f)
                lineTo(w * 0.28f, h * 0.92f)
                lineTo(w * 0.72f, h * 0.92f)
                lineTo(w * 0.78f, h * 0.26f)
            }
            drawPath(body, tint, style = Stroke(stroke, cap = StrokeCap.Round))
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
