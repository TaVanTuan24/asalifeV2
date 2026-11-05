package io.github.tavantuan24.asalife.feature.overlay

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import io.github.tavantuan24.asalife.domain.overlay.BubbleQuickAction
import io.github.tavantuan24.asalife.domain.overlay.BubbleQuickActions
import io.github.tavantuan24.asalife.resources.Res
import io.github.tavantuan24.asalife.resources.overlay_action_alarms
import io.github.tavantuan24.asalife.resources.overlay_action_hide
import io.github.tavantuan24.asalife.resources.overlay_action_open
import io.github.tavantuan24.asalife.resources.overlay_action_quests
import io.github.tavantuan24.asalife.resources.overlay_action_stop
import org.jetbrains.compose.resources.stringResource

@Composable
fun QuickActionsPanel(
    onAction: (BubbleQuickAction) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.widthIn(min = 160.dp).testTag("quick_actions_panel"),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        BubbleQuickActions.order.forEach { action ->
            Button(
                onClick = { onAction(action) },
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag(action.testTag),
            ) {
                Text(stringResource(action.label))
            }
        }
    }
}

private val BubbleQuickAction.testTag: String
    get() = when (this) {
        BubbleQuickAction.OPEN_APP -> "quick_open"
        BubbleQuickAction.QUESTS -> "quick_quests"
        BubbleQuickAction.ALARMS -> "quick_alarms"
        BubbleQuickAction.HIDE -> "quick_hide"
        BubbleQuickAction.STOP -> "quick_stop"
    }

private val BubbleQuickAction.label
    get() = when (this) {
        BubbleQuickAction.OPEN_APP -> Res.string.overlay_action_open
        BubbleQuickAction.QUESTS -> Res.string.overlay_action_quests
        BubbleQuickAction.ALARMS -> Res.string.overlay_action_alarms
        BubbleQuickAction.HIDE -> Res.string.overlay_action_hide
        BubbleQuickAction.STOP -> Res.string.overlay_action_stop
    }
