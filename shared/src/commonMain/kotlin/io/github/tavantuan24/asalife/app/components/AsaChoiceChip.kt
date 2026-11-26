package io.github.tavantuan24.asalife.app.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import io.github.tavantuan24.asalife.app.theme.AsaFeedback
import io.github.tavantuan24.asalife.app.theme.AsaShapes
import io.github.tavantuan24.asalife.app.theme.AsaSizes
import io.github.tavantuan24.asalife.app.theme.AsaSpacing
import io.github.tavantuan24.asalife.app.theme.compositeOver

enum class AsaChipSelection { Single, Multiple }

@Composable
fun AsaChoiceChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    selection: AsaChipSelection = AsaChipSelection.Single,
) {
    val scheme = MaterialTheme.colorScheme
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    val container = when {
        !enabled -> compositeOver(scheme.onSurface.copy(alpha = 0.12f), scheme.surface)
        selected -> scheme.primaryContainer
        else -> scheme.surface
    }
    val content = when {
        !enabled -> compositeOver(scheme.onSurface.copy(alpha = 0.38f), container)
        selected -> scheme.onPrimaryContainer
        else -> scheme.onSurface
    }
    val borderColor = when {
        focused && enabled -> scheme.primary
        selected -> scheme.primary
        !enabled -> compositeOver(scheme.outline.copy(alpha = 0.12f), scheme.surface)
        else -> scheme.outline
    }
    val borderWidth = if ((focused && enabled) || selected) AsaSizes.selectedBorder else AsaSizes.border
    val indication = ripple(color = AsaFeedback.neutralRippleColor)
    val selectionModifier = if (selection == AsaChipSelection.Single) {
        Modifier.selectable(
            selected = selected,
            enabled = enabled,
            role = Role.RadioButton,
            interactionSource = interaction,
            indication = indication,
            onClick = onClick,
        )
    } else {
        Modifier.toggleable(
            value = selected,
            enabled = enabled,
            role = Role.Checkbox,
            interactionSource = interaction,
            indication = indication,
            onValueChange = { onClick() },
        )
    }
    Surface(
        modifier = modifier
            .widthIn(min = AsaSizes.minTouchTarget)
            .heightIn(min = AsaSizes.minTouchTarget)
            .then(selectionModifier)
            .semantics { this.selected = selected },
        shape = AsaShapes.chip,
        color = container,
        contentColor = content,
        border = BorderStroke(borderWidth, borderColor),
        tonalElevation = 0.dp,
        shadowElevation = 0.dp,
    ) {
        Row(
            modifier = Modifier
                .defaultMinSize(minWidth = AsaSizes.minTouchTarget, minHeight = AsaSizes.minTouchTarget)
                .padding(AsaSizes.chipPadding),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
        ) {
            // Same width either way, so selecting never reflows a row; unselected splits the check's room around the label.
            if (selected) {
                Box(Modifier.size(AsaSizes.chipCheck).testTag("asa_chip_check"), contentAlignment = Alignment.Center) {
                    CheckGlyph()
                }
                Spacer(Modifier.width(AsaSpacing.xs))
                Label(label)
            } else {
                val half = (AsaSizes.chipCheck + AsaSpacing.xs) / 2
                Spacer(Modifier.width(half))
                Label(label)
                Spacer(Modifier.width(half))
            }
        }
    }
}

// Weighted so intrinsic height is measured at the width left, not on one line: a wrapped label then sizes
// parents that use IntrinsicSize. shortcut: needs a bounded chip width, revisit if chips go in a horizontal scroll.
@Composable
private fun RowScope.Label(label: String) {
    Text(text = label, style = MaterialTheme.typography.labelLarge, modifier = Modifier.weight(1f, fill = false))
}

@Composable
private fun CheckGlyph() {
    val color = androidx.compose.material3.LocalContentColor.current
    Canvas(Modifier.size(AsaSizes.chipCheck).clearAndSetSemantics { }) {
        val stroke = 2.dp.toPx()
        drawLine(
            color = color,
            start = Offset(size.width * 0.18f, size.height * 0.52f),
            end = Offset(size.width * 0.42f, size.height * 0.76f),
            strokeWidth = stroke,
            cap = StrokeCap.Round,
        )
        drawLine(
            color = color,
            start = Offset(size.width * 0.42f, size.height * 0.76f),
            end = Offset(size.width * 0.84f, size.height * 0.26f),
            strokeWidth = stroke,
            cap = StrokeCap.Round,
        )
    }
}
