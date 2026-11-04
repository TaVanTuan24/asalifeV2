package io.github.tavantuan24.asalife.art

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import org.jetbrains.compose.resources.imageResource
import kotlin.math.roundToInt

@Composable
fun AsaCharacter(
    expression: AsaExpression,
    modifier: Modifier = Modifier,
    outfitAssetKey: String = AssetCatalog.DEFAULT_OUTFIT,
    accessoryAssetKey: String? = null,
    eyewearAssetKey: String? = null,
    contentDescription: String,
    motionFrame: AsaMotionFrame = AsaMotionFrame.Still,
    eatingAssetKey: String? = null,
    decorative: Boolean = false,
    elapsedMillis: Long = 0L,
    motionAllowed: Boolean = motionFrame != AsaMotionFrame.Still,
    phase: AsaReactionPhase = if (eatingAssetKey != null) AsaReactionPhase.EATING else AsaReactionPhase.REST,
) {
    val layout = AsaSpritePlayback.layout(
        outfitAssetKey = outfitAssetKey,
        headwearAssetKey = accessoryAssetKey,
        eyewearAssetKey = eyewearAssetKey,
        expression = expression,
        phase = phase,
        elapsedMs = if (motionAllowed) elapsedMillis else 0L,
        motionAllowed = motionAllowed,
    )
    val body = imageResource(artDrawable(layout.strip.resourceName))
    val overlay = layout.overlay?.let { imageResource(artDrawable(it.resourceName)) }
    val fx = AsaSpritePlayback.fxFor(phase)
    val fxBitmap = fxBitmap(fx)
    val food = eatingAssetKey?.let(AssetCatalog::itemArtworkFor)?.takeIf { it != ItemArtwork.UNKNOWN }
    val foodBitmap = food?.let(AssetCatalog::resourceName)?.let { imageResource(artDrawable(it)) }
    val semanticsModifier = if (decorative) {
        Modifier.clearAndSetSemantics { }
    } else {
        Modifier.semantics {
            this.contentDescription = contentDescription
            role = Role.Image
        }
    }
    Canvas(modifier.then(semanticsModifier)) {
        val scale = size.width / layout.strip.frameWidth.toFloat()
        val drawW = layout.strip.frameWidth * scale
        val drawH = layout.strip.frameHeight * scale
        val left = (size.width - drawW) / 2f
        val top = size.height - drawH
        drawStrip(body, layout.frameIndex, layout.strip.frameWidth, layout.strip.frameHeight, left, top, drawW, drawH)
        if (overlay != null && layout.overlay != null) {
            val overlayTop = top + layout.overlayOffsetY * scale
            val overlayH = layout.overlay.frameHeight * scale
            drawStrip(
                overlay,
                layout.frameIndex.coerceAtMost(layout.overlay.frames - 1),
                layout.overlay.frameWidth,
                layout.overlay.frameHeight,
                left,
                overlayTop,
                drawW,
                overlayH,
            )
        }
        if (fxBitmap != null && fx != AsaFx.NONE) {
            val fxStrip = fxStrip(fx)
            val fxIndex = AsaSpritePlayback.frameIndex(elapsedMillis, fxStrip.frames, fxStrip.fps, loop = true)
            val fxSize = size.minDimension * 0.34f
            drawStrip(fxBitmap, fxIndex, 256, 256, size.width - fxSize, 0f, fxSize, fxSize)
        }
        if (foodBitmap != null) {
            val foodSize = size.minDimension * 0.22f
            drawImage(
                image = foodBitmap,
                dstOffset = IntOffset(0, (size.height - foodSize).roundToInt()),
                dstSize = IntSize(foodSize.roundToInt(), foodSize.roundToInt()),
            )
        }
    }
}

@Composable
fun AsaSpritePreview(
    resourceName: String,
    modifier: Modifier = Modifier,
    frameWidth: Int = 384,
    frameHeight: Int = 384,
    frameIndex: Int = 0,
) {
    val bitmap = imageResource(artDrawable(resourceName))
    Canvas(modifier) {
        drawStrip(bitmap, frameIndex, frameWidth, frameHeight, 0f, 0f, size.width, size.height)
    }
}

@Composable
private fun fxBitmap(fx: AsaFx): ImageBitmap? {
    val name = when (fx) {
        AsaFx.COINS -> "fx_coins_8f_256"
        AsaFx.HEARTS -> "fx_hearts_8f_256"
        AsaFx.SPARKLE -> "fx_sparkle_9f_256"
        AsaFx.NONE -> return null
    }
    return imageResource(artDrawable(name))
}

private fun fxStrip(fx: AsaFx): SpriteStrip = when (fx) {
    AsaFx.COINS -> SpriteStrip("fx_coins", "fx_coins_8f_256", 8, 256, 256, 8, true, 0, false, emptyList())
    AsaFx.HEARTS -> SpriteStrip("fx_hearts", "fx_hearts_8f_256", 8, 256, 256, 8, true, 0, false, emptyList())
    AsaFx.SPARKLE -> SpriteStrip("fx_sparkle", "fx_sparkle_9f_256", 9, 256, 256, 8, true, 0, false, emptyList())
    AsaFx.NONE -> error("no fx")
}

private fun DrawScope.drawStrip(
    bitmap: ImageBitmap,
    frameIndex: Int,
    frameWidth: Int,
    frameHeight: Int,
    left: Float,
    top: Float,
    drawW: Float,
    drawH: Float,
) {
    val index = frameIndex.coerceAtLeast(0)
    drawImage(
        image = bitmap,
        srcOffset = IntOffset(index * frameWidth, 0),
        srcSize = IntSize(frameWidth, frameHeight),
        dstOffset = IntOffset(left.roundToInt(), top.roundToInt()),
        dstSize = IntSize(drawW.roundToInt().coerceAtLeast(1), drawH.roundToInt().coerceAtLeast(1)),
    )
}
