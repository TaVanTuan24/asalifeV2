package io.github.tavantuan24.asalife.art

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import kotlin.math.floor
import kotlin.math.min
import kotlin.math.roundToInt
import kotlinx.coroutines.runBlocking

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
    elapsedReader: () -> Long = { elapsedMillis },
    motionAllowed: Boolean = motionFrame != AsaMotionFrame.Still,
    phase: AsaReactionPhase = if (eatingAssetKey != null) AsaReactionPhase.EATING else AsaReactionPhase.REST,
) {
    var ready by remember { mutableIntStateOf(0) }
    val steady = remember(outfitAssetKey, accessoryAssetKey, eyewearAssetKey, expression, phase, motionAllowed) {
        AsaSpritePlayback.layout(
            outfitAssetKey = outfitAssetKey,
            headwearAssetKey = accessoryAssetKey,
            eyewearAssetKey = eyewearAssetKey,
            expression = expression,
            phase = phase,
            elapsedMs = 0L,
            motionAllowed = motionAllowed,
        )
    }
    val body = rememberSprite(steady.strip.resourceName) { ready++ }
    val overlayName = steady.overlay?.resourceName
    val overlayBitmap = overlayName?.let { rememberSprite(it) { ready++ } }
    val fx = AsaSpritePlayback.fxFor(phase)
    val fxName = fxResource(fx)
    val fxBitmap = fxName?.let { rememberSprite(it) { ready++ } }
    val food = eatingAssetKey?.let(AssetCatalog::itemArtworkFor)?.takeIf { it != ItemArtwork.UNKNOWN }
    val foodName = food?.let(AssetCatalog::resourceName)
    val foodBitmap = foodName?.let { rememberSprite(it) { ready++ } }
    val semanticsModifier = if (decorative) {
        Modifier.clearAndSetSemantics { }
    } else {
        Modifier.semantics {
            this.contentDescription = contentDescription
            role = Role.Image
        }
    }
    Canvas(modifier.then(semanticsModifier)) {
        if (ready < 0) return@Canvas
        val elapsed = if (motionAllowed) elapsedReader() else 0L
        val layout = AsaSpritePlayback.layout(
            outfitAssetKey = outfitAssetKey,
            headwearAssetKey = accessoryAssetKey,
            eyewearAssetKey = eyewearAssetKey,
            expression = expression,
            phase = phase,
            elapsedMs = elapsed,
            motionAllowed = motionAllowed,
        )
        val drawnBody = SpriteImageCache.peek(layout.strip.resourceName) ?: body ?: return@Canvas
        if (layout.strip.resourceName != steady.strip.resourceName) {
            SpriteImageCache.preload(layout.strip.resourceName)
        }
        val scale = spriteScale(size.width, size.height, layout.strip.frameWidth.toFloat(), layout.strip.frameHeight.toFloat())
        val drawW = layout.strip.frameWidth * scale
        val drawH = layout.strip.frameHeight * scale
        val left = (size.width - drawW) / 2f
        val top = size.height - drawH
        drawStrip(drawnBody, layout.frameIndex, layout.strip.frameWidth, layout.strip.frameHeight, left, top, drawW, drawH)
        val drawnOverlay = layout.overlay?.let { SpriteImageCache.peek(it.resourceName) ?: overlayBitmap }
        if (drawnOverlay != null && layout.overlay != null) {
            val overlayTop = top + layout.overlayOffsetY * scale
            val overlayH = layout.overlay.frameHeight * scale
            drawStrip(
                drawnOverlay,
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
            val fxIndex = if (motionAllowed) {
                AsaSpritePlayback.frameIndex(elapsed, fxStrip.frames, fxStrip.fps, loop = true)
            } else {
                0
            }
            val fxSize = min(size.width, size.height) * 0.34f
            drawStrip(fxBitmap, fxIndex, 256, 256, size.width - fxSize, size.height * 0.08f, fxSize, fxSize)
        }
        if (foodBitmap != null) {
            val foodSize = min(drawW, drawH) * 0.28f
            drawImage(
                image = foodBitmap,
                dstOffset = IntOffset(
                    (left + drawW * 0.56f).roundToInt(),
                    (top + drawH * 0.58f).roundToInt(),
                ),
                dstSize = IntSize(foodSize.roundToInt().coerceAtLeast(1), foodSize.roundToInt().coerceAtLeast(1)),
                filterQuality = FilterQuality.None,
            )
        }
    }
}

fun spriteScale(viewWidth: Float, viewHeight: Float, frameWidth: Float, frameHeight: Float): Float {
    if (viewWidth <= 0f || viewHeight <= 0f || frameWidth <= 0f || frameHeight <= 0f) return 1f
    val fit = min(viewWidth / frameWidth, viewHeight / frameHeight)
    val whole = floor(fit)
    return if (whole >= 1f) whole else fit
}

@Composable
fun AsaSpritePreview(
    resourceName: String,
    modifier: Modifier = Modifier,
    frameWidth: Int = 384,
    frameHeight: Int = 384,
    frameIndex: Int = 0,
) {
    val bitmap = rememberSprite(resourceName) {}
    Canvas(modifier) {
        val image = bitmap ?: return@Canvas
        drawStrip(image, frameIndex, frameWidth, frameHeight, 0f, 0f, size.width, size.height)
    }
}

@Composable
private fun rememberSprite(name: String, onLoaded: () -> Unit): ImageBitmap? {
    var bitmap by remember(name) { mutableStateOf(SpriteImageCache.peek(name)) }
    if (bitmap == null && spriteLoadsBlockForTests()) {
        bitmap = runBlocking { SpriteImageCache.load(name) }
    }
    LaunchedEffect(name) {
        val loaded = SpriteImageCache.load(name)
        if (bitmap == null) {
            bitmap = loaded
            onLoaded()
        }
    }
    return bitmap
}

private fun fxResource(fx: AsaFx): String? = when (fx) {
    AsaFx.COINS -> "fx_coins_8f_256"
    AsaFx.HEARTS -> "fx_hearts_8f_256"
    AsaFx.SPARKLE -> "fx_sparkle_9f_256"
    AsaFx.NONE -> null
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
        filterQuality = FilterQuality.None,
    )
}
