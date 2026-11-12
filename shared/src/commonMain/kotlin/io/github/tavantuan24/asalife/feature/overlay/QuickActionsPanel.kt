package io.github.tavantuan24.asalife.feature.overlay

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import io.github.tavantuan24.asalife.app.theme.AsaElevation
import io.github.tavantuan24.asalife.app.theme.AsaShapes
import io.github.tavantuan24.asalife.app.theme.AsaSizes
import io.github.tavantuan24.asalife.app.theme.AsaSpacing
import io.github.tavantuan24.asalife.domain.overlay.BubbleQuickAction
import io.github.tavantuan24.asalife.domain.overlay.BubbleQuickActions
import io.github.tavantuan24.asalife.resources.Res
import io.github.tavantuan24.asalife.resources.wp7_action_alarms
import io.github.tavantuan24.asalife.resources.wp7_action_hide
import io.github.tavantuan24.asalife.resources.wp7_action_hide_detail
import io.github.tavantuan24.asalife.resources.wp7_action_open
import io.github.tavantuan24.asalife.resources.wp7_action_quests
import io.github.tavantuan24.asalife.resources.wp7_action_stop
import io.github.tavantuan24.asalife.resources.wp7_action_stop_detail
import io.github.tavantuan24.asalife.resources.wp7_panel_close
import io.github.tavantuan24.asalife.resources.wp7_panel_title
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

/**
 * Bubble shortcuts (§6.30): three navigation rows, a divider, then the two display controls,
 * each explained by when Asa comes back. No filled primary buttons.
 */
@Composable
fun QuickActionsPanel(
    onAction: (BubbleQuickAction) -> Unit,
    modifier: Modifier = Modifier,
    onClose: () -> Unit = {},
) {
    val scheme = MaterialTheme.colorScheme
    Surface(
        modifier = modifier.widthIn(min = 220.dp, max = 280.dp).testTag("quick_actions_panel"),
        shape = AsaShapes.card,
        color = scheme.surface,
        shadowElevation = AsaElevation.floating,
        border = BorderStroke(AsaSizes.border, scheme.outlineVariant),
    ) {
        // Scrolls when large text makes the card taller than the overlay window allows.
        Column(Modifier.verticalScroll(rememberScrollState()).padding(vertical = AsaSpacing.xs)) {
            Row(
                Modifier.fillMaxWidth().padding(start = AsaSpacing.md, end = AsaSpacing.xxs),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    stringResource(Res.string.wp7_panel_title),
                    style = MaterialTheme.typography.titleMedium,
                    color = scheme.onSurface,
                    modifier = Modifier.weight(1f).semantics { heading() },
                )
                CloseButton(onClose)
            }
            val (navigation, controls) = BubbleQuickActions.order.partition { it.isNavigation }
            navigation.forEach { ActionRow(it, onAction) }
            HorizontalDivider(
                Modifier.padding(vertical = AsaSpacing.xs).testTag("quick_divider"),
                color = scheme.outlineVariant,
            )
            controls.forEach { ActionRow(it, onAction) }
        }
    }
}

@Composable
private fun ActionRow(action: BubbleQuickAction, onAction: (BubbleQuickAction) -> Unit) {
    Column(
        Modifier
            .fillMaxWidth()
            .heightIn(min = AsaSizes.minTouchTarget)
            .clickable(role = Role.Button) { onAction(action) }
            .padding(horizontal = AsaSpacing.md, vertical = AsaSpacing.xs)
            .testTag(action.testTag),
        verticalArrangement = Arrangement.Center,
    ) {
        Text(stringResource(action.label), style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurface)
        action.detail?.let {
            Text(stringResource(it), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun CloseButton(onClose: () -> Unit) {
    val label = stringResource(Res.string.wp7_panel_close)
    val color = MaterialTheme.colorScheme.onSurface
    IconButton(onClick = onClose, modifier = Modifier.size(AsaSizes.minTouchTarget).testTag("quick_close")) {
        Canvas(Modifier.size(20.dp).semantics { contentDescription = label }) {
            val stroke = 2.dp.toPx()
            drawLine(color, Offset(0f, 0f), Offset(size.width, size.height), stroke, StrokeCap.Round)
            drawLine(color, Offset(size.width, 0f), Offset(0f, size.height), stroke, StrokeCap.Round)
        }
    }
}

private val BubbleQuickAction.isNavigation: Boolean
    get() = this == BubbleQuickAction.OPEN_APP || this == BubbleQuickAction.QUESTS || this == BubbleQuickAction.ALARMS

private val BubbleQuickAction.testTag: String
    get() = when (this) {
        BubbleQuickAction.OPEN_APP -> "quick_open"
        BubbleQuickAction.QUESTS -> "quick_quests"
        BubbleQuickAction.ALARMS -> "quick_alarms"
        BubbleQuickAction.HIDE -> "quick_hide"
        BubbleQuickAction.STOP -> "quick_stop"
    }

private val BubbleQuickAction.label: StringResource
    get() = when (this) {
        BubbleQuickAction.OPEN_APP -> Res.string.wp7_action_open
        BubbleQuickAction.QUESTS -> Res.string.wp7_action_quests
        BubbleQuickAction.ALARMS -> Res.string.wp7_action_alarms
        BubbleQuickAction.HIDE -> Res.string.wp7_action_hide
        BubbleQuickAction.STOP -> Res.string.wp7_action_stop
    }

private val BubbleQuickAction.detail: StringResource?
    get() = when (this) {
        BubbleQuickAction.HIDE -> Res.string.wp7_action_hide_detail
        BubbleQuickAction.STOP -> Res.string.wp7_action_stop_detail
        else -> null
    }
