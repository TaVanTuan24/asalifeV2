package io.github.tavantuan24.asalife.app.components

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.Animatable
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import kotlin.math.roundToLong
import io.github.tavantuan24.asalife.feature.onboarding.rememberReducedMotion

/**
 * One timing set for the whole app, so every motion feels like the same hand. Motion only plays
 * when something changes; the resting state of every screen looks the same as without it.
 */
object AsaMotionSpec {
    const val QUICK = 150
    const val STANDARD = 250
    const val GENTLE = 350

    /** Fast start, soft landing: things arrive rather than drift. */
    val Easing: Easing = CubicBezierEasing(0.2f, 0f, 0f, 1f)

    fun <T> spec(motionOn: Boolean, durationMillis: Int = STANDARD, delayMillis: Int = 0): FiniteAnimationSpec<T> =
        if (motionOn) tween(durationMillis, delayMillis, Easing) else snap()
}

/**
 * Counts from the value shown last to [target] (coin totals), so a reward or a purchase is
 * seen happening. The first value shows at once.
 */
@Composable
fun animatedCount(target: Long): Long {
    val motionOn = rememberMotionOn()
    val shown = remember { Animatable(target.toFloat()) }
    LaunchedEffect(target, motionOn) {
        if (motionOn) shown.animateTo(target.toFloat(), tween(COUNT_MS, easing = AsaMotionSpec.Easing)) else shown.snapTo(target.toFloat())
    }
    return shown.value.roundToLong()
}

private const val COUNT_MS = 600

/** False while the system asks for reduced motion (animator scale 0): animations jump to their end. */
@Composable
fun rememberMotionOn(): Boolean = !rememberReducedMotion()
