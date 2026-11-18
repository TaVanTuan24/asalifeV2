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
import androidx.compose.runtime.mutableStateOf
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
import io.github.tavantuan24.asalife.art.AsaSpritePlayback
import io.github.tavantuan24.asalife.art.AsaSpriteRegistry
import io.github.tavantuan24.asalife.art.AsaStripState
import io.github.tavantuan24.asalife.art.FloatingAsaDragPhase
import io.github.tavantuan24.asalife.art.SpriteImageCache
import io.github.tavantuan24.asalife.art.floatingDragOutfit
import io.github.tavantuan24.asalife.art.floatingDragReleased
import io.github.tavantuan24.asalife.art.floatingDragStrip
import io.github.tavantuan24.asalife.art.floatingLandingDone
import io.github.tavantuan24.asalife.art.stripState
import io.github.tavantuan24.asalife.art.AssetCatalog
import io.github.tavantuan24.asalife.art.floatingBubbleOutfitAssetKey
import io.github.tavantuan24.asalife.art.toOutfitId
import io.github.tavantuan24.asalife.art.toStripState
import io.github.tavantuan24.asalife.domain.overlay.FloatingAsaAppearance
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
    appearance: FloatingAsaAppearance? = null,
    modifier: Modifier = Modifier,
    onClosePanel: () -> Unit = {},
) {
    var elapsed by remember { mutableLongStateOf(0L) }
    var dragPhase by remember { mutableStateOf(FloatingAsaDragPhase.NONE) }
    var dragElapsed by remember { mutableLongStateOf(0L) }
    val scheduleStrip = appearance?.let {
        AsaSpriteRegistry.strip(it.outfit.toOutfitId(), it.motion.toStripState(), it.wearBeret)
    }
    val resting = dragPhase == FloatingAsaDragPhase.NONE
    // The schedule clock restarts after a landing, so its motion begins again from the first cell.
    LaunchedEffect(motionAllowed, scheduleStrip, resting) {
        elapsed = 0L
        if (!motionAllowed || !resting) return@LaunchedEffect
        val started = TimeSource.Monotonic.markNow()
        while (isActive) {
            elapsed = started.elapsedNow().inWholeMilliseconds
            val wait = scheduleStrip?.let { AsaSpritePlayback.millisUntilNextCell(it, elapsed) }
                ?: AsaSpritePlayback.DEFAULT_TICK_MS
            delay(wait)
        }
    }
    val dragOutfit = floatingDragOutfit(appearance)
    LaunchedEffect(dragOutfit) {
        // Warm both drag sheets so picking Asa up does not wait on a decode.
        listOf(AsaStripState.DRAG, AsaStripState.LAND).forEach { state ->
            SpriteImageCache.preload(AsaSpriteRegistry.strip(dragOutfit, state, beret = false).resourceName)
        }
    }
    LaunchedEffect(dragPhase, motionAllowed, dragOutfit) {
        dragElapsed = 0L
        val strip = floatingDragStrip(appearance, dragPhase) ?: return@LaunchedEffect
        if (!motionAllowed) return@LaunchedEffect
        val started = TimeSource.Monotonic.markNow()
        while (isActive) {
            dragElapsed = started.elapsedNow().inWholeMilliseconds
            if (dragPhase == FloatingAsaDragPhase.LANDING && floatingLandingDone(appearance, dragElapsed)) {
                dragPhase = FloatingAsaDragPhase.NONE
                break
            }
            val remaining = AsaSpritePlayback.timelineMs(strip) - dragElapsed
            val next = AsaSpritePlayback.millisUntilNextCell(strip, dragElapsed)
            delay(if (strip.loop) next else next.coerceAtMost(remaining.coerceAtLeast(1L)))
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
                appearance = appearance,
                dragPhase = dragPhase,
                dragElapsed = dragElapsed,
                onHold = { dragPhase = FloatingAsaDragPhase.HELD },
                onRelease = { dragged ->
                    dragPhase = if (dragged) floatingDragReleased(motionAllowed) else FloatingAsaDragPhase.NONE
                },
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
    appearance: FloatingAsaAppearance?,
    dragPhase: FloatingAsaDragPhase,
    dragElapsed: Long,
    onHold: () -> Unit,
    onRelease: (dragged: Boolean) -> Unit,
    onTap: () -> Unit,
    onDrag: (Float, Float) -> Unit,
    onDragEnd: () -> Unit,
) {
    val description = stringResource(Res.string.overlay_bubble_description)
    val dragState = dragPhase.stripState()
    val openLabel = stringResource(Res.string.wp7_bubble_open)
    Box(
        modifier = Modifier
            .size(size.dp.dp)
            .testTag("floating_asa_character")
            // A drag only starts past touch slop, so taps need their own handler (and TalkBack gets a click action).
            // Asa is picked up once the drag starts and lands when it ends or is cancelled.
            .pointerInput(onDrag, onDragEnd, onHold, onRelease) {
                detectDragGestures(
                    onDragStart = { onHold() },
                    onDragEnd = {
                        onRelease(true)
                        onDragEnd()
                    },
                    onDragCancel = { onRelease(true) },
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
            outfitAssetKey = if (appearance != null) {
                floatingBubbleOutfitAssetKey(shopOutfitAssetKey = null, appearance)
            } else {
                AssetCatalog.DEFAULT_OUTFIT
            },
            accessoryAssetKey = if (appearance?.wearBeret == true) AssetCatalog.BERET_ACCESSORY else null,
            eyewearAssetKey = if (appearance?.wearGlasses == true) AssetCatalog.GLASSES_ACCESSORY else null,
            contentDescription = description,
            motionAllowed = motionAllowed,
            phase = AsaReactionPhase.REST,
            elapsedMillis = if (dragState != null) dragElapsed else elapsed,
            elapsedReader = { if (dragState != null) dragElapsed else elapsed },
            // While held or landing, the drag clip for the current outfit replaces the schedule motion.
            scheduleOutfit = if (dragState != null) floatingDragOutfit(appearance) else appearance?.outfit?.toOutfitId(),
            scheduleState = dragState ?: appearance?.motion?.toStripState(),
            scheduleBeret = appearance?.wearBeret == true,
            scheduleGlasses = appearance?.wearGlasses == true,
        )
    }
}
