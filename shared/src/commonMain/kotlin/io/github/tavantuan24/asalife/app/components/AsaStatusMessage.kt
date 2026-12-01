package io.github.tavantuan24.asalife.app.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.runtime.remember
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import io.github.tavantuan24.asalife.app.theme.AsaDesign
import io.github.tavantuan24.asalife.app.theme.AsaSizes
import io.github.tavantuan24.asalife.app.theme.AsaSpacing

enum class AsaMessageTone { Success, Warning, Error, Info }

@Composable
fun AsaStatusMessage(
    text: String,
    tone: AsaMessageTone,
    modifier: Modifier = Modifier,
    announce: Boolean = false,
) {
    val colors = when (tone) {
        AsaMessageTone.Success -> AsaDesign.colors.success
        AsaMessageTone.Warning -> AsaDesign.colors.warning
        AsaMessageTone.Error -> AsaDesign.colors.error
        AsaMessageTone.Info -> AsaDesign.colors.info
    }
    val motionOn = rememberMotionOn()
    // A message slides open and fades in where it appears, instead of popping into the layout.
    val shown = remember { MutableTransitionState(!motionOn).apply { targetState = true } }
    AnimatedVisibility(
        visibleState = shown,
        modifier = Modifier.fillMaxWidth(),
        enter = fadeIn(AsaMotionSpec.spec(motionOn)) + expandVertically(AsaMotionSpec.spec(motionOn), expandFrom = Alignment.Top),
    ) {
    // Callers' tags and padding stay on the message itself, as before.
    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(colors.container, RoundedCornerShape(14.dp))
            .padding(AsaSpacing.md)
            .semantics(mergeDescendants = true) {
                if (announce) liveRegion = LiveRegionMode.Polite
            },
        horizontalArrangement = Arrangement.spacedBy(AsaSpacing.sm),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        StatusGlyph(tone, colors.onContainer)
        Text(
            text = text,
            style = MaterialTheme.typography.bodyLarge,
            color = colors.onContainer,
            modifier = Modifier.weight(1f),
        )
    }
    }
}

@Composable
private fun StatusGlyph(tone: AsaMessageTone, color: Color) {
    Box(Modifier.size(AsaSizes.icon).testTag("asa_glyph_" + tone.name.lowercase())) {
        Canvas(Modifier.fillMaxSize().clearAndSetSemantics { }) {
            val stroke = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round)
            when (tone) {
                AsaMessageTone.Success -> {
                    drawLine(color, Offset(size.width * 0.2f, size.height * 0.52f), Offset(size.width * 0.42f, size.height * 0.74f), stroke.width, StrokeCap.Round)
                    drawLine(color, Offset(size.width * 0.42f, size.height * 0.74f), Offset(size.width * 0.8f, size.height * 0.28f), stroke.width, StrokeCap.Round)
                }
                AsaMessageTone.Warning -> {
                    val path = Path().apply {
                        moveTo(size.width * 0.5f, size.height * 0.12f)
                        lineTo(size.width * 0.9f, size.height * 0.86f)
                        lineTo(size.width * 0.1f, size.height * 0.86f)
                        close()
                    }
                    drawPath(path, color, style = stroke)
                    drawLine(color, Offset(size.width * 0.5f, size.height * 0.38f), Offset(size.width * 0.5f, size.height * 0.62f), stroke.width, StrokeCap.Round)
                    drawCircle(color, radius = stroke.width * 0.55f, center = Offset(size.width * 0.5f, size.height * 0.74f))
                }
                AsaMessageTone.Error -> {
                    drawCircle(color, style = stroke)
                    drawLine(color, Offset(size.width * 0.35f, size.height * 0.35f), Offset(size.width * 0.65f, size.height * 0.65f), stroke.width, StrokeCap.Round)
                    drawLine(color, Offset(size.width * 0.65f, size.height * 0.35f), Offset(size.width * 0.35f, size.height * 0.65f), stroke.width, StrokeCap.Round)
                }
                AsaMessageTone.Info -> {
                    drawCircle(color, style = stroke)
                    drawCircle(color, radius = stroke.width * 0.55f, center = Offset(size.width * 0.5f, size.height * 0.32f))
                    drawLine(color, Offset(size.width * 0.5f, size.height * 0.46f), Offset(size.width * 0.5f, size.height * 0.72f), stroke.width, StrokeCap.Round)
                }
            }
        }
    }
}
