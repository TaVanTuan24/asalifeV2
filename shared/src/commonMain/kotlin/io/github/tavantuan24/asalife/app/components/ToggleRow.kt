package io.github.tavantuan24.asalife.app.components

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.toggleable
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
import org.jetbrains.compose.resources.stringResource

/** A real switch: its state always comes from the caller's stored value. */
@Composable
internal fun ToggleRow(
    label: org.jetbrains.compose.resources.StringResource,
    checked: Boolean,
    tag: String,
    onChange: (Boolean) -> Unit,
    info: String? = null,
) {
    // The whole row is one switch so the label is tappable and TalkBack reads it with the state.
    Row(
        Modifier.fillMaxWidth().heightIn(min = 48.dp)
            .toggleable(value = checked, role = Role.Switch, onValueChange = onChange)
            .testTag(tag),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(Modifier.weight(1f).padding(end = AsaSpacing.sm), verticalAlignment = Alignment.CenterVertically) {
            Text(
                stringResource(label),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f, fill = false),
            )
            if (info != null) AsaInfoHint(info)
        }
        Switch(checked = checked, onCheckedChange = null)
    }
}
