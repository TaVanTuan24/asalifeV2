package io.github.tavantuan24.asalife.art

import androidx.compose.ui.graphics.FilterQuality
import kotlin.math.floor
import kotlin.math.min
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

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
    fun spriteScale_eightEighty_usesFractionalFitBelowTwo() {
        // 880/448 is about 1.96. Flooring that to 1 makes a 1080×880 stage look tiny.
        val fit = min(1080f / 384f, 880f / AsaSpriteRegistry.BERET_HEIGHT.toFloat())
        val body = spriteScale(1080f, 880f, 384f, 384f)
        val beret = spriteScale(1080f, 880f, 384f, 448f)
        assertEquals(fit, body)
        assertEquals(fit, beret)
        assertTrue(body > 1f && body < 2f)
        assertEquals(FilterQuality.High, spriteFilter(body))
        assertEquals(FilterQuality.None, spriteFilter(1f))
        assertEquals(FilterQuality.None, spriteFilter(2.5f))
        assertEquals(2f, spriteScale(2000f, 896f, 384f, 384f))
        assertEquals(FilterQuality.None, spriteFilter(2f))
        assertEquals(spriteScale(400f, 300f, 384f, 384f), spriteScale(400f, 300f, 384f, 448f))
    }

    private fun expected(viewWidth: Float, viewHeight: Float): Float {
        val fit = min(viewWidth / 384f, viewHeight / AsaSpriteRegistry.BERET_HEIGHT.toFloat())
        val whole = floor(fit)
        return if (whole >= 2f) whole else fit
    }
}
