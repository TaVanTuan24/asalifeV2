package io.github.tavantuan24.asalife.feature.overlay

import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import io.github.tavantuan24.asalife.art.AsaCharacter
import io.github.tavantuan24.asalife.art.AsaExpression
import io.github.tavantuan24.asalife.art.AsaReactionPhase
import io.github.tavantuan24.asalife.domain.overlay.BubbleEdge
import io.github.tavantuan24.asalife.domain.overlay.BubbleQuickAction
import io.github.tavantuan24.asalife.domain.overlay.BubbleSize
import io.github.tavantuan24.asalife.feature.home.DialogueBubble
import io.github.tavantuan24.asalife.feature.home.DialogueLineId
import io.github.tavantuan24.asalife.resources.Res
import io.github.tavantuan24.asalife.resources.overlay_bubble_description
import io.github.tavantuan24.asalife.resources.wp7_bubble_open
import kotlin.time.TimeSource
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import org.jetbrains.compose.resources.stringResource

@Composable
fun FloatingAsaBubble(
    size: BubbleSize,
    edge: BubbleEdge,
    panelOpen: Boolean,
    line: DialogueLineId?,
    motionAllowed: Boolean,
    onTap: () -> Unit,
    onDrag: (Float, Float) -> Unit,
    onDragEnd: () -> Unit,
    onAction: (BubbleQuickAction) -> Unit,
    onGreetingFinished: () -> Unit,
    modifier: Modifier = Modifier,
    onClosePanel: () -> Unit = {},
) {
    var elapsed by remember { mutableLongStateOf(0L) }
    LaunchedEffect(motionAllowed) {
        elapsed = 0L
        if (!motionAllowed) return@LaunchedEffect
        val started = TimeSource.Monotonic.markNow()
        while (isActive) {
            elapsed = started.elapsedNow().inWholeMilliseconds
            delay(125)
        }
    }
    // The greeting stays while the shortcuts are open: dropping it would shift the panel under the finger.
    if (line != null && !panelOpen) {
        LaunchedEffect(line) {
            delay(3_000)
            onGreetingFinished()
        }
    }
    // Hug the anchored edge: a wide greeting must not pull Asa away from it.
    Column(
        modifier.testTag("floating_asa_bubble"),
        horizontalAlignment = if (edge == BubbleEdge.RIGHT) Alignment.End else Alignment.Start,
    ) {
        if (line != null) {
            DialogueBubble(line)
        }
        // The bubble is measured first so a wide panel on a narrow screen never shrinks Asa.
        Row {
            if (panelOpen && edge == BubbleEdge.RIGHT) {
                QuickActionsPanel(onAction, Modifier.weight(1f, fill = false), onClose = onClosePanel)
            }
            BubbleBody(
                size = size,
                motionAllowed = motionAllowed,
                elapsed = elapsed,
                onTap = onTap,
                onDrag = onDrag,
                onDragEnd = onDragEnd,
            )
            if (panelOpen && edge == BubbleEdge.LEFT) {
                QuickActionsPanel(onAction, Modifier.weight(1f, fill = false), onClose = onClosePanel)
            }
        }
    }
}

@Composable
private fun BubbleBody(
    size: BubbleSize,
    motionAllowed: Boolean,
    elapsed: Long,
    onTap: () -> Unit,
    onDrag: (Float, Float) -> Unit,
    onDragEnd: () -> Unit,
) {
    val description = stringResource(Res.string.overlay_bubble_description)
    val openLabel = stringResource(Res.string.wp7_bubble_open)
    Box(
        modifier = Modifier
            .size(size.dp.dp)
            .testTag("floating_asa_character")
            // A drag only starts past touch slop, so taps need their own handler (and TalkBack gets a click action).
            .pointerInput(onDrag, onDragEnd) {
                detectDragGestures(
                    onDragEnd = onDragEnd,
                    onDrag = { change, drag ->
                        change.consume()
                        onDrag(drag.x, drag.y)
                    },
                )
            }
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                role = Role.Button,
                onClickLabel = openLabel,
                onClick = onTap,
            ),
    ) {
        AsaCharacter(
            expression = AsaExpression.IDLE,
            modifier = Modifier.size(size.dp.dp),
            contentDescription = description,
            motionAllowed = motionAllowed,
            phase = AsaReactionPhase.REST,
            elapsedMillis = elapsed,
            elapsedReader = { elapsed },
        )
    }
}
