package io.github.tavantuan24.asalife.feature.overlay

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import io.github.tavantuan24.asalife.app.theme.AsaSpacing
import io.github.tavantuan24.asalife.domain.overlay.BubbleSize
import io.github.tavantuan24.asalife.resources.Res
import io.github.tavantuan24.asalife.resources.overlay_banner_missing
import io.github.tavantuan24.asalife.resources.overlay_banner_notifications
import io.github.tavantuan24.asalife.resources.overlay_banner_revoked
import io.github.tavantuan24.asalife.resources.overlay_banner_start_failed
import io.github.tavantuan24.asalife.resources.overlay_toggle
import io.github.tavantuan24.asalife.resources.wp7_help
import io.github.tavantuan24.asalife.resources.wp7_help_notification
import io.github.tavantuan24.asalife.resources.wp7_status_starting
import io.github.tavantuan24.asalife.resources.wp7_size_label
import io.github.tavantuan24.asalife.resources.wp7_status_on
import io.github.tavantuan24.asalife.resources.wp7_status_waiting
import org.jetbrains.compose.resources.stringResource

/**
 * Settings for Asa nổi (§6.28). The switch only reads on when the session really started;
 * size and preview work without the overlay permission.
 */
@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
fun FloatingAsaSettingsSection(
    state: FloatingAsaUiState,
    onToggle: (Boolean) -> Unit,
    onSize: (BubbleSize) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(AsaSpacing.xs)) {
        FloatingAsaPreview(state.size)
        Row(
            // One switch for the whole row: the label is tappable and read with the state.
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                .toggleable(value = state.enabled, enabled = !state.starting, role = Role.Switch, onValueChange = onToggle)
                .testTag("settings_floating_asa"),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stringResource(Res.string.overlay_toggle),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f),
            )
            Switch(checked = state.enabled, onCheckedChange = null)
        }
        Text(
            stringResource(Res.string.wp7_size_label),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        FlowRow(horizontalArrangement = Arrangement.spacedBy(AsaSpacing.xs)) {
            BubbleSize.entries.forEach { size -> SizeChip(size, state.size, onSize) }
        }
        val status = when {
            state.revoked || state.missingPermission || state.startFailed -> null
            state.starting -> stringResource(Res.string.wp7_status_starting)
            state.awaitingConsent -> stringResource(Res.string.wp7_status_waiting)
            state.enabled -> stringResource(Res.string.wp7_status_on)
            else -> null
        }
        if (status != null) {
            Text(
                text = status,
                modifier = Modifier.testTag("floating_asa_status"),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
        val banner = when {
            state.revoked -> stringResource(Res.string.overlay_banner_revoked)
            state.missingPermission -> stringResource(Res.string.overlay_banner_missing)
            state.startFailed -> stringResource(Res.string.overlay_banner_start_failed)
            state.notificationsBlocked -> stringResource(Res.string.overlay_banner_notifications)
            else -> null
        }
        if (banner != null) {
            Text(
                text = banner,
                modifier = Modifier.testTag("floating_asa_banner"),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
        Text(
            text = stringResource(if (state.enabled && !state.notificationsBlocked) Res.string.wp7_help_notification else Res.string.wp7_help),
            modifier = Modifier.testTag("floating_asa_help"),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun SizeChip(
    size: BubbleSize,
    selected: BubbleSize,
    onSize: (BubbleSize) -> Unit,
) {
    FilterChip(
        selected = selected == size,
        onClick = { onSize(size) },
        label = { Text(stringResource(size.label)) },
        modifier = Modifier.heightIn(min = 48.dp).testTag("bubble_size_${size.name.lowercase()}"),
    )
}
