package io.github.tavantuan24.asalife.app.theme

import androidx.compose.animation.core.CubicBezierEasing

object AsaMotion {
    const val pressMillis: Int = 100
    const val chipMillis: Int = 140
    const val snackbarMillis: Int = 180
    const val pageMillis: Int = 220
    const val sheetMillis: Int = 260
    const val celebrationMillis: Int = 800
    val easing: CubicBezierEasing = CubicBezierEasing(0.2f, 0f, 0f, 1f)
}
