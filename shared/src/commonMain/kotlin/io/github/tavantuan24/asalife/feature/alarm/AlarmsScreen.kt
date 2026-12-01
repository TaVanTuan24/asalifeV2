package io.github.tavantuan24.asalife.feature.alarm

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.lazy.items
import io.github.tavantuan24.asalife.app.components.AsaMotionSpec
import io.github.tavantuan24.asalife.app.components.rememberMotionOn
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import io.github.tavantuan24.asalife.app.components.AsaMessageTone
import io.github.tavantuan24.asalife.app.components.AsaPrimaryButton
import io.github.tavantuan24.asalife.app.components.AsaStatusMessage
import io.github.tavantuan24.asalife.app.components.AsaTextButton
import io.github.tavantuan24.asalife.app.components.TimeScreenScaffold
import io.github.tavantuan24.asalife.app.theme.AsaShapes
import io.github.tavantuan24.asalife.app.theme.AsaSpacing
import io.github.tavantuan24.asalife.app.theme.Wp4Layout
import io.github.tavantuan24.asalife.art.AsaSpritePreview
import io.github.tavantuan24.asalife.resources.Res
import io.github.tavantuan24.asalife.resources.alarm_list_all
import io.github.tavantuan24.asalife.resources.alarm_trial
import io.github.tavantuan24.asalife.resources.icon_alarm_256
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
import org.jetbrains.compose.resources.painterResource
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
    // A problem sits under the next alarm, where it matters; an all-clear waits at the end.
    val capabilityFirst = alarmCapability(state.permissions) != AlarmCapability.OK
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
            }
        },
    ) { padding ->
        val motionOn = rememberMotionOn()
        LazyColumn(
            // The list ends above the pinned buttons, so a status row in the middle never scrolls under them.
            modifier = Modifier
                .fillMaxSize()
                .padding(start = AsaSpacing.md, end = AsaSpacing.md, bottom = padding.calculateBottomPadding())
                .testTag("alarm_list"),
            contentPadding = PaddingValues(top = padding.calculateTopPadding() + AsaSpacing.xs, bottom = AsaSpacing.xs),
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
                item { NextAlarmCard(next) }
            }
            if (state.supported && capabilityFirst) capability()
            if (state.supported && state.alarms.isEmpty() && !state.loading && !state.loadError) {
                item { EmptyAlarmCard() }
            }
            if (state.alarms.isNotEmpty()) {
                item {
                    Text(
                        stringResource(Res.string.alarm_list_all),
                        style = MaterialTheme.typography.titleLarge,
                        modifier = Modifier.padding(top = AsaSpacing.xs).semantics { heading() },
                    )
                }
            }
            // Keyed: an added, removed or re-sorted alarm slides and fades instead of the list jumping.
            items(state.alarms, key = { it.id }) { alarm ->
                Box(
                    Modifier.animateItem(
                        fadeInSpec = if (motionOn) tween(AsaMotionSpec.STANDARD) else null,
                        placementSpec = if (motionOn) tween(AsaMotionSpec.STANDARD, easing = AsaMotionSpec.Easing) else null,
                        fadeOutSpec = if (motionOn) tween(AsaMotionSpec.QUICK) else null,
                    ),
                ) {
                    AlarmRow(alarm, state.supported, onToggle, onEdit)
                }
            }
            if (state.supported && onTrial != null) {
                item {
                    AsaTextButton(
                        label = stringResource(Res.string.alarm_trial),
                        onClick = onTrial,
                        enabled = !state.atLimit && !state.loading,
                        modifier = Modifier.fillMaxWidth().testTag("trial_alarm"),
                    )
                }
            }
            if (state.supported && !capabilityFirst) capability()
        }
    }
}

@Composable
private fun NextAlarmCard(next: AlarmRowUi) {
    val scheme = MaterialTheme.colorScheme
    val regularText = LocalDensity.current.fontScale < 1.5f
    BoxWithConstraints(
        Modifier
            .fillMaxWidth()
            .clip(HeroShape)
            .background(Brush.horizontalGradient(listOf(scheme.primaryContainer, scheme.tertiaryContainer)))
            .semantics(mergeDescendants = true) {}
            .testTag("alarm_next_summary"),
    ) {
        val showAsa = regularText && maxWidth >= 300.dp
        Row(
            modifier = Modifier.fillMaxWidth().padding(AsaSpacing.lg),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(AsaSpacing.sm),
        ) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(AsaSpacing.xxs)) {
                Text(
                    stringResource(Res.string.wp4_alarm_next_heading),
                    style = MaterialTheme.typography.labelLarge,
                    color = scheme.onPrimaryContainer,
                )
                Text(next.clock, style = MaterialTheme.typography.displayLarge, color = scheme.onPrimaryContainer)
                Text(next.label, style = MaterialTheme.typography.titleMedium, color = scheme.onPrimaryContainer)
                next.nextTrigger?.let { date ->
                    Text(date, style = MaterialTheme.typography.bodySmall, color = scheme.onPrimaryContainer)
                }
            }
            if (showAsa) {
                Box(Modifier.size(104.dp), contentAlignment = Alignment.Center) {
                    val backdrop = scheme.onPrimaryContainer
                    Canvas(Modifier.matchParentSize()) {
                        drawCircle(backdrop.copy(alpha = 0.08f), radius = size.minDimension * 0.42f)
                        drawCircle(backdrop.copy(alpha = 0.20f), style = Stroke(1.dp.toPx()))
                    }
                    AsaSpritePreview(
                        resourceName = "chibi_default_idle_6f_384",
                        modifier = Modifier.size(100.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun EmptyAlarmCard() {
    val scheme = MaterialTheme.colorScheme
    Surface(
        modifier = Modifier.fillMaxWidth().testTag("alarm_empty"),
        shape = HeroShape,
        color = scheme.surface,
        border = BorderStroke(1.dp, scheme.outlineVariant),
    ) {
        Column(
            Modifier.padding(AsaSpacing.lg),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(AsaSpacing.sm),
        ) {
            Box(
                Modifier.size(88.dp).clip(CircleShape).background(scheme.primaryContainer),
                contentAlignment = Alignment.Center,
            ) {
                Image(
                    painter = painterResource(Res.drawable.icon_alarm_256),
                    contentDescription = null,
                    modifier = Modifier.size(62.dp),
                )
            }
            Text(
                stringResource(Res.string.wp4_alarm_empty),
                style = MaterialTheme.typography.titleLarge,
                textAlign = TextAlign.Center,
                modifier = Modifier.semantics { heading() },
            )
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
    val largeText = LocalDensity.current.fontScale >= 1.5f
    val scheme = MaterialTheme.colorScheme
    val switchLabel = stringResource(Res.string.wp4_switch_label, alarm.clock, alarm.label)
    val stateLabel = stringResource(if (alarm.enabled) Res.string.wp4_on else Res.string.wp4_off)
    val padding = Modifier.padding(start = AsaSpacing.md, end = AsaSpacing.sm, top = AsaSpacing.sm, bottom = AsaSpacing.sm)
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = AsaShapes.card,
        // Switching an alarm on or off brightens or dims its card gradually.
        color = animateColorAsState(
            if (alarm.enabled) scheme.surface else scheme.surfaceVariant,
            AsaMotionSpec.spec(rememberMotionOn()),
            label = "alarm_card",
        ).value,
        border = BorderStroke(1.dp, scheme.outlineVariant),
    ) {
        if (largeText) {
            Column(padding) {
                EditBlock(alarm, onEdit, largeText, Modifier.fillMaxWidth())
                SwitchBlock(alarm, supported, switchLabel, stateLabel, onToggle, Modifier.align(Alignment.End))
            }
        } else {
            Row(padding, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(AsaSpacing.sm)) {
                EditBlock(alarm, onEdit, largeText, Modifier.weight(1f))
                SwitchBlock(alarm, supported, switchLabel, stateLabel, onToggle)
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun EditBlock(alarm: AlarmRowUi, onEdit: (String) -> Unit, largeText: Boolean, modifier: Modifier) {
    val scheme = MaterialTheme.colorScheme
    val ink = if (alarm.enabled) scheme.onSurface else scheme.onSurfaceVariant
    FlowRow(
        modifier
            .heightIn(min = 48.dp)
            .clickable(role = Role.Button) { onEdit(alarm.id) }
            .testTag("alarm_" + alarm.id),
        maxItemsInEachRow = if (largeText) 1 else 2,
        horizontalArrangement = Arrangement.spacedBy(AsaSpacing.sm),
        verticalArrangement = Arrangement.spacedBy(AsaSpacing.xxs),
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        Text(alarm.clock, style = MaterialTheme.typography.headlineMedium, color = if (alarm.enabled) scheme.primary else ink)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(AsaSpacing.xxs)) {
            Text(alarm.label, style = MaterialTheme.typography.titleMedium, color = ink)
            Text(alarm.repeat, style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant)
            if (alarm.enabled) {
                alarm.nextTrigger?.let { date ->
                    Text(date, style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant)
                }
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
    modifier: Modifier = Modifier,
) {
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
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
