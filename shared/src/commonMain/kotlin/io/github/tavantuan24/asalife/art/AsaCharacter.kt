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
    scheduleOutfit: AsaOutfitId? = null,
    scheduleState: AsaStripState? = null,
    scheduleBeret: Boolean = false,
    scheduleGlasses: Boolean = false,
) {
    fun layoutAt(elapsed: Long): CharacterLayout {
        val forcedOutfit = scheduleOutfit
        val forcedState = scheduleState
        return if (forcedOutfit != null && forcedState != null) {
            AsaSpritePlayback.scheduleLayout(
                outfit = forcedOutfit,
                state = forcedState,
                beret = scheduleBeret,
                glasses = scheduleGlasses,
                elapsedMs = elapsed,
                motionAllowed = motionAllowed,
            )
        } else {
            AsaSpritePlayback.layout(
                outfitAssetKey = outfitAssetKey,
                headwearAssetKey = accessoryAssetKey,
                eyewearAssetKey = eyewearAssetKey,
                expression = expression,
                phase = phase,
                elapsedMs = elapsed,
                motionAllowed = motionAllowed,
            )
        }
    }
    var ready by remember { mutableIntStateOf(0) }
    val steady = remember(
        outfitAssetKey,
        accessoryAssetKey,
        eyewearAssetKey,
        expression,
        phase,
        motionAllowed,
        scheduleOutfit,
        scheduleState,
        scheduleBeret,
        scheduleGlasses,
    ) {
        layoutAt(0L)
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
        val layout = layoutAt(elapsed)
        val freshBody = SpriteImageCache.peek(layout.strip.resourceName)
        val drawLayout: CharacterLayout
        val drawnBody: ImageBitmap
        if (freshBody != null) {
            drawLayout = layout
            drawnBody = freshBody
        } else {
            // Keep the whole steady pose. Mixing the new frame index into the old strip
            // samples the wrong cell and the wrong height.
            if (layout.strip.resourceName != steady.strip.resourceName) {
                SpriteImageCache.preload(layout.strip.resourceName)
            }
            val steadyBody = body ?: return@Canvas
            drawLayout = steady
            drawnBody = steadyBody
        }
        val scale = spriteScale(
            size.width,
            size.height,
            drawLayout.strip.frameWidth.toFloat(),
            drawLayout.strip.frameHeight.toFloat(),
        )
        val drawW = drawLayout.strip.frameWidth * scale
        val drawH = drawLayout.strip.frameHeight * scale
        val left = (size.width - drawW) / 2f
        val top = size.height - drawH
        val quality = spriteFilter(scale)
        drawStrip(
            drawnBody,
            drawLayout.frameIndex,
            drawLayout.strip.frameWidth,
            drawLayout.strip.frameHeight,
            drawLayout.strip.columns,
            left,
            top,
            drawW,
            drawH,
            quality,
        )
        val overlayStrip = drawLayout.overlay
        val drawnOverlay = overlayStrip?.let { strip ->
            SpriteImageCache.peek(strip.resourceName)
                ?: overlayBitmap?.takeIf { overlayName == strip.resourceName }
        }
        if (overlayStrip != null && drawnOverlay != null) {
            val overlayTop = top + drawLayout.overlayOffsetY * scale
            val overlayH = overlayStrip.frameHeight * scale
            drawStrip(
                drawnOverlay,
                drawLayout.frameIndex.coerceAtMost(overlayStrip.frames - 1),
                overlayStrip.frameWidth,
                overlayStrip.frameHeight,
                overlayStrip.columns,
                left,
                overlayTop,
                drawW,
                overlayH,
                quality,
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
            drawStrip(
                fxBitmap,
                fxIndex,
                256,
                256,
                fxStrip.frames,
                size.width - fxSize,
                size.height * 0.08f,
                fxSize,
                fxSize,
                spriteFilter(fxSize / 256f),
            )
        }
        if (foodBitmap != null) {
            // Source pixels of the clasped hand, measured up from the feet baseline
            // so a beret strip (extra pixels above the head) stays aligned.
            val handX = 248f
            val handAboveFeet = 132f
            val foodSize = min(drawW, drawH) * 0.22f
            val centerX = left + handX * scale
            val centerY = top + (drawLayout.strip.feetBaselineY - handAboveFeet) * scale
            drawImage(
                image = foodBitmap,
                dstOffset = IntOffset(
                    (centerX - foodSize * 0.45f).roundToInt(),
                    (centerY - foodSize * 0.55f).roundToInt(),
                ),
                dstSize = IntSize(foodSize.roundToInt().coerceAtLeast(1), foodSize.roundToInt().coerceAtLeast(1)),
                filterQuality = quality,
            )
        }
    }
}

/**
 * One scale for every strip. Body strips are 384 tall and beret strips are 448;
 * flooring each height on its own makes Asa jump (880/384 → 2, 880/448 → 1).
 * The fit always uses [AsaSpriteRegistry.BERET_HEIGHT]. [frameHeight] is only
 * checked so a bad strip still fails closed.
 *
 * An integer scale below 2 leaves a 1080×880 stage near 1×. Until the stage can
 * hold at least 2×, the fractional fit is used and [spriteFilter] selects
 * high-quality filtering.
 */
fun spriteScale(viewWidth: Float, viewHeight: Float, frameWidth: Float, frameHeight: Float): Float {
    if (viewWidth <= 0f || viewHeight <= 0f || frameWidth <= 0f || frameHeight <= 0f) return 1f
    val referenceHeight = AsaSpriteRegistry.BERET_HEIGHT.toFloat()
    val fit = min(viewWidth / frameWidth, viewHeight / referenceHeight)
    val whole = floor(fit)
    return if (whole >= 2f) whole else fit
}

/** Nearest-neighbor for every integer scale. Smoothing is only for a fractional scale under 2. */
internal fun spriteFilter(scale: Float): FilterQuality {
    val fractional = scale != floor(scale)
    return if (fractional && scale < 2f) FilterQuality.High else FilterQuality.None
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
        drawStrip(image, frameIndex, frameWidth, frameHeight, Int.MAX_VALUE, 0f, 0f, size.width, size.height, FilterQuality.None)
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
    columns: Int,
    left: Float,
    top: Float,
    drawW: Float,
    drawH: Float,
    quality: FilterQuality,
) {
    val index = frameIndex.coerceAtLeast(0)
    val perRow = columns.coerceAtLeast(1)
    drawImage(
        image = bitmap,
        srcOffset = IntOffset((index % perRow) * frameWidth, (index / perRow) * frameHeight),
        srcSize = IntSize(frameWidth, frameHeight),
        dstOffset = IntOffset(left.roundToInt(), top.roundToInt()),
        dstSize = IntSize(drawW.roundToInt().coerceAtLeast(1), drawH.roundToInt().coerceAtLeast(1)),
        filterQuality = quality,
    )
}
