package io.github.tavantuan24.asalife.app.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.widthIn
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LocalRippleConfiguration
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RippleConfiguration
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.getTextLayoutResult
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import kotlin.math.max
import io.github.tavantuan24.asalife.app.theme.AsaClay
import io.github.tavantuan24.asalife.app.theme.AsaDesign
import io.github.tavantuan24.asalife.app.theme.AsaFeedback
import io.github.tavantuan24.asalife.app.theme.clayLip
import io.github.tavantuan24.asalife.app.theme.AsaShapes
import io.github.tavantuan24.asalife.app.theme.AsaSizes
import io.github.tavantuan24.asalife.app.theme.compositeOver
import io.github.tavantuan24.asalife.resources.Res
import io.github.tavantuan24.asalife.resources.ds_saving
import org.jetbrains.compose.resources.stringResource

@Composable
fun AsaPrimaryButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    loading: Boolean = false,
    loadingLabel: String = stringResource(Res.string.ds_saving),
) {
    val scheme = MaterialTheme.colorScheme
    val disabledContainer = compositeOver(scheme.onSurface.copy(alpha = 0.12f), scheme.surface)
    val disabledContent = compositeOver(scheme.onSurface.copy(alpha = 0.38f), disabledContainer)
    // A primary stroke on the primary fill is about 1.2:1, so the focus ring uses onPrimary.
    AsaActionButton(
        label = label,
        onClick = { if (!loading) onClick() },
        modifier = modifier,
        enabled = enabled,
        loading = loading,
        loadingLabel = loadingLabel,
        minHeight = AsaSizes.primaryMinHeight,
        ripple = AsaFeedback.primaryRippleColor,
        focusColor = scheme.onPrimary,
        lip = AsaClay.lipFor(scheme.primary),
        button = { click, mod, interaction, border, content ->
            Button(
                onClick = click,
                modifier = mod,
                enabled = enabled,
                shape = AsaShapes.button,
                colors = ButtonDefaults.buttonColors(
                    containerColor = scheme.primary,
                    contentColor = scheme.onPrimary,
                    disabledContainerColor = disabledContainer,
                    disabledContentColor = disabledContent,
                ),
                elevation = ButtonDefaults.buttonElevation(0.dp, 0.dp, 0.dp, 0.dp, 0.dp),
                border = border,
                contentPadding = AsaSizes.buttonPadding,
                interactionSource = interaction,
                content = content,
            )
        },
    )
}

@Composable
fun AsaSecondaryButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val scheme = MaterialTheme.colorScheme
    // Cozy Clay: a soft tonal fill instead of an outline; the label names the action.
    val container = AsaDesign.colors.surfaceRaised
    val disabledContent = compositeOver(scheme.onSurface.copy(alpha = 0.38f), container)
    AsaActionButton(
        label = label,
        onClick = onClick,
        modifier = modifier,
        enabled = enabled,
        loading = false,
        loadingLabel = label,
        minHeight = AsaSizes.controlMinHeight,
        ripple = AsaFeedback.neutralRippleColor,
        focusColor = scheme.primary,
        button = { click, mod, interaction, border, content ->
            OutlinedButton(
                onClick = click,
                modifier = mod,
                enabled = enabled,
                shape = AsaShapes.button,
                colors = ButtonDefaults.outlinedButtonColors(
                    containerColor = container,
                    contentColor = scheme.onSurface,
                    disabledContainerColor = container,
                    disabledContentColor = disabledContent,
                ),
                elevation = ButtonDefaults.buttonElevation(0.dp, 0.dp, 0.dp, 0.dp, 0.dp),
                border = border,
                contentPadding = AsaSizes.buttonPadding,
                interactionSource = interaction,
                content = content,
            )
        },
    )
}

@Composable
fun AsaTextButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val scheme = MaterialTheme.colorScheme
    val disabledContent = compositeOver(scheme.onSurface.copy(alpha = 0.38f), scheme.surface)
    AsaActionButton(
        label = label,
        onClick = onClick,
        modifier = modifier,
        enabled = enabled,
        loading = false,
        loadingLabel = label,
        minHeight = AsaSizes.controlMinHeight,
        ripple = AsaFeedback.neutralRippleColor,
        focusColor = scheme.primary,
        button = { click, mod, interaction, border, content ->
            TextButton(
                onClick = click,
                modifier = mod,
                enabled = enabled,
                shape = AsaShapes.button,
                colors = ButtonDefaults.textButtonColors(
                    containerColor = Color.Transparent,
                    contentColor = scheme.primary,
                    disabledContentColor = disabledContent,
                ),
                elevation = ButtonDefaults.buttonElevation(0.dp, 0.dp, 0.dp, 0.dp, 0.dp),
                border = border,
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 12.dp),
                interactionSource = interaction,
                content = content,
            )
        },
    )
}

@Composable
fun AsaIconButton(
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    icon: @Composable () -> Unit,
) {
    require(contentDescription.isNotBlank()) { "AsaIconButton needs a content description" }
    val scheme = MaterialTheme.colorScheme
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    CompositionLocalProvider(LocalRippleConfiguration provides RippleConfiguration(color = AsaFeedback.neutralRippleColor)) {
        IconButton(
            onClick = onClick,
            modifier = modifier
                .sizeIn(minWidth = AsaSizes.minTouchTarget, minHeight = AsaSizes.minTouchTarget)
                .then(
                    if (focused && enabled) {
                        Modifier.border(AsaSizes.focusBorder, scheme.primary, AsaShapes.button)
                    } else {
                        Modifier
                    },
                )
                .semantics { this.contentDescription = contentDescription },
            enabled = enabled,
            colors = IconButtonDefaults.iconButtonColors(
                contentColor = scheme.onSurface,
                disabledContentColor = compositeOver(scheme.onSurface.copy(alpha = 0.38f), scheme.surface),
            ),
            interactionSource = interaction,
        ) {
            Box(Modifier.clearAndSetSemantics { }) { icon() }
        }
    }
}

@Composable
private fun AsaActionButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier,
    enabled: Boolean,
    loading: Boolean,
    loadingLabel: String,
    minHeight: androidx.compose.ui.unit.Dp,
    ripple: Color,
    focusColor: Color,
    restingBorder: androidx.compose.foundation.BorderStroke? = null,
    lip: Color? = null,
    button: @Composable (
        onClick: () -> Unit,
        modifier: Modifier,
        interactionSource: MutableInteractionSource,
        border: androidx.compose.foundation.BorderStroke?,
        content: @Composable androidx.compose.foundation.layout.RowScope.() -> Unit,
    ) -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    val pressed by interaction.collectIsPressedAsState()
    val sink by animateDpAsState(if (pressed && enabled) AsaClay.pressDepth else 0.dp, tween(90), label = "clay_press")
    val clay = if (lip != null && enabled) {
        Modifier.clayLip(lip, AsaShapes.button).graphicsLayer { translationY = sink.toPx() }
    } else {
        Modifier
    }
    val border = if (focused && enabled) {
        androidx.compose.foundation.BorderStroke(AsaSizes.focusBorder, focusColor)
    } else {
        restingBorder
    }
    val semantics = if (loading) {
        Modifier.semantics {
            text = AnnotatedString(label)
            stateDescription = loadingLabel
            liveRegion = LiveRegionMode.Polite
        }
    } else {
        Modifier
    }
    CompositionLocalProvider(LocalRippleConfiguration provides RippleConfiguration(color = ripple)) {
        button(
            onClick,
            modifier
                .widthIn(min = AsaSizes.minTouchTarget)
                .heightIn(min = minHeight)
                .then(clay)
                .then(semantics),
            interaction,
            border,
        ) {
            StableLabel(label, loading, loadingLabel)
        }
    }
}

@Composable
private fun StableLabel(label: String, loading: Boolean, loadingLabel: String) {
    val style = MaterialTheme.typography.labelLarge
    val measurer = rememberTextMeasurer()
    val glyph = 18.dp
    val gap = 8.dp
    Layout(
        content = {
            if (loading) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(gap),
                ) {
                    ProgressGlyph()
                    DrawnLabel(loadingLabel, style)
                }
            } else {
                Text(text = label, style = style)
            }
        },
    ) { measurables, constraints ->
        val idle = measurer.measure(AnnotatedString(label), style = style, constraints = constraints).size.width
        val busyText = measurer.measure(AnnotatedString(loadingLabel), style = style, constraints = constraints).size.width
        val reserved = max(idle, glyph.roundToPx() + gap.roundToPx() + busyText)
        val placeable = measurables.first().measure(constraints)
        val width = max(reserved, placeable.width).coerceIn(constraints.minWidth, constraints.maxWidth)
        val height = placeable.height.coerceIn(constraints.minHeight, constraints.maxHeight)
        // Centred in the reserved width, so a short label does not sit left of the button's middle.
        layout(width, height) { placeable.placeRelative((width - placeable.width) / 2, (height - placeable.height) / 2) }
    }
}

@Composable
private fun DrawnLabel(text: String, style: TextStyle) {
    val color = androidx.compose.material3.LocalContentColor.current
    val measurer = rememberTextMeasurer()
    // Canvas text stays out of the semantics text tree so TalkBack reads the button once.
    // The layout result is still published so overflow checks can see the busy label.
    val measured = remember { arrayOfNulls<androidx.compose.ui.text.TextLayoutResult>(1) }
    Layout(
        modifier = Modifier
            .semantics {
                getTextLayoutResult { out ->
                    val layout = measured[0] ?: return@getTextLayoutResult false
                    out.add(layout)
                    true
                }
            }
            .drawWithCache {
            val drawn = measurer.measure(
                text = AnnotatedString(text),
                style = style.copy(color = color),
                constraints = Constraints(maxWidth = size.width.toInt().coerceAtLeast(0)),
            )
            onDrawBehind { drawText(drawn) }
        },
    ) { _, constraints ->
        val layoutResult = measurer.measure(AnnotatedString(text), style = style, constraints = constraints)
        measured[0] = layoutResult
        layout(layoutResult.size.width, layoutResult.size.height) {}
    }
}

@Composable
private fun ProgressGlyph() {
    val color = androidx.compose.material3.LocalContentColor.current
    Canvas(Modifier.size(18.dp)) {
        drawArc(
            color = color,
            startAngle = -90f,
            sweepAngle = 270f,
            useCenter = false,
            style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round),
        )
    }
}
