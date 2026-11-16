package io.github.tavantuan24.asalife.feature.overlay

import androidx.compose.foundation.gestures.detectDragGestures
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import io.github.tavantuan24.asalife.art.AsaCharacter
import io.github.tavantuan24.asalife.art.AsaExpression
import io.github.tavantuan24.asalife.art.AsaReactionPhase
import io.github.tavantuan24.asalife.art.AsaSpritePlayback
import io.github.tavantuan24.asalife.art.AsaSpriteRegistry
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
import kotlin.math.hypot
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
) {
    var elapsed by remember { mutableLongStateOf(0L) }
    val scheduleStrip = appearance?.let {
        AsaSpriteRegistry.strip(it.outfit.toOutfitId(), it.motion.toStripState(), it.wearBeret)
    }
    LaunchedEffect(motionAllowed, scheduleStrip) {
        elapsed = 0L
        if (!motionAllowed) return@LaunchedEffect
        val started = TimeSource.Monotonic.markNow()
        while (isActive) {
            elapsed = started.elapsedNow().inWholeMilliseconds
            val wait = scheduleStrip?.let { AsaSpritePlayback.millisUntilNextCell(it, elapsed) }
                ?: AsaSpritePlayback.DEFAULT_TICK_MS
            delay(wait)
        }
    }
    if (line != null) {
        LaunchedEffect(line) {
            delay(3_000)
            onGreetingFinished()
        }
    }
    Column(modifier.testTag("floating_asa_bubble")) {
        if (line != null) {
            DialogueBubble(line)
        }
        Row {
            if (panelOpen && edge == BubbleEdge.RIGHT) {
                QuickActionsPanel(onAction)
            }
            BubbleBody(
                size = size,
                motionAllowed = motionAllowed,
                elapsed = elapsed,
                appearance = appearance,
                onTap = onTap,
                onDrag = onDrag,
                onDragEnd = onDragEnd,
            )
            if (panelOpen && edge == BubbleEdge.LEFT) {
                QuickActionsPanel(onAction)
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
    onTap: () -> Unit,
    onDrag: (Float, Float) -> Unit,
    onDragEnd: () -> Unit,
) {
    val description = stringResource(Res.string.overlay_bubble_description)
    val dragged = remember { floatArrayOf(0f) }
    Box(
        modifier = Modifier
            .size(size.dp.dp)
            .testTag("floating_asa_character")
            .pointerInput(onTap, onDrag, onDragEnd) {
                detectDragGestures(
                    onDragStart = { dragged[0] = 0f },
                    onDragEnd = {
                        if (dragged[0] < viewConfiguration.touchSlop) onTap() else onDragEnd()
                    },
                    onDragCancel = { dragged[0] = 0f },
                    onDrag = { _, drag ->
                        dragged[0] += hypot(drag.x, drag.y)
                        onDrag(drag.x, drag.y)
                    },
                )
            },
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
            elapsedMillis = elapsed,
            elapsedReader = { elapsed },
            scheduleOutfit = appearance?.outfit?.toOutfitId(),
            scheduleState = appearance?.motion?.toStripState(),
            scheduleBeret = appearance?.wearBeret == true,
            scheduleGlasses = appearance?.wearGlasses == true,
        )
    }
}
