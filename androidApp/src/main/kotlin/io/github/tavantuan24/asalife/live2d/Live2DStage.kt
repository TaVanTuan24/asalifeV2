package io.github.tavantuan24.asalife.live2d

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.view.View
import android.view.ViewGroup
import androidx.compose.runtime.Composable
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
) {
    Live2DStageHost(
        model = model,
        motionAllowed = motionAllowed,
        onTap = onTap,
        onFailed = onFailed,
        modifier = modifier,
        stageFactory = null,
    )
}

@Composable
internal fun Live2DStageHost(
    model: Live2DModelInfo?,
    motionAllowed: Boolean,
    onTap: () -> Unit,
    onFailed: () -> Unit,
    modifier: Modifier = Modifier,
    stageFactory: ((Context) -> View)?,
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
    AndroidView(
        modifier = modifier.testTag("live2d_stage"),
        factory = { viewContext ->
            var observer: LifecycleEventObserver? = null
            var stage: Live2DTextureView? = null
            try {
                val custom = stageFactory
                if (custom != null) {
                    custom(viewContext)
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
                                if (renderer?.isShuttingDown() != true) reportFailure.value.invoke()
                            }
                        },
                    )
                    renderer = bound
                    created.bind(bound) { reportTap.value.invoke() }
                    created.layoutParams = ViewGroup.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT,
                    )
                    val attached = LifecycleEventObserver { _, event ->
                        when (event) {
                            Lifecycle.Event.ON_PAUSE -> created.onPause()
                            Lifecycle.Event.ON_RESUME -> created.onResume()
                            else -> Unit
                        }
                    }
                    observer = attached
                    created.lifecycleObserver = attached
                    lifecycle.addObserver(attached)
                    if (!lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) {
                        created.onPause()
                    }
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
                view.beginShutdown()
                view.lifecycleObserver?.let { lifecycle.removeObserver(it) }
                view.shutdownAndWait()
            }
        },
    )
}

private fun releaseFailedStage(
    lifecycle: Lifecycle,
    observer: LifecycleEventObserver?,
    stage: Live2DTextureView?,
) {
    observer?.let { runCatching { lifecycle.removeObserver(it) } }
    stage?.let { failing ->
        runCatching { failing.beginShutdown() }
        runCatching { failing.shutdownAndWait() }
    }
}
