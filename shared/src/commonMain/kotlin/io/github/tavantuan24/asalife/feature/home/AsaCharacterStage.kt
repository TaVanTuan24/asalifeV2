package io.github.tavantuan24.asalife.feature.home

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsPropertyKey
import androidx.compose.ui.semantics.SemanticsPropertyReceiver
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import io.github.tavantuan24.asalife.art.AsaCharacter
import io.github.tavantuan24.asalife.art.AsaExpression
import io.github.tavantuan24.asalife.art.AsaMotion
import io.github.tavantuan24.asalife.art.AsaMotionFrame
import io.github.tavantuan24.asalife.art.AsaReactionPhase
import io.github.tavantuan24.asalife.art.AsaRoom
import io.github.tavantuan24.asalife.art.AssetCatalog
import io.github.tavantuan24.asalife.domain.model.EquippedDecoration
import io.github.tavantuan24.asalife.resources.Res
import io.github.tavantuan24.asalife.resources.asa_eating_description
import io.github.tavantuan24.asalife.resources.asa_tap_action
import kotlin.coroutines.coroutineContext
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.isActive
import org.jetbrains.compose.resources.stringResource

val AsaMotionSampleKey = SemanticsPropertyKey<String>("AsaMotionSample")
var SemanticsPropertyReceiver.asaMotionSample by AsaMotionSampleKey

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
) {
    val expression = presentation.animation.expression
    val eatingKey = presentation.animation.eatingAssetKey
    val motion = rememberAsaMotion(motionAllowed, expression, eatingKey)
    val frame = motion.frame
    val stateText = asaDescription(expression)
    val action = stringResource(Res.string.asa_tap_action)
    val worn = listOfNotNull(outfitName, accessoryName, eyewearName, decorationName).joinToString(", ")
    val eating = if (eatingKey != null && foodName != null) {
        stringResource(Res.string.asa_eating_description, foodName)
    } else {
        null
    }
    val description = listOf(action, stateText, eating, worn.takeIf { it.isNotBlank() }).filterNotNull().joinToString(". ")
    val width = if (compact) 160.dp else 220.dp
    val height = if (compact) 190.dp else 280.dp
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        presentation.bubbleLine?.let { line ->
            DialogueBubble(line)
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .testTag("asa_character")
                .clickable(onClick = onTap, role = Role.Button)
                .semantics {
                    role = Role.Button
                    contentDescription = description
                },
        ) {
            Box(
                Modifier
                    .testTag("asa_motion")
                    .size(48.dp)
                    .semantics { asaMotionSample = frame.encodedSample() },
            )
            Box(Modifier.testTag("asa_state_" + expression.name).size(48.dp))
            AsaRoom(
                decorationAssetKey = decorationAssetKey,
                decorations = decorations,
                modifier = Modifier.size(width, height),
            ) {
                AsaCharacter(
                    expression = expression,
                    outfitAssetKey = outfitAssetKey ?: AssetCatalog.DEFAULT_OUTFIT,
                    accessoryAssetKey = accessoryAssetKey,
                    eyewearAssetKey = eyewearAssetKey,
                    contentDescription = description,
                    motionFrame = frame,
                    eatingAssetKey = eatingKey,
                    decorative = true,
                    elapsedMillis = motion.elapsedMillis,
                    motionAllowed = motionAllowed && frame != AsaMotionFrame.Still,
                    phase = presentation.animation.phase,
                    modifier = Modifier.size(width, height),
                )
            }
            if (presentation.animation.phase == AsaReactionPhase.EATING) {
                Box(Modifier.testTag("asa_eating").size(48.dp))
            }
        }
    }
}

private data class AsaMotionSample(val frame: AsaMotionFrame, val elapsedMillis: Long)

@Composable
private fun rememberAsaMotion(
    motionAllowed: Boolean,
    expression: AsaExpression,
    eatingKey: String?,
): AsaMotionSample {
    var frame by remember { mutableStateOf(AsaMotionFrame.Still) }
    var elapsed by remember { mutableLongStateOf(0L) }
    val epochs = remember { intArrayOf(0) }
    LaunchedEffect(motionAllowed, expression, eatingKey) {
        val epoch = ++epochs[0]
        fun ownsFrame() = epochs[0] == epoch
        if (!motionAllowed) {
            if (ownsFrame()) {
                frame = AsaMotionFrame.Still
                elapsed = 0L
            }
            return@LaunchedEffect
        }
        coroutineContext.motionScale()
        snapshotFlow { coroutineContext.motionScale() }.collectLatest { scale ->
            if (!ownsFrame()) return@collectLatest
            if (scale <= 0f) {
                frame = AsaMotionFrame.Still
                elapsed = 0L
                return@collectLatest
            }
            var lastNanos = 0L
            var elapsedMs = 0.0
            while (isActive && ownsFrame()) {
                val liveScale = coroutineContext.motionScale()
                    if (liveScale <= 0f) {
                    frame = AsaMotionFrame.Still
                    elapsed = 0L
                    snapshotFlow { coroutineContext.motionScale() }.first { it > 0f }
                    lastNanos = 0L
                    elapsedMs = 0.0
                    continue
                }
                withInfiniteAnimationFrameNanos { now ->
                    if (!ownsFrame()) return@withInfiniteAnimationFrameNanos
                    if (lastNanos == 0L) {
                        lastNanos = now
                        frame = AsaMotion.frame(0L, expression, eatingKey, true)
                        elapsed = 0L
                    } else {
                        val deltaMs = (now - lastNanos).coerceAtLeast(0L) / 1_000_000.0
                        lastNanos = now
                        elapsedMs += AsaMotion.scaledDeltaMillis(deltaMs, liveScale)
                        elapsed = elapsedMs.toLong()
                        frame = AsaMotion.frame(elapsed, expression, eatingKey, true)
                    }
                }
            }
        }
    }
    return AsaMotionSample(frame, elapsed)
}

private fun kotlin.coroutines.CoroutineContext.motionScale(): Float =
    this[MotionDurationScale]?.scaleFactor ?: 1f
