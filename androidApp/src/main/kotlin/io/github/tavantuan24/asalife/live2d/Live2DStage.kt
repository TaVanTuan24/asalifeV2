package io.github.tavantuan24.asalife.live2d

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.view.View
import android.view.ViewGroup
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource as androidPainterResource
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.zIndex
import io.github.tavantuan24.asalife.R
import io.github.tavantuan24.asalife.art.artDrawable
import org.jetbrains.compose.resources.imageResource
import org.jetbrains.compose.resources.painterResource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.ui.Alignment
import androidx.compose.ui.platform.LocalDensity
import io.github.tavantuan24.asalife.art.AssetCatalog
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.unit.IntSize
import kotlinx.coroutines.delay
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import io.github.tavantuan24.asalife.platform.Live2DModelInfo
import java.util.concurrent.CancellationException

@Composable
fun Live2DStage(
    model: Live2DModelInfo?,
    motionAllowed: Boolean,
    onTap: () -> Unit,
    onFailed: () -> Unit,
    modifier: Modifier = Modifier,
    outfitAssetKey: String? = null,
) {
    // Changing outfit swaps the model; the cached view belongs to the old one.
    key(model?.modelJsonAssetPath) {
        Live2DStageHost(
            model = model,
            motionAllowed = motionAllowed,
            onTap = onTap,
            onFailed = onFailed,
            modifier = modifier,
            stageFactory = null,
            outfitAssetKey = outfitAssetKey,
        )
    }
}

@Composable
internal fun Live2DStageHost(
    model: Live2DModelInfo?,
    motionAllowed: Boolean,
    onTap: () -> Unit,
    onFailed: () -> Unit,
    modifier: Modifier = Modifier,
    stageFactory: ((Context) -> View)?,
    outfitAssetKey: String? = null,
) {
    val context = LocalContext.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val reportFailure = rememberUpdatedState(onFailed)
    val reportTap = rememberUpdatedState(onTap)
    if (model == null) {
        LaunchedEffect(Unit) { reportFailure.value.invoke() }
        return
    }
    val mainThread = remember { Handler(Looper.getMainLooper()) }
    // Back from Settings: the kept stage gets a new window and needs a frame or
    // two before GL pixels show. Until then its last frame covers it, so Asa
    // never blinks out. Cleared by the first GL frame on screen (or 1.5 s).
    val cover = remember {
        mutableStateOf(
            if (stageFactory == null) Live2DStageCache.takeSnapshot(context, model.modelJsonAssetPath)?.asImageBitmap() else null,
        )
    }
    if (cover.value != null) {
        LaunchedEffect(Unit) {
            delay(COVER_TIMEOUT_MS)
            cover.value = null
        }
    }
    // A new stage loads its model on the GL thread, which takes seconds on slow GPUs.
    // Until its first frame, the frame saved when Home was last left stands in.
    val loading = remember { mutableStateOf(stageFactory == null) }
    val still = remember { mutableStateOf<ImageBitmap?>(null) }
    val awaitFirstFrame = { view: Live2DTextureView ->
        loading.value = true
        view.onFrameShown = { loading.value = false }
    }
    if (loading.value) {
        LaunchedEffect(Unit) {
            still.value = withContext(Dispatchers.IO) { Live2DStill.load(context, model.modelJsonAssetPath) }?.asImageBitmap()
        }
    }
    Box(modifier) {
    AndroidView(
        modifier = Modifier.fillMaxSize().testTag("live2d_stage"),
        factory = { viewContext ->
            var observer: LifecycleEventObserver? = null
            var stage: Live2DTextureView? = null
            try {
                val custom = stageFactory
                val kept = if (custom == null) Live2DStageCache.take(viewContext, model.modelJsonAssetPath) else null
                if (custom != null) {
                    custom(viewContext).also { if (it is Live2DTextureView) awaitFirstFrame(it) }
                } else if (kept != null) {
                    stage = kept
                    kept.onFrameShown = {
                        cover.value = null
                        loading.value = false
                    }
                    kept.setOnTap { reportTap.value.invoke() }
                    kept.failureListener = { reportFailure.value.invoke() }
                    val attached = stageObserver(kept, context, model.modelJsonAssetPath)
                    observer = attached
                    kept.lifecycleObserver = attached
                    lifecycle.addObserver(attached)
                    if (lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) kept.onResume() else kept.onPause()
                    kept
                } else {
                    val created = Live2DTextureView(viewContext)
                    stage = created
                    var renderer: AsaLive2DRenderer? = null
                    val bound = AsaLive2DRenderer(
                        context = context.applicationContext,
                        assets = context.applicationContext.assets,
                        modelJsonPath = model.modelJsonAssetPath,
                        onFailed = {
                            mainThread.post {
                                if (renderer?.isShuttingDown() != true) created.failureListener()
                            }
                        },
                    )
                    renderer = bound
                    created.failureListener = { reportFailure.value.invoke() }
                    created.bind(bound) { reportTap.value.invoke() }
                    created.layoutParams = ViewGroup.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT,
                    )
                    val attached = stageObserver(created, context, model.modelJsonAssetPath)
                    observer = attached
                    created.lifecycleObserver = attached
                    lifecycle.addObserver(attached)
                    if (!lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) {
                        created.onPause()
                    }
                    Live2DStageCache.adopt(created, viewContext, model.modelJsonAssetPath)
                    awaitFirstFrame(created)
                    created
                }
            } catch (error: CancellationException) {
                releaseFailedStage(lifecycle, observer, stage)
                throw error
            } catch (error: Throwable) {
                releaseFailedStage(lifecycle, observer, stage)
                mainThread.post { reportFailure.value.invoke() }
                View(viewContext)
            }
        },
        update = { view ->
            if (view !is Live2DTextureView) return@AndroidView
            try {
                view.setMotionAllowed(motionAllowed)
            } catch (error: CancellationException) {
                throw error
            } catch (error: Throwable) {
                mainThread.post { reportFailure.value.invoke() }
            }
        },
        onRelease = { view ->
            if (view is Live2DTextureView) {
                view.lifecycleObserver?.let { lifecycle.removeObserver(it) }
                view.lifecycleObserver = null
                view.onFrameShown = null
                if (!Live2DStageCache.park(view)) {
                    view.beginShutdown()
                    view.shutdownAndWait()
                }
            }
        },
    )
    if (loading.value && cover.value == null) {
        BoxWithConstraints(Modifier.fillMaxSize().zIndex(1f), contentAlignment = Alignment.BottomCenter) {
            val density = LocalDensity.current
            val stillFrame = still.value
            if (stillFrame != null && with(density) {
                    stillFrame.width == maxWidth.roundToPx() && stillFrame.height == maxHeight.roundToPx()
                }
            ) {
                Box(Modifier.fillMaxSize().testTag("live2d_still").drawBehind { drawImage(stillFrame) })
            } else {
                Live2DPlaceholder(
                    outfitAssetKey = outfitAssetKey,
                    modifier = Modifier.fillMaxWidth(0.62f).fillMaxHeight(0.65f).testTag("live2d_placeholder"),
                )
            }
        }
    }
    cover.value?.let { frame ->
        Box(
            Modifier
                .fillMaxSize()
                .testTag("live2d_cover")
                .drawBehind {
                    drawImage(frame, dstSize = IntSize(size.width.toInt(), size.height.toInt()))
                },
        )
    }
    }
}

@Composable
private fun Live2DPlaceholder(outfitAssetKey: String?, modifier: Modifier) {
    val strip = when (outfitAssetKey) {
        AssetCatalog.PAJAMA_OUTFIT -> "chibi_pajama_idle_6f_384"
        AssetCatalog.OFFICE_OUTFIT -> "chibi_office_idle_6f_384"
        else -> null
    }
    if (strip != null) {
        val frame = imageResource(artDrawable(strip))
        Canvas(modifier) {
            val side = size.minDimension.toInt()
            drawImage(
                image = frame,
                srcSize = IntSize(384, 384),
                dstOffset = IntOffset(((size.width - side) / 2).toInt(), (size.height - side).toInt()),
                dstSize = IntSize(side, side),
            )
        }
        return
    }
    val artwork = outfitAssetKey?.let { AssetCatalog.resourceName(AssetCatalog.itemArtworkFor(it)) }
    Image(
        painter = if (artwork == null) androidPainterResource(R.drawable.widget_asa_idle) else painterResource(artDrawable(artwork)),
        contentDescription = null,
        alignment = Alignment.BottomCenter,
        contentScale = ContentScale.Fit,
        modifier = modifier,
    )
}

/**
 * Pauses and resumes the stage with Home. On pause (leaving Home, while the
 * stage is still on screen) the current frame is kept for the cover above.
 */
private fun stageObserver(view: Live2DTextureView, context: Context, path: String) =
    LifecycleEventObserver { _, event ->
        when (event) {
            Lifecycle.Event.ON_PAUSE -> {
                Live2DStageCache.keepSnapshot(view, context, path)?.let { Live2DStill.save(it, context, path) }
                view.onPause()
            }
            Lifecycle.Event.ON_RESUME -> {
                Live2DStageCache.dropSnapshot()
                view.onResume()
            }
            else -> Unit
        }
    }

private const val COVER_TIMEOUT_MS = 1_500L

private fun releaseFailedStage(
    lifecycle: Lifecycle,
    observer: LifecycleEventObserver?,
    stage: Live2DTextureView?,
) {
    observer?.let { runCatching { lifecycle.removeObserver(it) } }
    stage?.let { failing ->
        if (Live2DStageCache.isHolding(failing)) {
            runCatching { Live2DStageCache.release() }
            return
        }
        failing.retained = false
        runCatching { failing.beginShutdown() }
        runCatching { failing.shutdownAndWait() }
    }
}
