package io.github.tavantuan24.asalife.live2d

import android.os.Handler
import android.os.Looper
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

@Composable
fun Live2DStage(
    model: Live2DModelInfo?,
    motionAllowed: Boolean,
    onTap: () -> Unit,
    onFailed: () -> Unit,
    modifier: Modifier = Modifier,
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
            val stage = Live2DTextureView(viewContext)
            var renderer: AsaLive2DRenderer? = null
            val created = AsaLive2DRenderer(
                context = context.applicationContext,
                assets = context.applicationContext.assets,
                modelJsonPath = model.modelJsonAssetPath,
                onFailed = {
                    mainThread.post {
                        if (renderer?.isShuttingDown() != true) reportFailure.value.invoke()
                    }
                },
            )
            renderer = created
            stage.bind(created) { reportTap.value.invoke() }
            stage.layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT,
            )
            val observer = LifecycleEventObserver { _, event ->
                when (event) {
                    Lifecycle.Event.ON_PAUSE -> stage.onPause()
                    Lifecycle.Event.ON_RESUME -> stage.onResume()
                    else -> Unit
                }
            }
            stage.lifecycleObserver = observer
            lifecycle.addObserver(observer)
            if (!lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) {
                stage.onPause()
            }
            stage
        },
        update = { stage -> stage.setMotionAllowed(motionAllowed) },
        onRelease = { stage ->
            stage.beginShutdown()
            stage.lifecycleObserver?.let { lifecycle.removeObserver(it) }
            stage.shutdownAndWait()
        },
    )
}
