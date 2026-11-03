package io.github.tavantuan24.asalife.art

import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class AsaMotionTest {
    @Test
    fun disabledMotion_returnsStillForEveryExpressionAndFood() {
        AsaExpression.entries.forEach { expression ->
            assertEquals(AsaMotionFrame.Still, AsaMotion.frame(0, expression, null, false))
            assertEquals(AsaMotionFrame.Still, AsaMotion.frame(1_500, expression, "food.cookie.v1", false))
            assertEquals(AsaMotionFrame.Still, AsaMotion.frame(-1, expression, "food.tea.v1", true))
        }
    }

    @Test
    fun breathingAndBlink_areBoundedAndPeriodic() {
        val start = AsaMotion.frame(0, AsaExpression.IDLE, null, true)
        val peak = AsaMotion.frame(1_000, AsaExpression.IDLE, null, true)
        val mid = AsaMotion.frame(2_000, AsaExpression.IDLE, null, true)
        val low = AsaMotion.frame(3_000, AsaExpression.IDLE, null, true)
        val again = AsaMotion.frame(4_000, AsaExpression.IDLE, null, true)
        assertEquals(1f, start.scale)
        assertEquals(0f, start.translateYDp)
        assertFalse(start.eyesClosed)
        assertTrue(peak.scale > 1f && peak.scale <= 1.012f + 0.0001f)
        assertTrue(abs(peak.translateYDp) <= 2.0001f)
        assertEquals(start.scale, mid.scale)
        assertTrue(low.scale < 1f)
        assertTrue(low.scale >= 0.988f - 0.0001f)
        assertEquals(start, again)
        assertFalse(AsaMotion.frame(4_879, AsaExpression.TALKING, null, true).eyesClosed)
        assertTrue(AsaMotion.frame(4_880, AsaExpression.TALKING, null, true).eyesClosed)
        assertTrue(AsaMotion.frame(4_999, AsaExpression.IDLE, null, true).eyesClosed)
        assertFalse(AsaMotion.frame(5_000, AsaExpression.IDLE, null, true).eyesClosed)
        assertFalse(AsaMotion.frame(4_880, AsaExpression.SLEEPY, null, true).eyesClosed)
    }

    @Test
    fun eatingFrames_areBoundedAndReturnToStillWhenDisabled() {
        val moving = AsaMotion.frame(200, AsaExpression.HAPPY, "food.cookie.v1", true)
        assertTrue(abs(moving.foodOffsetDp) <= 4.0001f)
        assertTrue(abs(moving.scale - 1f) <= 0.012f + 0.0001f)
        assertEquals(AsaMotionFrame.Still, AsaMotion.frame(200, AsaExpression.HAPPY, "food.cookie.v1", false))
        assertEquals(0f, AsaMotion.frame(0, AsaExpression.HAPPY, "food.onigiri.v1", true).foodOffsetDp)
    }
}
