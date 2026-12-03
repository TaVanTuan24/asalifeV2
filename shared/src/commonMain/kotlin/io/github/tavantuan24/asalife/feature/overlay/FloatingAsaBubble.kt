package io.github.tavantuan24.asalife.feature.overlay

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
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
import io.github.tavantuan24.asalife.art.FloatingLandingReturn
import io.github.tavantuan24.asalife.art.SpriteImageCache
import io.github.tavantuan24.asalife.art.floatingDragOutfit
import io.github.tavantuan24.asalife.art.floatingDragReleased
import io.github.tavantuan24.asalife.art.floatingDragStrip
import io.github.tavantuan24.asalife.art.floatingLandingDone
import io.github.tavantuan24.asalife.art.floatingLandingReturn
import io.github.tavantuan24.asalife.art.stripState
import io.github.tavantuan24.asalife.art.AssetCatalog
import io.github.tavantuan24.asalife.art.floatingBubbleOutfitAssetKey
import io.github.tavantuan24.asalife.art.toOutfitId
import io.github.tavantuan24.asalife.art.toStripState
import io.github.tavantuan24.asalife.domain.overlay.FloatingAsaAppearance
import io.github.tavantuan24.asalife.domain.overlay.BubbleSize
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
    motionAllowed: Boolean,
    onTap: () -> Unit,
    onDrag: (Float, Float) -> Unit,
    onDragEnd: () -> Unit,
    appearance: FloatingAsaAppearance? = null,
    modifier: Modifier = Modifier,
    onDragStart: () -> Unit = {},
    onDragCancel: () -> Unit = {},
) {
    var elapsed by remember { mutableLongStateOf(0L) }
    var dragPhase by remember { mutableStateOf(FloatingAsaDragPhase.NONE) }
    var dragElapsed by remember { mutableLongStateOf(0L) }
    var gesture by remember { mutableIntStateOf(0) }
    // A new gesture invalidates any opacity from the previous release immediately.
    var fadingGesture by remember { mutableIntStateOf(-1) }
    val opacity = remember { Animatable(1f) }
    var failedStrip by remember { mutableStateOf<String?>(null) }
    val scheduleStrip = appearance?.let {
        AsaSpriteRegistry.strip(it.outfit.toOutfitId(), it.motion.toStripState(), it.wearBeret)
    }
    val useFallback = failedStrip != null && scheduleStrip?.resourceName == failedStrip
    val displayedStrip = if (useFallback) null else scheduleStrip
    val resting = dragPhase == FloatingAsaDragPhase.NONE
    fun changeDragPhase(next: FloatingAsaDragPhase) {
        gesture += 1
        dragPhase = next
    }
    // The schedule clock restarts after a landing, so its motion begins again from the first cell.
    LaunchedEffect(motionAllowed, displayedStrip, resting) {
        elapsed = 0L
        if (!motionAllowed || !resting) return@LaunchedEffect
        val started = TimeSource.Monotonic.markNow()
        while (isActive) {
            elapsed = started.elapsedNow().inWholeMilliseconds
            val wait = displayedStrip?.let { AsaSpritePlayback.millisUntilNextCell(it, elapsed) }
                ?: AsaSpritePlayback.DEFAULT_TICK_MS
            delay(wait)
        }
    }
    val dragOutfit = floatingDragOutfit(appearance)
    LaunchedEffect(dragOutfit, motionAllowed) {
        if (!motionAllowed) return@LaunchedEffect
        // Warm both drag sheets so picking Asa up does not wait on a decode.
        listOf(AsaStripState.DRAG, AsaStripState.LAND).forEach { state ->
            SpriteImageCache.preload(AsaSpriteRegistry.strip(dragOutfit, state, beret = false).resourceName)
        }
    }
    LaunchedEffect(gesture, motionAllowed, dragOutfit, scheduleStrip) {
        val currentGesture = gesture
        fadingGesture = -1
        opacity.snapTo(1f)
        dragElapsed = 0L
        if (!motionAllowed) {
            dragPhase = FloatingAsaDragPhase.NONE
            return@LaunchedEffect
        }
        val strip = floatingDragStrip(appearance, dragPhase) ?: return@LaunchedEffect
        val started = TimeSource.Monotonic.markNow()
        while (isActive) {
            dragElapsed = started.elapsedNow().inWholeMilliseconds
            if (dragPhase == FloatingAsaDragPhase.LANDING && floatingLandingDone(appearance, dragElapsed)) {
                val next = floatingLandingReturn(appearance?.motion, scheduleStrip)
                failedStrip = if (next == FloatingLandingReturn.FALLBACK) scheduleStrip?.resourceName else null
                val fade = next == FloatingLandingReturn.FADE
                if (fade) {
                    fadingGesture = currentGesture
                    opacity.animateTo(0f, tween(60, easing = LinearEasing))
                }
                elapsed = 0L
                dragPhase = FloatingAsaDragPhase.NONE
                if (fade) {
                    opacity.animateTo(1f, tween(90, easing = LinearEasing))
                    fadingGesture = -1
                }
                break
            }
            val remaining = AsaSpritePlayback.timelineMs(strip) - dragElapsed
            val next = AsaSpritePlayback.millisUntilNextCell(strip, dragElapsed)
            delay(if (strip.loop) next else next.coerceAtMost(remaining.coerceAtLeast(1L)))
        }
    }
    BubbleBody(
        size = size,
        motionAllowed = motionAllowed,
        elapsed = elapsed,
        appearance = if (resting && useFallback) null else appearance,
        dragPhase = dragPhase,
        dragElapsed = dragElapsed,
        onHold = {
            if (motionAllowed) changeDragPhase(FloatingAsaDragPhase.HELD)
            onDragStart()
        },
        onRelease = { changeDragPhase(floatingDragReleased(motionAllowed)) },
        onTap = onTap,
        onDrag = onDrag,
        onDragEnd = onDragEnd,
        onCancel = {
            changeDragPhase(FloatingAsaDragPhase.NONE)
            onDragCancel()
        },
        modifier = modifier,
        spriteModifier = Modifier.graphicsLayer {
            alpha = if (motionAllowed && fadingGesture == gesture) opacity.value else 1f
        },
    )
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
    onRelease: () -> Unit,
    onTap: () -> Unit,
    onDrag: (Float, Float) -> Unit,
    onDragEnd: () -> Unit,
    onCancel: () -> Unit,
    modifier: Modifier,
    spriteModifier: Modifier,
) {
    val hold by rememberUpdatedState(onHold)
    val release by rememberUpdatedState(onRelease)
    val move by rememberUpdatedState(onDrag)
    val finish by rememberUpdatedState(onDragEnd)
    val cancel by rememberUpdatedState(onCancel)
    val description = stringResource(Res.string.overlay_bubble_description)
    val dragState = dragPhase.stripState()
    val openLabel = stringResource(Res.string.wp7_bubble_open)
    Box(
        modifier = modifier
            .size(size.dp.dp)
            .testTag("floating_asa_character")
            // A drag only starts past touch slop, so taps need their own handler (and TalkBack gets a click action).
            // Asa is picked up once the drag starts and lands when it ends or is cancelled.
            .pointerInput(Unit) {
                detectDragGestures(
                    onDragStart = { hold() },
                    onDragEnd = {
                        release()
                        finish()
                    },
                    onDragCancel = { cancel() },
                    onDrag = { change, drag ->
                        change.consume()
                        move(drag.x, drag.y)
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
            modifier = spriteModifier.size(size.dp.dp),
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
