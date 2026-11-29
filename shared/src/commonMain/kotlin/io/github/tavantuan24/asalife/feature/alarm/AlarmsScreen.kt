package io.github.tavantuan24.asalife.feature.alarm

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import io.github.tavantuan24.asalife.app.components.AsaMessageTone
import io.github.tavantuan24.asalife.app.components.AsaPrimaryButton
import io.github.tavantuan24.asalife.app.components.AsaStatusMessage
import io.github.tavantuan24.asalife.app.components.AsaTextButton
import io.github.tavantuan24.asalife.app.components.TimeScreenScaffold
import io.github.tavantuan24.asalife.app.theme.AsaClay
import io.github.tavantuan24.asalife.app.theme.AsaShapes
import io.github.tavantuan24.asalife.app.theme.AsaSpacing
import io.github.tavantuan24.asalife.app.theme.Wp4Layout
import io.github.tavantuan24.asalife.app.theme.clayLip
import io.github.tavantuan24.asalife.art.AsaSpritePreview
import io.github.tavantuan24.asalife.domain.schedule.ScheduleWeekday
import io.github.tavantuan24.asalife.feature.schedule.scheduleWeekdayShort
import io.github.tavantuan24.asalife.resources.Res
import io.github.tavantuan24.asalife.resources.alarm_list_all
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

private val HeroShape = RoundedCornerShape(28.dp)

@Composable
fun AlarmsScreen(
    state: AlarmsUiState,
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
    val capabilityLevel = alarmCapability(state.permissions)
    val capability: LazyListScope.() -> Unit = {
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
    TimeScreenScaffold(
        title = stringResource(Res.string.title_alarms),
        onBack = null,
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
                    AsaTextButton(
                        label = stringResource(Res.string.alarm_trial),
                        onClick = onTrial,
                        enabled = !state.atLimit && !state.loading,
                        modifier = Modifier.align(Alignment.CenterHorizontally).testTag("trial_alarm"),
                    )
                }
            }
        },
    ) { padding ->
        LazyColumn(
            // The list ends above the pinned buttons, so a status row in the middle never scrolls under them.
            modifier = Modifier
                .fillMaxSize()
                .padding(start = AsaSpacing.md, end = AsaSpacing.md, bottom = padding.calculateBottomPadding())
                .testTag("alarm_list"),
            contentPadding = PaddingValues(top = padding.calculateTopPadding() + AsaSpacing.xs, bottom = AsaSpacing.xs),
            verticalArrangement = Arrangement.spacedBy(Wp4Layout.rowGap),
        ) {
            if (state.supported && capabilityLevel == AlarmCapability.SILENT) capability()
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
                item { NextAlarmCard(next) }
            }
            if (state.supported && capabilityLevel == AlarmCapability.LIMITED) capability()
            if (state.supported && state.alarms.isEmpty() && !state.loadError) {
                item { Text(stringResource(Res.string.wp4_alarm_empty), style = MaterialTheme.typography.bodyLarge, modifier = Modifier.testTag("alarm_empty")) }
            }
            if (state.alarms.isNotEmpty()) {
                item {
                    Text(
                        stringResource(Res.string.alarm_list_all),
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.padding(top = AsaSpacing.xs).semantics { heading() },
                    )
                }
            }
            items(state.alarms.size) { index ->
                AlarmRow(state.alarms[index], state.supported, onToggle, onEdit)
            }
            if (state.supported && capabilityLevel == AlarmCapability.OK) capability()
        }
    }
}

/** The alarm that rings next, big enough to read at a glance, with Asa beside it. */
@Composable
private fun NextAlarmCard(next: AlarmRowUi) {
    val scheme = MaterialTheme.colorScheme
    // At large text Asa would sit under the words, so she steps aside.
    val showAsa = LocalDensity.current.fontScale < 1.5f
    Box(
        Modifier
            .fillMaxWidth()
            .clayLip(AsaClay.lipFor(scheme.primaryContainer), HeroShape)
            .clip(HeroShape)
            .background(scheme.primaryContainer)
            .semantics(mergeDescendants = true) {}
            .testTag("alarm_next_summary"),
    ) {
        if (showAsa) {
            AsaSpritePreview(
                resourceName = "chibi_default_idle_6f_384",
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .offset(x = 16.dp, y = 18.dp)
                    .size(136.dp)
                    .clearAndSetSemantics { },
            )
        }
        Column(
            Modifier.padding(start = 18.dp, top = 16.dp, bottom = 18.dp, end = if (showAsa) 104.dp else 18.dp),
            verticalArrangement = Arrangement.spacedBy(AsaSpacing.xxs),
        ) {
            Text(stringResource(Res.string.wp4_alarm_next_heading), style = MaterialTheme.typography.titleSmall, color = scheme.onPrimaryContainer)
            Text(next.clock, style = MaterialTheme.typography.displayLarge, color = scheme.onPrimaryContainer)
            Text((next.nextTrigger ?: next.clock) + " · " + next.label, style = MaterialTheme.typography.bodyLarge, color = scheme.onPrimaryContainer)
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
    val scheme = MaterialTheme.colorScheme
    val switchLabel = stringResource(Res.string.wp4_switch_label, alarm.clock, alarm.label)
    val stateLabel = if (alarm.enabled) stringResource(Res.string.wp4_on) else stringResource(Res.string.wp4_off)
    // An alarm that is off goes flat and quiet; the state also reads as text under the switch.
    val card = Modifier
        .fillMaxWidth()
        .then(if (alarm.enabled) Modifier.clayLip(scheme.primary.copy(alpha = 0.08f), AsaShapes.card) else Modifier)
        .clip(AsaShapes.card)
        .background(if (alarm.enabled) scheme.surface else scheme.surfaceVariant)
        .padding(start = AsaSpacing.md, end = AsaSpacing.xs, top = AsaSpacing.sm, bottom = AsaSpacing.sm)
    if (wide) {
        Column(card, verticalArrangement = Arrangement.spacedBy(4.dp)) {
            EditBlock(alarm, onEdit)
            SwitchBlock(alarm, supported, switchLabel, stateLabel, onToggle)
        }
    } else {
        Row(card, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(AsaSpacing.sm)) {
            EditBlock(alarm, onEdit, Modifier.weight(1f))
            SwitchBlock(alarm, supported, switchLabel, stateLabel, onToggle)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun EditBlock(alarm: AlarmRowUi, onEdit: (String) -> Unit, modifier: Modifier = Modifier) {
    val ink = if (alarm.enabled) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant
    Column(
        modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clickable { onEdit(alarm.id) }
            .testTag("alarm_" + alarm.id),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(AsaSpacing.sm),
            itemVerticalAlignment = Alignment.CenterVertically,
        ) {
            Text(alarm.clock, style = MaterialTheme.typography.headlineLarge, color = ink)
            Text(alarm.label, style = MaterialTheme.typography.titleMedium, color = ink)
        }
        // Day dots need room; at large text the days read as words.
        if (alarm.weekdays != 0 && LocalDensity.current.fontScale < 1.5f) {
            WeekdayDots(alarm.weekdays, alarm.enabled, Modifier.clearAndSetSemantics { contentDescription = alarm.repeat })
        } else {
            Text(alarm.repeat, style = MaterialTheme.typography.bodyMedium, color = ink)
        }
        Text(
            text = if (alarm.enabled && alarm.nextTrigger != null) alarm.nextTrigger else stringResource(Res.string.alarms_disabled),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun WeekdayDots(mask: Int, enabled: Boolean, modifier: Modifier = Modifier) {
    val scheme = MaterialTheme.colorScheme
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        ScheduleWeekday.entries.forEach { day ->
            val on = mask and day.bit != 0
            val fill = when {
                on && enabled -> scheme.primary
                on -> scheme.outline
                enabled -> scheme.surfaceVariant
                else -> scheme.surface
            }
            Box(Modifier.size(26.dp).clip(CircleShape).background(fill), contentAlignment = Alignment.Center) {
                Text(
                    scheduleWeekdayShort(day),
                    style = MaterialTheme.typography.labelSmall,
                    color = if (on) scheme.onPrimary else scheme.onSurfaceVariant,
                )
            }
        }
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
        Text(stateLabel, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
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
