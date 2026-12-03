package io.github.tavantuan24.asalife.feature.overlay

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.testTag
import androidx.compose.ui.unit.dp
import io.github.tavantuan24.asalife.app.theme.AsaShapes
import io.github.tavantuan24.asalife.app.theme.AsaSpacing
import io.github.tavantuan24.asalife.art.AsaCharacter
import io.github.tavantuan24.asalife.art.AsaExpression
import io.github.tavantuan24.asalife.art.AsaOutfitId
import io.github.tavantuan24.asalife.art.AsaStripState
import io.github.tavantuan24.asalife.domain.overlay.BubbleSize
import io.github.tavantuan24.asalife.resources.Res
import io.github.tavantuan24.asalife.resources.overlay_size_l
import io.github.tavantuan24.asalife.resources.overlay_size_m
import io.github.tavantuan24.asalife.resources.overlay_size_s
import io.github.tavantuan24.asalife.resources.wp7_preview_description
import io.github.tavantuan24.asalife.resources.wp7_preview_label
import org.jetbrains.compose.resources.stringResource

/**
 * In-app picture of Asa nổi at its real size over an illustrated app. Needs no overlay permission.
 */
@Composable
fun FloatingAsaPreview(size: BubbleSize, modifier: Modifier = Modifier) {
    val scheme = MaterialTheme.colorScheme
    val description = stringResource(Res.string.wp7_preview_description, stringResource(size.label))
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(AsaSpacing.xxs)) {
        Text(
            stringResource(Res.string.wp7_preview_label),
            style = MaterialTheme.typography.labelLarge,
            color = scheme.onSurfaceVariant,
        )
        Box(
            Modifier
                .fillMaxWidth()
                // Fits the largest bubble (128dp) with a margin.
                .height(160.dp)
                .clip(AsaShapes.card)
                .background(scheme.surfaceVariant)
                // One description for the whole picture; the tag lives inside because clearing drops later tags.
                .clearAndSetSemantics {
                    contentDescription = description
                    testTag = "floating_asa_preview"
                },
        ) {
            Column(Modifier.padding(AsaSpacing.md), verticalArrangement = Arrangement.spacedBy(AsaSpacing.sm)) {
                listOf(0.55f, 0.9f, 0.75f, 0.85f, 0.4f).forEach { width ->
                    Box(
                        Modifier
                            .fillMaxWidth(width)
                            .height(12.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(scheme.onSurfaceVariant.copy(alpha = 0.18f)),
                    )
                }
            }
            AsaCharacter(
                expression = AsaExpression.IDLE,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(AsaSpacing.sm)
                    .size(size.dp.dp)
                    .testTag("floating_asa_preview_${size.name.lowercase()}"),
                contentDescription = "",
                decorative = true,
                motionAllowed = false,
                scheduleOutfit = AsaOutfitId.DEFAULT,
                scheduleState = AsaStripState.DRINKING,
            )
        }
    }
}

internal val BubbleSize.label
    get() = when (this) {
        BubbleSize.S -> Res.string.overlay_size_s
        BubbleSize.M -> Res.string.overlay_size_m
        BubbleSize.L -> Res.string.overlay_size_l
    }
