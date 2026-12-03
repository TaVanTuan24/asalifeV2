package io.github.tavantuan24.asalife.app

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.progressSemantics
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import io.github.tavantuan24.asalife.app.components.AsaCard
import io.github.tavantuan24.asalife.app.components.AsaMotionSpec
import io.github.tavantuan24.asalife.app.components.AsaSecondaryButton
import io.github.tavantuan24.asalife.app.components.animatedCount
import io.github.tavantuan24.asalife.app.components.rememberMotionOn
import io.github.tavantuan24.asalife.app.theme.AsaClay
import io.github.tavantuan24.asalife.app.theme.AsaDesign
import io.github.tavantuan24.asalife.app.theme.AsaSpacing
import io.github.tavantuan24.asalife.app.theme.clayLip
import io.github.tavantuan24.asalife.art.AsaCharacter
import io.github.tavantuan24.asalife.art.AsaExpression
import io.github.tavantuan24.asalife.resources.Res
import io.github.tavantuan24.asalife.resources.launch_cover_brand
import io.github.tavantuan24.asalife.resources.launch_cover_progress
import io.github.tavantuan24.asalife.resources.launch_cover_skip
import io.github.tavantuan24.asalife.resources.launch_cover_skip_note
import io.github.tavantuan24.asalife.resources.launch_cover_slow
import io.github.tavantuan24.asalife.resources.launch_cover_tip
import io.github.tavantuan24.asalife.resources.launch_cover_tip_title
import io.github.tavantuan24.asalife.resources.launch_cover_waking
import kotlinx.coroutines.delay
import org.jetbrains.compose.resources.stringResource

/**
 * The screen shown from app start until Home's Live2D Asa has drawn her first frame, so she
 * never pops in late.
 */
@Stable
class LaunchCoverState(needed: Boolean) {
    var showing by mutableStateOf(needed)
        private set
    var progress by mutableIntStateOf(0)
        private set

    /** Live2D load progress 0-100; 100 means her first frame is on screen. */
    fun report(percent: Int) {
        if (!showing) return
        progress = maxOf(progress, percent.coerceIn(0, 100))
        if (percent >= 100) showing = false
    }

    fun dismiss() {
        showing = false
    }
}

/** Covers the whole app while [state] is showing and fades out when Asa is ready. */
@Composable
fun LaunchCoverHost(state: LaunchCoverState) {
    val motionOn = rememberMotionOn()
    // Asa already loaded (a kept stage): the cover goes in the first frames, so no fade to flash.
    var fade by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        delay(QUICK_READY_MS)
        fade = true
    }
    AnimatedVisibility(
        visible = state.showing,
        enter = EnterTransition.None,
        exit = if (fade && motionOn) fadeOut(AsaMotionSpec.spec(true, AsaMotionSpec.GENTLE)) else ExitTransition.None,
    ) {
        LaunchCover(progress = state.progress, onSkip = state::dismiss)
    }
    if (state.showing) {
        // Never strand anyone here: the button comes first, then the app opens by itself.
        LaunchedEffect(state) {
            delay(GIVE_UP_MS)
            state.dismiss()
        }
    }
}

@Composable
fun LaunchCover(progress: Int, onSkip: () -> Unit, modifier: Modifier = Modifier, slowAfterMillis: Long = SLOW_MS) {
    val scheme = MaterialTheme.colorScheme
    var slow by remember { mutableStateOf(slowAfterMillis <= 0L) }
    LaunchedEffect(slowAfterMillis) {
        if (slowAfterMillis > 0L) {
            delay(slowAfterMillis)
            slow = true
        }
    }
    BoxWithConstraints(
        modifier
            .fillMaxSize()
            .background(scheme.background)
            // Taps meant for the app underneath stay here until Asa is ready.
            .pointerInput(Unit) { awaitPointerEventScope { while (true) awaitPointerEvent().changes.forEach { it.consume() } } }
            .testTag("launch_cover"),
    ) {
        // Big text needs the room; Asa shrinks before the words do.
        val artShare = if (androidx.compose.ui.platform.LocalDensity.current.fontScale > 1.3f) 0.28f else 0.42f
        val artHeight = (maxHeight * artShare).coerceIn(150.dp, 340.dp)
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                // The min height is the whole screen, so the bars' insets come out of it, not on top.
                .heightIn(min = maxHeight)
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = AsaSpacing.xl, vertical = AsaSpacing.xl),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Spacer(Modifier.height(AsaSpacing.xl))
                WavingAsa(artHeight)
                Spacer(Modifier.height(AsaSpacing.lg))
                Text(
                    stringResource(Res.string.launch_cover_brand),
                    style = MaterialTheme.typography.headlineLarge,
                    fontWeight = FontWeight.ExtraBold,
                    color = scheme.primary,
                )
                Spacer(Modifier.height(AsaSpacing.xs))
                Text(
                    stringResource(if (slow) Res.string.launch_cover_slow else Res.string.launch_cover_waking),
                    style = MaterialTheme.typography.bodyLarge,
                    color = scheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.testTag("launch_cover_status"),
                )
                Spacer(Modifier.height(AsaSpacing.lg))
                ProgressBar(progress)
            }
            Spacer(Modifier.height(AsaSpacing.lg))
            if (slow) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    AsaSecondaryButton(
                        label = stringResource(Res.string.launch_cover_skip),
                        onClick = onSkip,
                        modifier = Modifier.fillMaxWidth().testTag("launch_cover_skip"),
                    )
                    Spacer(Modifier.height(AsaSpacing.sm))
                    Text(
                        stringResource(Res.string.launch_cover_skip_note),
                        style = MaterialTheme.typography.bodyMedium,
                        color = scheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )
                }
            } else {
                AsaCard(Modifier.fillMaxWidth().testTag("launch_cover_tip")) {
                    Column(Modifier.padding(horizontal = AsaSpacing.lg, vertical = AsaSpacing.md)) {
                        Text(
                            stringResource(Res.string.launch_cover_tip_title),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.ExtraBold,
                            color = scheme.secondary,
                        )
                        Text(
                            stringResource(Res.string.launch_cover_tip),
                            style = MaterialTheme.typography.bodyMedium,
                            color = scheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun WavingAsa(height: androidx.compose.ui.unit.Dp) {
    val motionOn = rememberMotionOn()
    var elapsed by remember { mutableLongStateOf(0L) }
    if (motionOn) {
        LaunchedEffect(Unit) {
            val start = androidx.compose.animation.core.withInfiniteAnimationFrameMillis { it }
            while (true) androidx.compose.animation.core.withInfiniteAnimationFrameMillis { elapsed = it - start }
        }
    }
    val width = height * 0.78f
    Box(Modifier.width(width).height(height), contentAlignment = Alignment.BottomCenter) {
        // A soft lilac sun behind her.
        Box(
            Modifier
                .align(Alignment.TopCenter)
                .offset(y = height * 0.1f)
                .size(width * 0.86f)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.primaryContainer),
        )
        AsaCharacter(
            expression = AsaExpression.HAPPY,
            contentDescription = "",
            decorative = true,
            motionAllowed = motionOn,
            elapsedReader = { elapsed },
            modifier = Modifier.fillMaxSize(),
        )
    }
}

@Composable
private fun ProgressBar(progress: Int) {
    val scheme = MaterialTheme.colorScheme
    val shown = animatedCount(progress.toLong()).toInt()
    val label = stringResource(Res.string.launch_cover_progress)
    Column(Modifier.width(260.dp), horizontalAlignment = Alignment.End) {
        Box(
            Modifier
                .fillMaxWidth()
                .height(14.dp)
                .clayLip(AsaDesign.colors.divider, CircleShape, depth = AsaClay.pressDepth)
                .clip(CircleShape)
                .background(AsaDesign.colors.surfaceRaised)
                .semantics { contentDescription = label }
                .progressSemantics(shown / 100f)
                .testTag("launch_cover_progress"),
        ) {
            Box(Modifier.fillMaxWidth(shown / 100f).height(14.dp).clip(CircleShape).background(scheme.primary))
        }
        Spacer(Modifier.height(AsaSpacing.xs))
        Text(
            "$shown%",
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.ExtraBold,
            color = scheme.primary,
        )
    }
}

private const val SLOW_MS = 6_000L
private const val GIVE_UP_MS = 15_000L
private const val QUICK_READY_MS = 400L
