package io.github.tavantuan24.asalife.app.theme

import androidx.compose.ui.graphics.Color
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class AsaColorContrastTest {
    @Test
    fun neutralAndBrandText_lightAndDark_meetMinimumContrast() {
        assertEquals(21.0, contrastRatio(Color.Black, Color.White), 1e-9)
        assertEquals(1.0, contrastRatio(Color.Black, Color.Black), 1e-9)
        listOf(LightColors to LightSemanticColors, DarkColors to DarkSemanticColors).forEach { (scheme, semantic) ->
            text(scheme.onBackground, scheme.background, "onBackground/background")
            listOf(scheme.surface, scheme.background, semantic.surfaceRaised).forEach { base ->
                text(scheme.onSurface, base, "onSurface")
                text(scheme.onSurfaceVariant, base, "onSurfaceVariant")
                text(scheme.primary, base, "primary")
            }
            text(scheme.onPrimary, scheme.primary, "onPrimary/primary")
            text(scheme.onPrimaryContainer, scheme.primaryContainer, "onPrimaryContainer")
            text(scheme.onSecondary, scheme.secondary, "onSecondary/secondary")
            text(scheme.onSecondaryContainer, scheme.secondaryContainer, "onSecondaryContainer")
            text(scheme.onTertiary, scheme.tertiary, "onTertiary/tertiary")
            text(scheme.onTertiaryContainer, scheme.tertiaryContainer, "onTertiaryContainer")
            text(scheme.inverseOnSurface, scheme.inverseSurface, "inverseOnSurface")
            text(scheme.inversePrimary, scheme.inverseSurface, "inversePrimary")
            text(scheme.onPrimaryFixed, scheme.primaryFixed, "onPrimaryFixed")
            text(scheme.onPrimaryFixedVariant, scheme.primaryFixed, "onPrimaryFixedVariant/fixed")
            text(scheme.onPrimaryFixedVariant, scheme.primaryFixedDim, "onPrimaryFixedVariant/dim")
            text(scheme.onSecondaryFixed, scheme.secondaryFixed, "onSecondaryFixed")
            text(scheme.onSecondaryFixedVariant, scheme.secondaryFixed, "onSecondaryFixedVariant/fixed")
            text(scheme.onSecondaryFixedVariant, scheme.secondaryFixedDim, "onSecondaryFixedVariant/dim")
            text(scheme.onTertiaryFixed, scheme.tertiaryFixed, "onTertiaryFixed")
            text(scheme.onTertiaryFixedVariant, scheme.tertiaryFixed, "onTertiaryFixedVariant/fixed")
            text(scheme.onTertiaryFixedVariant, scheme.tertiaryFixedDim, "onTertiaryFixedVariant/dim")
        }
    }

    @Test
    fun semanticPairs_lightAndDark_meetMinimumContrast() {
        listOf(LightColors to LightSemanticColors, DarkColors to DarkSemanticColors).forEach { (scheme, semantic) ->
            listOf(semantic.success, semantic.warning, semantic.error, semantic.info).forEach { tone ->
                text(tone.onForeground, tone.foreground, "onForeground")
                text(tone.onContainer, tone.container, "onContainer")
            }
            assertEquals(semantic.error.foreground, scheme.error)
            assertEquals(semantic.error.onForeground, scheme.onError)
            assertEquals(semantic.error.container, scheme.errorContainer)
            assertEquals(semantic.error.onContainer, scheme.onErrorContainer)
            assertEquals(semantic.info.foreground, scheme.tertiary)
            assertEquals(semantic.info.onForeground, scheme.onTertiary)
            assertEquals(semantic.info.container, scheme.tertiaryContainer)
            assertEquals(semantic.info.onContainer, scheme.onTertiaryContainer)
        }
    }

    @Test
    fun controlBoundaries_lightAndDark_meetNonTextContrast() {
        listOf(LightColors to LightSemanticColors, DarkColors to DarkSemanticColors).forEach { (scheme, semantic) ->
            listOf(scheme.surface, scheme.background, semantic.surfaceRaised).forEach { base ->
                nonText(scheme.outline, base, "outline")
                nonText(scheme.primary, base, "primary check")
            }
            nonText(scheme.primary, scheme.primaryContainer, "primary/selected")
            listOf(semantic.success, semantic.warning, semantic.error, semantic.info).forEach { tone ->
                nonText(tone.onContainer, tone.container, "glyph")
            }
        }
    }

    @Test
    fun interactiveStateComposites_lightAndDark_keepReadableText() {
        val pressed = installedRippleAlpha("getPressedAlpha")
        val focused = installedRippleAlpha("getFocusedAlpha")
        val probes = listOf(0.12f, pressed, focused)
        val rejected = composite(Color.White.copy(alpha = 0.12f), LightColors.primary)
        assertTrue(contrastRatio(Color.White, rejected) < 4.5, "white ripple on light primary must stay rejected")
        listOf(LightColors to LightSemanticColors, DarkColors to DarkSemanticColors).forEach { (scheme, semantic) ->
            probes.forEach { alpha ->
                val primaryFill = composite(AsaFeedback.primaryRippleColor.copy(alpha = alpha), scheme.primary)
                text(scheme.onPrimary, primaryFill, "primary pressed a=$alpha")
                nonText(scheme.onPrimary, primaryFill, "primary focus ring a=$alpha")
                listOf(scheme.surface, scheme.background, semantic.surfaceRaised).forEach { base ->
                    val neutral = composite(AsaFeedback.neutralRippleColor.copy(alpha = alpha), base)
                    text(scheme.onSurface, neutral, "onSurface state a=$alpha")
                    text(scheme.primary, neutral, "primary text state a=$alpha")
                    nonText(scheme.primary, neutral, "focus border a=$alpha")
                }
                val chip = composite(AsaFeedback.neutralRippleColor.copy(alpha = alpha), scheme.primaryContainer)
                text(scheme.onPrimaryContainer, chip, "chip text a=$alpha")
                nonText(scheme.primary, chip, "chip border a=$alpha")
            }
        }
    }

    @Test
    fun welcomeInputAndErrorStates_lightAndDark_meetContrastRequirements() {
        listOf(LightColors to LightSemanticColors, DarkColors to DarkSemanticColors).forEach { (scheme, semantic) ->
            listOf(scheme.surface, scheme.background).forEach { base ->
                text(scheme.onSurface, base, "welcome input")
                text(scheme.onSurfaceVariant, base, "welcome placeholder")
                text(scheme.error, base, "welcome error label")
                nonText(scheme.outline, base, "welcome outline")
                nonText(scheme.primary, base, "welcome focus")
                nonText(scheme.error, base, "welcome error border")
            }
            text(scheme.primary, scheme.surface, "welcome focused label")
            text(semantic.error.onContainer, semantic.error.container, "welcome inline error")
            nonText(semantic.error.onContainer, semantic.error.container, "welcome error glyph")
        }
    }

    private fun text(foreground: Color, background: Color, name: String) {
        val ratio = contrastRatio(foreground, background)
        assertTrue(ratio >= 4.5, "$name contrast $ratio")
    }

    private fun nonText(foreground: Color, background: Color, name: String) {
        val ratio = contrastRatio(foreground, background)
        assertTrue(ratio >= 3.0, "$name contrast $ratio")
    }

    private fun installedRippleAlpha(getter: String): Float {
        val ripple = androidx.compose.material3.RippleDefaults::class.java.getMethod("getRippleAlpha")
            .invoke(androidx.compose.material3.RippleDefaults)
        return ripple.javaClass.getMethod(getter).invoke(ripple) as Float
    }
}

internal fun relativeLuminance(color: Color): Double {
    fun channel(value: Float): Double {
        val c = value.toDouble()
        return if (c <= 0.04045) c / 12.92 else ((c + 0.055) / 1.055).pow(2.4)
    }
    return 0.2126 * channel(color.red) + 0.7152 * channel(color.green) + 0.0722 * channel(color.blue)
}

internal fun contrastRatio(a: Color, b: Color): Double {
    val left = relativeLuminance(a)
    val right = relativeLuminance(b)
    return (max(left, right) + 0.05) / (min(left, right) + 0.05)
}

internal fun composite(foreground: Color, background: Color): Color {
    val alpha = foreground.alpha
    val rest = 1f - alpha
    val outAlpha = alpha + background.alpha * rest
    if (outAlpha == 0f) return Color.Transparent
    fun channel(front: Float, back: Float) = (front * alpha + back * background.alpha * rest) / outAlpha
    return Color(channel(foreground.red, background.red), channel(foreground.green, background.green), channel(foreground.blue, background.blue), outAlpha)
}
