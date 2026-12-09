package io.github.tavantuan24.asalife.feature.alarm

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import io.github.tavantuan24.asalife.app.components.AsaMessageTone
import io.github.tavantuan24.asalife.app.components.AsaSecondaryButton
import io.github.tavantuan24.asalife.app.components.AsaStatusMessage
import io.github.tavantuan24.asalife.app.components.AsaTextButton
import io.github.tavantuan24.asalife.app.theme.AsaShapes
import io.github.tavantuan24.asalife.app.theme.AsaSpacing
import io.github.tavantuan24.asalife.app.theme.Wp4Layout
import io.github.tavantuan24.asalife.platform.AlarmPermissionSnapshot
import io.github.tavantuan24.asalife.resources.Res
import io.github.tavantuan24.asalife.resources.alarms_battery_ok
import io.github.tavantuan24.asalife.resources.alarms_battery_restricted
import io.github.tavantuan24.asalife.resources.alarms_fullscreen_off
import io.github.tavantuan24.asalife.resources.alarms_fullscreen_on
import io.github.tavantuan24.asalife.resources.alarms_notifications_off
import io.github.tavantuan24.asalife.resources.alarms_notifications_on
import io.github.tavantuan24.asalife.resources.wp4_alarm_exact_help
import io.github.tavantuan24.asalife.resources.wp4_alarm_limited
import io.github.tavantuan24.asalife.resources.wp4_alarm_status
import io.github.tavantuan24.asalife.resources.wp4_battery_action
import io.github.tavantuan24.asalife.resources.wp4_capability_ok
import io.github.tavantuan24.asalife.resources.wp4_exact_off
import io.github.tavantuan24.asalife.resources.wp4_exact_on
import io.github.tavantuan24.asalife.resources.wp4_fullscreen_action
import io.github.tavantuan24.asalife.resources.wp4_notifications_action
import io.github.tavantuan24.asalife.resources.wp9_alarm_silent
import io.github.tavantuan24.asalife.resources.wp9_alarm_silent_action
import org.jetbrains.compose.resources.stringResource

internal fun LazyListScope.alarmCapabilityItems(
    permissions: AlarmPermissionSnapshot,
    expanded: Boolean,
    onToggle: () -> Unit,
    onExact: () -> Unit,
    onNotifications: () -> Unit,
    onFullScreen: () -> Unit,
    onBattery: () -> Unit,
) {
    val level = alarmCapability(permissions)
    item {
        Column(
            Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surface, AsaShapes.card)
                .padding(horizontal = AsaSpacing.sm, vertical = AsaSpacing.xs)
                .testTag("alarm_status"),
        ) {
            AsaStatusMessage(
                text = stringResource(
                    when (level) {
                        AlarmCapability.SILENT -> Res.string.wp9_alarm_silent
                        AlarmCapability.LIMITED -> Res.string.wp4_alarm_limited
                        AlarmCapability.OK -> Res.string.wp4_capability_ok
                    },
                ),
                tone = when (level) {
                    AlarmCapability.SILENT -> AsaMessageTone.Error
                    AlarmCapability.LIMITED -> AsaMessageTone.Warning
                    AlarmCapability.OK -> AsaMessageTone.Success
                },
            )
            if (level == AlarmCapability.SILENT) {
                AsaSecondaryButton(
                    label = stringResource(Res.string.wp9_alarm_silent_action),
                    onClick = onNotifications,
                    modifier = Modifier.fillMaxWidth().testTag("alarm_silent_fix"),
                )
            }
            AsaTextButton(
                label = stringResource(Res.string.wp4_alarm_status),
                onClick = onToggle,
                modifier = Modifier
                    .align(Alignment.End)
                    .heightIn(min = 48.dp)
                    .testTag("alarm_status_toggle")
                    .semantics { stateDescription = if (expanded) "expanded" else "collapsed" },
            )
        }
    }
    if (!expanded) return
    item {
        CapabilityAction(
            status = stringResource(if (permissions.exactGranted) Res.string.wp4_exact_on else Res.string.wp4_exact_off),
            action = stringResource(Res.string.wp4_alarm_exact_help),
            tag = "open_exact_consent",
            onClick = onExact,
        )
    }
    item {
        CapabilityAction(
            status = stringResource(if (permissions.notificationsEnabled) Res.string.alarms_notifications_on else Res.string.alarms_notifications_off),
            action = stringResource(Res.string.wp4_notifications_action),
            tag = "alarm_notifications_action",
            onClick = onNotifications,
        )
    }
    item {
        CapabilityAction(
            status = stringResource(if (permissions.fullScreenIntentAllowed) Res.string.alarms_fullscreen_on else Res.string.alarms_fullscreen_off),
            action = stringResource(Res.string.wp4_fullscreen_action),
            tag = "open_fullscreen_consent",
            onClick = onFullScreen,
        )
    }
    item {
        CapabilityAction(
            status = stringResource(if (permissions.batteryUnrestricted) Res.string.alarms_battery_ok else Res.string.alarms_battery_restricted),
            action = stringResource(Res.string.wp4_battery_action),
            tag = "alarm_battery_action",
            onClick = onBattery,
        )
    }
}

@Composable
private fun CapabilityAction(status: String, action: String, tag: String, onClick: () -> Unit) {
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(Wp4Layout.actionGap)) {
        StatusRow(status)
        AsaSecondaryButton(label = action, onClick = onClick, modifier = Modifier.fillMaxWidth().testTag(tag))
    }
}

@Composable
private fun StatusRow(text: String) {
    Text(text, style = MaterialTheme.typography.bodyLarge)
}

internal enum class AlarmCapability { OK, LIMITED, SILENT }

/**
 * SILENT: without notifications the ring service has no visible notification, so Android mutes its
 * USAGE_ALARM sound as background playback and drops the ring screen (seen on API 37).
 */
internal fun alarmCapability(p: AlarmPermissionSnapshot): AlarmCapability = when {
    !p.notificationsEnabled -> AlarmCapability.SILENT
    !p.exactGranted || !p.fullScreenIntentAllowed -> AlarmCapability.LIMITED
    else -> AlarmCapability.OK
}
