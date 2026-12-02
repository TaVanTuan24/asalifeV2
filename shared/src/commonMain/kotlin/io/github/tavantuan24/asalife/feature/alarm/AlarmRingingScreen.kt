package io.github.tavantuan24.asalife.feature.alarm

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import io.github.tavantuan24.asalife.app.components.rememberMotionOn
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.tavantuan24.asalife.app.components.AsaPrimaryButton
import io.github.tavantuan24.asalife.app.components.AsaSecondaryButton
import io.github.tavantuan24.asalife.app.theme.AsaSpacing
import io.github.tavantuan24.asalife.app.theme.Wp4Layout
import io.github.tavantuan24.asalife.art.AsaCharacter
import io.github.tavantuan24.asalife.art.AsaExpression
import io.github.tavantuan24.asalife.resources.Res
import io.github.tavantuan24.asalife.resources.alarm_challenge_tap
import io.github.tavantuan24.asalife.resources.alarm_ring_greeting
import io.github.tavantuan24.asalife.resources.alarms_dismiss
import io.github.tavantuan24.asalife.resources.alarms_snooze
import io.github.tavantuan24.asalife.resources.alarms_snooze_count
import io.github.tavantuan24.asalife.resources.wp4_alarm_ended
import io.github.tavantuan24.asalife.resources.wp4_close
import org.jetbrains.compose.resources.stringResource

/**
 * The ringing screen. With room, the time sits big and centred over Asa waving on a warm ground;
 * on a short screen or at large text it falls back to a plain stack so every command stays reachable.
 */
@Composable
fun AlarmRingingScreen(
    state: RingingUiState,
    onDismiss: () -> Unit,
    onSnooze: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    var left by rememberSaveable(state.challengeTaps) { mutableIntStateOf(state.challengeTaps) }
    val tapAsa = {
        left -= 1
        if (left <= 0) onDismiss()
    }
    // While it rings, a soft glow breathes behind Asa and the stop control gives a small nudge now and then.
    // Both start at rest, so a still frame looks the same as before.
    val ringingMotion = rememberMotionOn() && !state.empty
    val pulse = if (ringingMotion) rememberInfiniteTransition(label = "ringing") else null
    val breath = pulse?.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(BREATH_MS, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "ringing_breath",
    )?.value ?: 0f
    val nudge = pulse?.animateFloat(
        initialValue = 0f,
        targetValue = 0f,
        animationSpec = infiniteRepeatable(
            keyframes {
                durationMillis = NUDGE_MS
                0f at 1800
                -6f at 1880
                6f at 1960
                -4f at 2040
                3f at 2120
                0f at 2200
            },
        ),
        label = "ringing_nudge",
    )?.value ?: 0f
    val glow = scheme.primary
    val nudging = Modifier.graphicsLayer { translationX = nudge.dp.toPx() }
    BoxWithConstraints(
        modifier
            .fillMaxSize()
            .background(if (state.empty) scheme.background else scheme.secondaryContainer)
            .drawBehind {
                if (breath > 0f) {
                    drawRect(
                        Brush.radialGradient(
                            listOf(glow.copy(alpha = 0.22f * breath), Color.Transparent),
                            center = Offset(size.width / 2f, size.height * 0.42f),
                            radius = size.width * 0.9f,
                        ),
                    )
                }
            }
            .windowInsetsPadding(WindowInsets.safeDrawing),
    ) {
        val scale = LocalDensity.current.fontScale
        val showArt = !state.empty && maxHeight >= Wp4Layout.compactHeight && scale < Wp4Layout.compactFontScale
        // Asa takes what the time, the label and the commands leave over.
        val artHeight = (maxHeight - 480.dp).coerceIn(140.dp, 380.dp)
        val ink = if (state.empty) scheme.onBackground else scheme.onSecondaryContainer
        Column(Modifier.fillMaxSize().padding(horizontal = Wp4Layout.rowPadding).padding(bottom = AsaSpacing.sm)) {
            Column(
                Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()),
                horizontalAlignment = if (showArt) Alignment.CenterHorizontally else Alignment.Start,
                verticalArrangement = Arrangement.spacedBy(Wp4Layout.titleGap),
            ) {
                if (state.empty) {
                    Text(
                        stringResource(Res.string.wp4_alarm_ended),
                        style = MaterialTheme.typography.headlineLarge,
                        color = ink,
                        modifier = Modifier.testTag("ringing_ended"),
                    )
                } else {
                    Text(
                        state.clock,
                        style = if (showArt) {
                            MaterialTheme.typography.displayLarge.copy(fontSize = 96.sp, lineHeight = 104.sp, fontFeatureSettings = "tnum")
                        } else {
                            MaterialTheme.typography.displayLarge.copy(fontFeatureSettings = "tnum")
                        },
                        color = ink,
                        modifier = Modifier
                            .padding(top = if (showArt) AsaSpacing.lg else 0.dp, start = Wp4Layout.ringingClockInset, end = Wp4Layout.ringingClockInset)
                            .testTag("ringing_clock"),
                        softWrap = false,
                        overflow = TextOverflow.Visible,
                    )
                    if (state.label.isNotBlank()) LabelChip(state.label, centred = showArt)
                    if (showArt) {
                        if (state.challengeTaps > 0) {
                            Box(nudging) { ChallengeAsa(state.challengeTaps, left, artHeight, tapAsa) }
                        } else {
                            Greeting(Modifier.padding(top = AsaSpacing.md))
                            AsaCharacter(
                                expression = AsaExpression.HAPPY,
                                modifier = Modifier.size(width = artHeight * 0.83f, height = artHeight).testTag("ringing_asa"),
                                contentDescription = "",
                                motionAllowed = false,
                                decorative = true,
                            )
                        }
                    }
                }
            }
            if (state.empty) {
                AsaPrimaryButton(
                    label = stringResource(Res.string.wp4_close),
                    onClick = onClose,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("ringing_close"),
                )
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(AsaSpacing.xs)) {
                    if (state.challengeTaps == 0) {
                        AsaPrimaryButton(
                            label = stringResource(Res.string.alarms_dismiss),
                            onClick = onDismiss,
                            modifier = Modifier.fillMaxWidth().heightIn(min = Wp4Layout.stopMinHeight).then(nudging).testTag("dismiss_alarm"),
                        )
                    } else if (!showArt) {
                        Box(nudging) { ChallengeRow(left, tapAsa) }
                    }
                    if (state.snoozeAllowed) {
                        AsaSecondaryButton(
                            label = stringResource(Res.string.alarms_snooze),
                            onClick = onSnooze,
                            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("snooze_alarm"),
                        )
                        Text(
                            stringResource(Res.string.alarms_snooze_count, state.snoozeCount.toString()),
                            style = MaterialTheme.typography.bodyMedium,
                            color = ink,
                            textAlign = if (showArt) TextAlign.Center else TextAlign.Start,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun LabelChip(label: String, centred: Boolean) {
    Surface(
        shape = RoundedCornerShape(50),
        color = MaterialTheme.colorScheme.surface,
        contentColor = MaterialTheme.colorScheme.onSurface,
        modifier = if (centred) Modifier else Modifier.fillMaxWidth(),
    ) {
        Text(
            label,
            style = MaterialTheme.typography.titleMedium,
            textAlign = if (centred) TextAlign.Center else TextAlign.Start,
            modifier = Modifier.padding(horizontal = AsaSpacing.md, vertical = AsaSpacing.xs),
        )
    }
}

/** A short line from Asa above her, so the screen reads as her waking you, not a system dialog. */
@Composable
private fun Greeting(modifier: Modifier = Modifier) {
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surface,
        contentColor = MaterialTheme.colorScheme.onSurface,
        modifier = modifier.widthIn(max = 280.dp),
    ) {
        Text(
            stringResource(Res.string.alarm_ring_greeting),
            style = MaterialTheme.typography.bodyLarge,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(horizontal = AsaSpacing.md, vertical = AsaSpacing.sm),
        )
    }
}

/** Asa herself is the stop button: each tap counts, the last one stops the alarm. */
@Composable
private fun ChallengeAsa(taps: Int, left: Int, artHeight: androidx.compose.ui.unit.Dp, onTap: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val label = stringResource(Res.string.alarm_challenge_tap, left.toString())
    val ring = artHeight + 24.dp
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(AsaSpacing.sm)) {
        Box(
            Modifier
                .padding(top = AsaSpacing.md)
                .size(ring)
                .clip(CircleShape)
                .background(scheme.surface)
                .border(BorderStroke(5.dp, scheme.primary.copy(alpha = 0.45f)), CircleShape)
                .clickable(onClickLabel = label, onClick = onTap)
                .semantics(mergeDescendants = true) { contentDescription = label }
                .testTag("challenge_stop"),
            contentAlignment = Alignment.BottomCenter,
        ) {
            AsaCharacter(
                expression = AsaExpression.HAPPY,
                modifier = Modifier.size(width = artHeight * 0.83f, height = artHeight),
                contentDescription = "",
                motionAllowed = false,
                decorative = true,
            )
        }
        Text(
            label,
            style = MaterialTheme.typography.titleLarge,
            color = scheme.onSecondaryContainer,
            textAlign = TextAlign.Center,
            modifier = Modifier.testTag("challenge_left"),
        )
        // The words already say how many taps are left, so the bar stays out of TalkBack.
        Row(horizontalArrangement = Arrangement.spacedBy(AsaSpacing.xs)) {
            repeat(taps) { index ->
                Box(
                    Modifier
                        .width(40.dp)
                        .height(10.dp)
                        .clip(RoundedCornerShape(50))
                        .background(if (index < taps - left) scheme.primary else scheme.surface),
                )
            }
        }
    }
}

/** The compact stop for short screens and large text: one wide row with a small Asa. */
@Composable
private fun ChallengeRow(left: Int, onTap: () -> Unit) {
    val label = stringResource(Res.string.alarm_challenge_tap, left.toString())
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = Wp4Layout.stopMinHeight)
            .clip(MaterialTheme.shapes.large)
            .background(MaterialTheme.colorScheme.primaryContainer)
            .clickable(onClickLabel = label, onClick = onTap)
            .semantics(mergeDescendants = true) { contentDescription = label }
            .padding(12.dp)
            .testTag("challenge_stop"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        AsaCharacter(
            expression = AsaExpression.HAPPY,
            modifier = Modifier.size(56.dp),
            contentDescription = "",
            motionAllowed = false,
            decorative = true,
        )
        Text(
            label,
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onPrimaryContainer,
            modifier = Modifier.testTag("challenge_left"),
        )
    }
}

private const val BREATH_MS = 2400
private const val NUDGE_MS = 2600
