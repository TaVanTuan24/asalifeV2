package io.github.tavantuan24.asalife.app.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.dp
import io.github.tavantuan24.asalife.app.theme.AsaShapes

/**
 * A grey stand-in for content that is still loading, with a soft light sweeping across it.
 * Decorative only: the screen's own "Đang tải" text is what TalkBack reads.
 */
@Composable
fun AsaSkeletonBlock(modifier: Modifier = Modifier, shape: Shape = AsaShapes.card) {
    val base = MaterialTheme.colorScheme.surfaceVariant
    val shine = MaterialTheme.colorScheme.surface.copy(alpha = 0.7f)
    // Starts left of the block (no shine), so a still frame is a plain grey block.
    val sweep = if (rememberMotionOn()) {
        val value by rememberInfiniteTransition(label = "skeleton").animateFloat(
            initialValue = -1f,
            targetValue = 2f,
            animationSpec = infiniteRepeatable(tween(SWEEP_MS, easing = LinearEasing)),
            label = "skeleton_sweep",
        )
        value
    } else {
        -1f
    }
    Box(
        modifier
            .clip(shape)
            .background(base)
            .drawWithContent {
                drawContent()
                if (sweep > -1f) {
                    val x = sweep * size.width
                    val band = size.width * 0.5f
                    drawRect(Brush.horizontalGradient(listOf(Color.Transparent, shine, Color.Transparent), startX = x - band, endX = x + band))
                }
            }
            .clearAndSetSemantics { }
            .testTag("asa_skeleton"),
    )
}

/** Three dots where the bright one walks left to right: something is on its way. */
@Composable
fun AsaThinkingDots(color: Color, modifier: Modifier = Modifier) {
    val step = if (rememberMotionOn()) {
        val wave by rememberInfiniteTransition(label = "thinking").animateFloat(
            initialValue = 0f,
            targetValue = 3f,
            animationSpec = infiniteRepeatable(tween(900, easing = LinearEasing)),
            label = "thinking_dots",
        )
        wave.toInt() % 3
    } else {
        0
    }
    val levels = listOf(1f, 0.6f, 0.3f)
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        levels.indices.forEach { index ->
            val dot = levels[(index - step + levels.size) % levels.size]
            Box(Modifier.size(10.dp).clip(CircleShape).background(color.copy(alpha = dot)))
        }
    }
}

private const val SWEEP_MS = 1200
