package io.github.tavantuan24.asalife.live2d

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.view.View
import android.view.ViewGroup
import androidx.compose.foundation.layout.Box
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
import io.github.tavantuan24.asalife.domain.chat.ChatReaction
import io.github.tavantuan24.asalife.platform.Live2DModelInfo
import java.util.concurrent.CancellationException

@Composable
fun Live2DStage(
    model: Live2DModelInfo?,
    motionAllowed: Boolean,
    onTap: () -> Unit,
    onFailed: () -> Unit,
    modifier: Modifier = Modifier,
    onProgress: ((Int) -> Unit)? = null,
    reaction: ChatReaction? = null,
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
            onProgress = onProgress,
            reaction = reaction,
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
    onProgress: ((Int) -> Unit)? = null,
    reaction: ChatReaction? = null,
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
    val loading = remember { mutableStateOf(false) }
    val still = remember { mutableStateOf<ImageBitmap?>(null) }
    // Outfit loading pop-up: the stage being loaded, and whether its first frame is on screen.
    val progressStage = remember { mutableStateOf<Live2DTextureView?>(null) }
    val ready = remember { mutableStateOf(false) }
    val awaitFirstFrame = { view: Live2DTextureView ->
        loading.value = true
        progressStage.value = view
        view.onFrameShown = {
            loading.value = false
            ready.value = true
        }
    }
    val reportProgress = rememberUpdatedState(onProgress)
    if (onProgress != null) {
        LaunchedEffect(Unit) {
            while (true) {
                val percent = if (ready.value) 100 else progressStage.value?.loadProgress()?.coerceAtMost(99) ?: 0
                reportProgress.value?.invoke(percent)
                if (percent == 100) break
                delay(PROGRESS_POLL_MS)
            }
        }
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
                    // Already loaded: nothing left to wait for.
                    ready.value = true
                    if (cover.value != null) kept.onFrameShown = { cover.value = null }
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
                view.showReaction(reaction)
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
    val stillFrame = still.value
    if (loading.value && stillFrame != null) {
        Box(
            Modifier
                .fillMaxSize()
                .testTag("live2d_still")
                .drawBehind {
                    // A stage of another size (font scale, rotation) would stretch Asa; show nothing then.
                    if (stillFrame.width == size.width.toInt() && stillFrame.height == size.height.toInt()) drawImage(stillFrame)
                },
        )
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
private const val PROGRESS_POLL_MS = 100L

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
