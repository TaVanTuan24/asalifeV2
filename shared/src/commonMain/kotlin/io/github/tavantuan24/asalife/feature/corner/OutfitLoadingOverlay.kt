package io.github.tavantuan24.asalife.feature.corner

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import io.github.tavantuan24.asalife.app.components.AsaPrimaryButton
import io.github.tavantuan24.asalife.app.theme.AsaDesign
import io.github.tavantuan24.asalife.app.theme.AsaSpacing
import io.github.tavantuan24.asalife.app.theme.clayLip
import io.github.tavantuan24.asalife.art.ShopItemArtwork
import io.github.tavantuan24.asalife.domain.model.CompanionEquipment
import io.github.tavantuan24.asalife.app.components.CloseOnBack
import io.github.tavantuan24.asalife.platform.Live2DModelRegistry
import io.github.tavantuan24.asalife.resources.Res
import io.github.tavantuan24.asalife.resources.outfit_loading_default_done
import io.github.tavantuan24.asalife.resources.outfit_loading_default_title
import io.github.tavantuan24.asalife.resources.outfit_loading_done
import io.github.tavantuan24.asalife.resources.outfit_loading_progress
import io.github.tavantuan24.asalife.resources.outfit_loading_ready
import io.github.tavantuan24.asalife.resources.outfit_loading_see_asa
import io.github.tavantuan24.asalife.resources.outfit_loading_step_frame
import io.github.tavantuan24.asalife.resources.outfit_loading_step_model
import io.github.tavantuan24.asalife.resources.outfit_loading_step_motion
import io.github.tavantuan24.asalife.resources.outfit_loading_step_texture
import io.github.tavantuan24.asalife.resources.outfit_loading_title
import io.github.tavantuan24.asalife.resources.outfit_loading_wait
import org.jetbrains.compose.resources.stringResource

/** The outfit Asa is changing into; its Live2D model loads behind the pop-up. */
data class OutfitLoad(val assetKey: String?, val name: String?)

/** True when [after] needs another Live2D model than [before] (the first known equipment is not a change). */
fun outfitModelChanged(before: CompanionEquipment?, after: CompanionEquipment): Boolean =
    before != null &&
        Live2DModelRegistry.OUTFIT_MODELS[before.outfitAssetKey] != Live2DModelRegistry.OUTFIT_MODELS[after.outfitAssetKey]

/**
 * Pop-up "A · Thẻ đất sét": Asa's new Live2D model loads in [stage] (under the outfit art)
 * while the bar shows [progress] (0-100). Taps and Back are held until [done]; the stage is then
 * kept for Home, so Asa shows there at once.
 */
@Composable
fun OutfitLoadingOverlay(
    load: OutfitLoad,
    progress: Int,
    done: Boolean,
    onSeeAsa: () -> Unit,
    onDismiss: () -> Unit,
    stage: @Composable () -> Unit,
) {
    val shown by animateFloatAsState(progress.coerceIn(0, 100).toFloat(), tween(PROGRESS_ANIMATION_MS), label = "outfit_load")
    val percent = if (done) 100 else shown.toInt().coerceAtMost(99)
    CloseOnBack(enabled = true) { if (done) onDismiss() }
    Box(
        Modifier
            .fillMaxSize()
            .background(Color(0x7A292332))
            // Swallows taps on the screen behind until Asa is ready (no semantics: TalkBack uses Back).
            .pointerInput(done) { detectTapGestures { if (done) onDismiss() } }
            .padding(AsaSpacing.lg)
            .testTag("outfit_loading"),
        contentAlignment = Alignment.Center,
    ) {
        val cardShape = RoundedCornerShape(32.dp)
        Column(
            Modifier
                .widthIn(max = 420.dp)
                .fillMaxWidth()
                .clayLip(MaterialTheme.colorScheme.primaryContainer, cardShape, 8.dp)
                .background(MaterialTheme.colorScheme.surface, cardShape)
                // Taps on the card itself do nothing.
                .pointerInput(Unit) { detectTapGestures { } }
                .padding(start = AsaSpacing.lg, end = AsaSpacing.lg, top = 28.dp, bottom = AsaSpacing.lg),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(AsaSpacing.md),
        ) {
            Box(Modifier.size(132.dp).clip(CircleShape), contentAlignment = Alignment.Center) {
                // The model draws its first frames here, hidden by the art on top.
                Box(Modifier.fillMaxSize()) { stage() }
                Box(
                    Modifier.fillMaxSize().background(MaterialTheme.colorScheme.secondaryContainer),
                    contentAlignment = Alignment.Center,
                ) {
                    load.assetKey?.let { key ->
                        ShopItemArtwork(assetKey = key, contentDescription = null, expand = true, modifier = Modifier.size(124.dp))
                    }
                }
            }
            val name = load.name
            val title = when {
                name == null && done -> stringResource(Res.string.outfit_loading_default_done)
                name == null -> stringResource(Res.string.outfit_loading_default_title)
                done -> stringResource(Res.string.outfit_loading_done, name)
                else -> stringResource(Res.string.outfit_loading_title, name)
            }
            Text(
                title,
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.ExtraBold),
                textAlign = TextAlign.Center,
                modifier = Modifier.semantics { heading() },
            )
            Text(
                stringResource(stepFor(percent, done)),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
            )
            val progressLabel = stringResource(Res.string.outfit_loading_progress)
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(AsaSpacing.sm),
            ) {
                Box(
                    Modifier
                        .weight(1f)
                        .height(14.dp)
                        .clip(CircleShape)
                        .background(AsaDesign.colors.surfaceRaised)
                        .semantics {
                            contentDescription = progressLabel
                            progressBarRangeInfo = ProgressBarRangeInfo(percent / 100f, 0f..1f)
                        }
                        .testTag("outfit_loading_bar"),
                ) {
                    Box(
                        Modifier
                            .fillMaxHeight()
                            .fillMaxWidth(percent / 100f)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primary),
                    )
                }
                Text(
                    "$percent%",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.widthIn(min = 48.dp).testTag("outfit_loading_percent"),
                    textAlign = TextAlign.End,
                )
            }
            AsaPrimaryButton(
                label = stringResource(Res.string.outfit_loading_see_asa),
                onClick = onSeeAsa,
                enabled = done,
                loading = !done,
                loadingLabel = stringResource(Res.string.outfit_loading_wait),
                modifier = Modifier.fillMaxWidth().testTag("outfit_loading_see_asa"),
            )
        }
    }
}

/** Keeps a stuck load from trapping the user: after [timeoutMs] the pop-up lets go anyway. */
@Composable
fun OutfitLoadingTimeout(load: OutfitLoad, timeoutMs: Long = LOAD_TIMEOUT_MS, onTimeout: () -> Unit) {
    LaunchedEffect(load) {
        kotlinx.coroutines.delay(timeoutMs)
        onTimeout()
    }
}

private fun stepFor(percent: Int, done: Boolean) = when {
    done -> Res.string.outfit_loading_ready
    percent < 30 -> Res.string.outfit_loading_step_model
    percent < 85 -> Res.string.outfit_loading_step_motion
    percent < 95 -> Res.string.outfit_loading_step_texture
    else -> Res.string.outfit_loading_step_frame
}

private const val PROGRESS_ANIMATION_MS = 450
private const val LOAD_TIMEOUT_MS = 20_000L
