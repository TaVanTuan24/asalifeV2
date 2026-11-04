package io.github.tavantuan24.asalife.art

import kotlin.math.floor
import kotlin.math.min
import kotlin.test.Test
import kotlin.test.assertEquals

class AsaCharacterScaleTest {
    @Test
    fun spriteScale_isIdenticalFor384And448() {
        val widths = listOf(200f, 384f, 448f, 880f, 1200f, 2000f)
        val heights = listOf(200f, 384f, 448f, 880f, 896f, 1344f, 1800f)
        for (width in widths) {
            for (height in heights) {
                val body = spriteScale(width, height, 384f, 384f)
                val beret = spriteScale(width, height, 384f, 448f)
                assertEquals(beret, body, "scale diverged at ${width}x$height")
                assertEquals(expected(width, height), body)
            }
        }
    }

    @Test
    fun spriteScale_eightEighty_floorsFromBeretHeight() {
        // 880/384 floors to 2. 880/448 floors to 1. Both strips must use 1.
        val body = spriteScale(2000f, 880f, 384f, 384f)
        val beret = spriteScale(2000f, 880f, 384f, 448f)
        assertEquals(1f, body)
        assertEquals(1f, beret)
        assertEquals(2f, spriteScale(2000f, 896f, 384f, 384f))
        assertEquals(spriteScale(400f, 300f, 384f, 384f), spriteScale(400f, 300f, 384f, 448f))
    }

    private fun expected(viewWidth: Float, viewHeight: Float): Float {
        val fit = min(viewWidth / 384f, viewHeight / AsaSpriteRegistry.BERET_HEIGHT.toFloat())
        val whole = floor(fit)
        return if (whole >= 1f) whole else fit
    }
}
