package io.github.tavantuan24.asalife.art

import kotlin.math.PI
import kotlin.math.sin

data class AsaMotionFrame(
    val scale: Float,
    val translateYDp: Float,
    val eyesClosed: Boolean,
    val foodOffsetDp: Float,
) {
    companion object {
        val Still = AsaMotionFrame(scale = 1f, translateYDp = 0f, eyesClosed = false, foodOffsetDp = 0f)
    }
}

object AsaMotion {
    // Canvas blink stays here for the motion-sample contract. Sprite blink and sleepy
    // frames are chosen in AsaSpritePlayback (TEMP mapping D5).
    const val BREATH_PERIOD_MS = 4_000L
    const val MAX_SCALE_DELTA = 0.012
    const val MAX_TRANSLATE_DP = 2.0
    const val BLINK_PERIOD_MS = 5_000L
    const val BLINK_MS = 120L
    const val FOOD_PERIOD_MS = 800L
    const val MAX_FOOD_OFFSET_DP = 4.0

    fun scaledDeltaMillis(deltaMillis: Double, durationScale: Float): Double {
        if (durationScale <= 0f || deltaMillis <= 0.0) return 0.0
        return deltaMillis / durationScale.toDouble()
    }

    fun frame(
        elapsedMillis: Long,
        expression: AsaExpression,
        eatingAssetKey: String?,
        motionAllowed: Boolean,
    ): AsaMotionFrame {
        if (!motionAllowed || elapsedMillis < 0L) {
            return AsaMotionFrame.Still
        }
        val breath = sin(2.0 * PI * (elapsedMillis % BREATH_PERIOD_MS) / BREATH_PERIOD_MS.toDouble())
        val blinkStart = BLINK_PERIOD_MS - BLINK_MS
        val blinkMod = elapsedMillis % BLINK_PERIOD_MS
        val eyesClosed = expression != AsaExpression.SLEEPY && blinkMod >= blinkStart
        val foodOffset = if (eatingAssetKey == null) {
            0.0
        } else {
            MAX_FOOD_OFFSET_DP * sin(2.0 * PI * (elapsedMillis % FOOD_PERIOD_MS) / FOOD_PERIOD_MS.toDouble())
        }
        return AsaMotionFrame(
            scale = (1.0 + MAX_SCALE_DELTA * breath).toFloat(),
            translateYDp = (MAX_TRANSLATE_DP * breath).toFloat(),
            eyesClosed = eyesClosed,
            foodOffsetDp = foodOffset.toFloat(),
        )
    }
}
