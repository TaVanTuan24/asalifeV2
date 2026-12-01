package io.github.tavantuan24.asalife.app.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RichTooltip
import androidx.compose.material3.Text
import androidx.compose.material3.TooltipAnchorPosition
import androidx.compose.material3.TooltipBox
import androidx.compose.material3.TooltipDefaults
import androidx.compose.material3.rememberTooltipState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch

/**
 * A small (!) that keeps helper text off the screen until tapped; the text then
 * shows in a bubble that closes on an outside tap. TalkBack reads the text directly.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AsaInfoHint(text: String, modifier: Modifier = Modifier) {
    val state = rememberTooltipState(isPersistent = true)
    val scope = rememberCoroutineScope()
    TooltipBox(
        positionProvider = TooltipDefaults.rememberTooltipPositionProvider(TooltipAnchorPosition.Above),
        tooltip = {
            // A thin edge: the bubble's fill equals the card colour, so without it the bubble melts into a card in dark mode.
            RichTooltip(
                Modifier.border(1.dp, MaterialTheme.colorScheme.outlineVariant, TooltipDefaults.richTooltipContainerShape),
            ) { Text(text) }
        },
        state = state,
        modifier = modifier,
        // Only a tap (or Enter) opens it: focus moving here after a dialog closes must not pop a bubble.
        enableUserInput = false,
    ) {
        Box(
            Modifier
                .size(48.dp)
                .clip(CircleShape)
                .clickable(role = Role.Button) { scope.launch { state.show() } }
                .semantics { contentDescription = text },
            contentAlignment = Alignment.Center,
        ) {
            InfoGlyph(MaterialTheme.colorScheme.onSurfaceVariant, Modifier.size(20.dp))
        }
    }
}

@Composable
private fun InfoGlyph(color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val stroke = size.minDimension * 0.10f
        drawCircle(color, size.minDimension / 2f - stroke / 2f, style = Stroke(stroke))
        val x = size.width / 2f
        drawLine(color, Offset(x, size.height * 0.28f), Offset(x, size.height * 0.56f), stroke, StrokeCap.Round)
        drawCircle(color, stroke * 0.75f, Offset(x, size.height * 0.72f))
    }
}
