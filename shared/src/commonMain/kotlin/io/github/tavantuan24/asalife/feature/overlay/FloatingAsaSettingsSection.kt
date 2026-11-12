package io.github.tavantuan24.asalife.feature.overlay

import androidx.compose.foundation.layout.Column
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
import io.github.tavantuan24.asalife.domain.overlay.BubbleSize
import io.github.tavantuan24.asalife.resources.Res
import io.github.tavantuan24.asalife.resources.overlay_banner_missing
import io.github.tavantuan24.asalife.resources.overlay_banner_notifications
import io.github.tavantuan24.asalife.resources.overlay_banner_revoked
import io.github.tavantuan24.asalife.resources.overlay_banner_start_failed
import io.github.tavantuan24.asalife.resources.overlay_size_l
import io.github.tavantuan24.asalife.resources.overlay_size_m
import io.github.tavantuan24.asalife.resources.overlay_size_s
import io.github.tavantuan24.asalife.resources.overlay_toggle
import org.jetbrains.compose.resources.stringResource

@Composable
fun FloatingAsaSettingsSection(
    state: FloatingAsaUiState,
    onToggle: (Boolean) -> Unit,
    onSize: (BubbleSize) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier.fillMaxWidth(), verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(8.dp)) {
        Row(
            // One switch for the whole row: the label is tappable and read with the state.
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                .toggleable(value = state.enabled, role = Role.Switch, onValueChange = onToggle)
                .testTag("settings_floating_asa"),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stringResource(Res.string.overlay_toggle),
                modifier = Modifier.weight(1f),
            )
            Switch(checked = state.enabled, onCheckedChange = null)
        }
        if (state.enabled) {
            Row(horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(8.dp)) {
                SizeChip(BubbleSize.S, state.size, Res.string.overlay_size_s, "bubble_size_s", onSize)
                SizeChip(BubbleSize.M, state.size, Res.string.overlay_size_m, "bubble_size_m", onSize)
                SizeChip(BubbleSize.L, state.size, Res.string.overlay_size_l, "bubble_size_l", onSize)
            }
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
    }
}

@Composable
private fun SizeChip(
    size: BubbleSize,
    selected: BubbleSize,
    label: org.jetbrains.compose.resources.StringResource,
    tag: String,
    onSize: (BubbleSize) -> Unit,
) {
    FilterChip(
        selected = selected == size,
        onClick = { onSize(size) },
        label = { Text(stringResource(label)) },
        modifier = Modifier.heightIn(min = 48.dp).testTag(tag),
    )
}
