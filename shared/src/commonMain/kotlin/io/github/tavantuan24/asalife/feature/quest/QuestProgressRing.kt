package io.github.tavantuan24.asalife.feature.quest

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import io.github.tavantuan24.asalife.app.components.CheckGlyph
import io.github.tavantuan24.asalife.resources.Res
import io.github.tavantuan24.asalife.resources.quest_progress_done
import io.github.tavantuan24.asalife.resources.quest_progress_open
import org.jetbrains.compose.resources.stringResource

/**
 * Binary quest ring. It draws an empty circle or a check. It never shows a percentage.
 */
@Composable
fun QuestProgressRing(completed: Boolean, modifier: Modifier = Modifier) {
    val label = stringResource(if (completed) Res.string.quest_progress_done else Res.string.quest_progress_open)
    val color = if (completed) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
    Box(
        modifier
            .size(56.dp)
            .testTag(if (completed) "quest_ring_done" else "quest_ring_open")
            .semantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.size(52.dp)) {
            drawArc(
                color = color,
                startAngle = -90f,
                sweepAngle = 360f,
                useCenter = false,
                style = Stroke(width = 8.dp.toPx()),
            )
        }
        if (completed) {
            CheckGlyph(MaterialTheme.colorScheme.primary)
        }
    }
}
