package io.github.tavantuan24.asalife.feature.home

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.animation.core.withInfiniteAnimationFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.MotionDurationScale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsPropertyKey
import androidx.compose.ui.semantics.SemanticsPropertyReceiver
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.Dp
import io.github.tavantuan24.asalife.art.AsaCharacter
import io.github.tavantuan24.asalife.art.AsaExpression
import io.github.tavantuan24.asalife.art.AsaMotion
import io.github.tavantuan24.asalife.art.AsaMotionFrame
import io.github.tavantuan24.asalife.art.AsaReactionPhase
import io.github.tavantuan24.asalife.art.AsaRoom
import io.github.tavantuan24.asalife.art.AssetCatalog
import io.github.tavantuan24.asalife.domain.model.EquippedDecoration
import io.github.tavantuan24.asalife.resources.Res
import kotlin.math.PI
import kotlin.math.sin
import io.github.tavantuan24.asalife.resources.asa_eating_description
import io.github.tavantuan24.asalife.resources.asa_tap_action
import kotlin.coroutines.coroutineContext
import kotlin.time.TimeSource
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.isActive
import org.jetbrains.compose.resources.stringResource

val AsaMotionSampleKey = SemanticsPropertyKey<String>("AsaMotionSample")
var SemanticsPropertyReceiver.asaMotionSample by AsaMotionSampleKey
val AsaMotionGateKey = SemanticsPropertyKey<String>("AsaMotionGate")
var SemanticsPropertyReceiver.asaMotionGate by AsaMotionGateKey

fun AsaMotionFrame.encodedSample(): String =
    "$scale|$translateYDp|$eyesClosed|$foodOffsetDp"

@Composable
fun AsaCharacterStage(
    presentation: AsaPresentationState,
    outfitAssetKey: String?,
    accessoryAssetKey: String?,
    decorationAssetKey: String?,
    outfitName: String?,
    accessoryName: String?,
    decorationName: String?,
    foodName: String?,
    onTap: () -> Unit,
    motionAllowed: Boolean,
    modifier: Modifier = Modifier,
    compact: Boolean = false,
    eyewearAssetKey: String? = null,
    eyewearName: String? = null,
    decorations: List<EquippedDecoration> = emptyList(),
    immersive: Boolean = false,
    stageHeight: Dp? = null,
    showDialogue: Boolean = true,
) {
    val expression = presentation.animation.expression
    val eatingKey = presentation.animation.eatingAssetKey
    val motion = rememberAsaMotion(motionAllowed, expression, eatingKey)
    val stateText = asaDescription(expression)
    val action = stringResource(Res.string.asa_tap_action)
    val worn = listOfNotNull(outfitName, accessoryName, eyewearName, decorationName).joinToString(", ")
    val eating = if (eatingKey != null && foodName != null) {
        stringResource(Res.string.asa_eating_description, foodName)
    } else {
        null
    }
    val description = listOf(action, stateText, eating, worn.takeIf { it.isNotBlank() }).filterNotNull().joinToString(". ")
    val roomHeight = if (compact) 220.dp else 420.dp
    val resolvedRoomHeight = stageHeight ?: roomHeight
    val parallaxX = if (immersive && motionAllowed && motion.elapsed > 0L) {
        (sin((motion.elapsed % 4_000L) / 4_000.0 * 2.0 * PI) * 6.0).dp
    } else {
        0.dp
    }
    val stageModifier = if (immersive) modifier.fillMaxSize() else modifier.fillMaxWidth()
    Box(stageModifier) {
        Column(
            modifier = if (immersive) Modifier.fillMaxSize() else Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            if (!immersive) {
                if (showDialogue) {
                    presentation.bubbleLine?.let { line ->
                        DialogueBubble(line)
                    }
                }
            }
            Box(
                modifier = Modifier
                    .then(if (immersive) Modifier.fillMaxSize() else Modifier.fillMaxWidth())
                    .heightIn(min = 48.dp)
                    .testTag("asa_character")
                    .clickable(onClick = onTap, role = Role.Button)
                    .semantics {
                        role = Role.Button
                        contentDescription = description
                    },
            ) {
                MotionSample(motion)
                Box(Modifier.testTag("asa_state_" + expression.name).size(48.dp))
                AsaRoom(
                    decorationAssetKey = decorationAssetKey,
                    decorations = decorations,
                    modifier = if (immersive) {
                        Modifier.fillMaxSize()
                    } else {
                        Modifier.fillMaxWidth().height(resolvedRoomHeight).padding(bottom = if (stageHeight != null) 8.dp else 0.dp)
                    },
                ) {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.BottomCenter) {
                        if (immersive) {
                            Canvas(
                                Modifier
                                    .fillMaxWidth(0.42f)
                                    .height(18.dp)
                                    .padding(bottom = 6.dp),
                            ) {
                                drawOval(Color.Black.copy(alpha = 0.18f))
                            }
                        }
                        AsaCharacter(
                            expression = expression,
                            outfitAssetKey = outfitAssetKey ?: AssetCatalog.DEFAULT_OUTFIT,
                            accessoryAssetKey = accessoryAssetKey,
                            eyewearAssetKey = eyewearAssetKey,
                            contentDescription = description,
                            eatingAssetKey = eatingKey,
                            decorative = true,
                            elapsedReader = { motion.elapsed },
                            motionAllowed = motionAllowed,
                            phase = presentation.animation.phase,
                            modifier = if (immersive) {
                                Modifier.fillMaxWidth(0.7f).fillMaxHeight(0.5f).offset(x = parallaxX)
                            } else {
                                Modifier.fillMaxWidth(0.72f).fillMaxHeight(0.86f)
                            },
                        )
                    }
                }
                if (presentation.animation.phase == AsaReactionPhase.EATING) {
                    Box(Modifier.testTag("asa_eating").size(48.dp))
                }
            }
        }
        if (immersive) {
            if (showDialogue) {
                presentation.bubbleLine?.let { line ->
                    Box(Modifier.align(Alignment.TopCenter).padding(top = 8.dp, start = 24.dp, end = 72.dp)) {
                        DialogueBubble(line)
                    }
                }
            }
        }
    }
}

private class AsaMotionClock {
    var frame by mutableStateOf(AsaMotionFrame.Still)
    var elapsed by mutableLongStateOf(0L)
    var gate by mutableStateOf("paused")
}

@Composable
private fun MotionSample(clock: AsaMotionClock) {
    Box(
        Modifier
            .testTag("asa_motion")
            .size(48.dp)
            .semantics {
                asaMotionSample = clock.frame.encodedSample()
                asaMotionGate = clock.gate
            },
    )
}

@Composable
private fun rememberAsaMotion(
    motionAllowed: Boolean,
    expression: AsaExpression,
    eatingKey: String?,
): AsaMotionClock {
    val clock = remember { AsaMotionClock() }
    val epochs = remember { intArrayOf(0) }
    LaunchedEffect(motionAllowed, expression, eatingKey) {
        val epoch = ++epochs[0]
        fun ownsFrame() = epochs[0] == epoch
        if (ownsFrame()) clock.gate = if (motionAllowed) "running" else "paused"
        if (!motionAllowed) {
            if (ownsFrame()) {
                clock.frame = AsaMotionFrame.Still
                clock.elapsed = 0L
            }
            return@LaunchedEffect
        }
        coroutineContext.motionScale()
        snapshotFlow { coroutineContext.motionScale() }.collectLatest { scale ->
            if (!ownsFrame()) return@collectLatest
            if (scale <= 0f) {
                clock.frame = AsaMotionFrame.Still
                clock.elapsed = 0L
                return@collectLatest
            }
            var lastNanos = 0L
            var elapsedMs = 0.0
            while (isActive && ownsFrame()) {
                val liveScale = coroutineContext.motionScale()
                if (liveScale <= 0f) {
                    clock.frame = AsaMotionFrame.Still
                    clock.elapsed = 0L
                    snapshotFlow { coroutineContext.motionScale() }.first { it > 0f }
                    lastNanos = 0L
                    elapsedMs = 0.0
                    continue
                }
                val requested = TimeSource.Monotonic.markNow()
                var queuedNanos = -1L
                withInfiniteAnimationFrameNanos { now ->
                    // Queue time only. A slow callback must not look like a real vsync,
                    // or the idle gap below is skipped and Robolectric never returns.
                    if (queuedNanos < 0L) queuedNanos = requested.elapsedNow().inWholeNanoseconds
                    if (!ownsFrame()) return@withInfiniteAnimationFrameNanos
                    if (lastNanos == 0L) {
                        lastNanos = now
                        clock.frame = AsaMotion.frame(0L, expression, eatingKey, true)
                        clock.elapsed = 0L
                    } else {
                        val deltaMs = (now - lastNanos).coerceAtLeast(0L) / 1_000_000.0
                        lastNanos = now
                        elapsedMs += AsaMotion.scaledDeltaMillis(deltaMs, liveScale)
                        clock.elapsed = elapsedMs.toLong()
                        clock.frame = AsaMotion.frame(clock.elapsed, expression, eatingKey, true)
                    }
                }
                // An overdue vsync runs this frame immediately. Without a gap,
                // Robolectric's unbounded idle never returns.
                if (queuedNanos < 8_000_000L) delay(16)
            }
        }
    }
    return clock
}

private fun kotlin.coroutines.CoroutineContext.motionScale(): Float =
    this[MotionDurationScale]?.scaleFactor ?: 1f
