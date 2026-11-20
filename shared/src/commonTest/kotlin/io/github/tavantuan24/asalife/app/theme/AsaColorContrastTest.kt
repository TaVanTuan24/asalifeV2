package io.github.tavantuan24.asalife.app.theme

import androidx.compose.ui.graphics.Color
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import io.github.tavantuan24.asalife.app.wp3TabColors
import io.github.tavantuan24.asalife.domain.schedule.ScheduleCategory
import io.github.tavantuan24.asalife.feature.schedule.scheduleCategoryColors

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

    @Test
    fun wp3NavigationAndUtilityPairs_lightAndDark_meetContrast() {
        val pressed = installedRippleAlpha("getPressedAlpha")
        val focused = installedRippleAlpha("getFocusedAlpha")
        listOf(LightColors to LightSemanticColors, DarkColors to DarkSemanticColors).forEach { (scheme, semantic) ->
            val tabs = wp3TabColors(scheme)
            assertEquals(1f, tabs.bar.alpha)
            assertEquals(1f, tabs.indicator.alpha)
            text(tabs.selectedLabel, tabs.indicator, "selected tab label")
            text(tabs.unselectedLabel, tabs.bar, "unselected tab label")
            nonText(tabs.border, tabs.bar, "selected tab border")
            nonText(tabs.unselectedIcon, tabs.bar, "unselected tab icon")
            text(scheme.onPrimaryContainer, scheme.primaryContainer, "selected chip")
            text(scheme.onSurface, scheme.surface, "unselected chip")
            nonText(scheme.outline, scheme.surface, "chip outline")
            nonText(scheme.primary, scheme.primaryContainer, "chip selected border")
            listOf(scheme.surface, semantic.surfaceRaised).forEach { base ->
                text(scheme.onSurface, base, "utility body")
                text(scheme.onSurfaceVariant, base, "utility support")
                text(scheme.primary, base, "utility action")
            }
            listOf(pressed, focused).forEach { alpha ->
                val chip = composite(AsaFeedback.neutralRippleColor.copy(alpha = alpha), scheme.primaryContainer)
                text(scheme.onPrimaryContainer, chip, "chip pressed a=$alpha")
                nonText(scheme.primary, chip, "chip focus a=$alpha")
                val utility = composite(AsaFeedback.neutralRippleColor.copy(alpha = alpha), scheme.surface)
                text(scheme.onSurface, utility, "utility pressed a=$alpha")
                text(scheme.primary, utility, "utility action pressed a=$alpha")
            }
        }
    }

    @Test
    fun wp3TaskErrorAndCompletionPairs_lightAndDark_meetContrast() {
        val pressed = installedRippleAlpha("getPressedAlpha")
        val focused = installedRippleAlpha("getFocusedAlpha")
        listOf(LightColors to LightSemanticColors, DarkColors to DarkSemanticColors).forEach { (scheme, semantic) ->
            text(scheme.onSurfaceVariant, scheme.surface, "task reward")
            text(semantic.success.foreground, scheme.surface, "task done label")
            text(semantic.warning.onContainer, semantic.warning.container, "task reward chip")
            text(semantic.success.onContainer, semantic.success.container, "task done")
            nonText(semantic.success.onContainer, semantic.success.container, "task done glyph")
            text(semantic.error.onContainer, semantic.error.container, "task error")
            nonText(semantic.error.onContainer, semantic.error.container, "task error glyph")
            text(semantic.info.onContainer, semantic.info.container, "task guidance")
            listOf(pressed, focused).forEach { alpha ->
                val done = composite(AsaFeedback.neutralRippleColor.copy(alpha = alpha), semantic.success.container)
                text(semantic.success.onContainer, done, "done pressed a=$alpha")
                val error = composite(AsaFeedback.neutralRippleColor.copy(alpha = alpha), semantic.error.container)
                text(semantic.error.onContainer, error, "error pressed a=$alpha")
                nonText(semantic.error.onContainer, error, "error glyph pressed a=$alpha")
            }
        }
    }

    @Test
    fun wp4CategoryPairs_lightAndDark_meetTextContrast() {
        ScheduleCategory.entries.forEach { category ->
            val light = scheduleCategoryColors(category, false)
            val dark = scheduleCategoryColors(category, true)
            text(light.content, light.container, "category $category light")
            text(dark.content, dark.container, "category $category dark")
        }
    }

    @Test
    fun wp4ControlsStatusAndTimeInput_meetContrast() {
        listOf(LightColors to LightSemanticColors, DarkColors to DarkSemanticColors).forEach { (scheme, semantic) ->
            text(scheme.onSurface, scheme.surface, "time input")
            text(scheme.onSurfaceVariant, scheme.surface, "time support")
            text(scheme.primary, scheme.surface, "time action")
            nonText(scheme.outline, scheme.surface, "time outline")
            listOf(semantic.success, semantic.warning, semantic.error, semantic.info).forEach { tone ->
                text(tone.onContainer, tone.container, "status")
                nonText(tone.onContainer, tone.container, "status glyph")
            }
            text(scheme.onPrimary, scheme.primary, "save button")
        }
    }

    @Test
    fun wp4PressedFocusedAndSelectedPairs_meetContrast() {
        val pressed = installedRippleAlpha("getPressedAlpha")
        val focused = installedRippleAlpha("getFocusedAlpha")
        listOf(LightColors to LightSemanticColors, DarkColors to DarkSemanticColors).forEach { (scheme, semantic) ->
            listOf(pressed, focused).forEach { alpha ->
                val chip = composite(AsaFeedback.neutralRippleColor.copy(alpha = alpha), scheme.primaryContainer)
                text(scheme.onPrimaryContainer, chip, "selected chip a=$alpha")
                nonText(scheme.primary, chip, "selected border a=$alpha")
                val field = composite(AsaFeedback.neutralRippleColor.copy(alpha = alpha), scheme.surface)
                text(scheme.onSurface, field, "field a=$alpha")
                nonText(scheme.primary, field, "focus a=$alpha")
                val warning = composite(AsaFeedback.neutralRippleColor.copy(alpha = alpha), semantic.warning.container)
                text(semantic.warning.onContainer, warning, "warning a=$alpha")
            }
            // Disabled controls use a 38% foreground and are not claimed as active-control contrast.
            val disabled = composite(scheme.onSurface.copy(alpha = 0.38f), scheme.surface)
            assertTrue(contrastRatio(disabled, scheme.surface) < 4.5)
        }
    }

    @Test
    fun wp5ItemDetailAndOwnershipPairs_lightAndDark_meetContrast() {
        listOf(LightColors to LightSemanticColors, DarkColors to DarkSemanticColors).forEach { (scheme, semantic) ->
            text(scheme.onSurface, scheme.surface, "item name on card")
            text(scheme.onSurfaceVariant, scheme.surface, "type and price support")
            text(scheme.onBackground, scheme.background, "heading and balance")
            text(scheme.onSurfaceVariant, scheme.background, "preview caption")
            text(scheme.onSurface, semantic.surfaceRaised, "detail text near artwork well")
            text(semantic.success.foreground, scheme.surface, "owned/worn label")
            nonText(semantic.success.foreground, scheme.surface, "owned check")
            text(scheme.onPrimaryContainer, scheme.primaryContainer, "selected section/category")
            nonText(scheme.primary, scheme.surface, "selected chip border on surface")
            nonText(scheme.outline, scheme.surface, "unselected chip border")
            text(scheme.onSurface, scheme.surface, "unselected chip label")
        }
    }

    @Test
    fun wp5ShortagePendingAndResultPairs_lightAndDark_meetContrast() {
        listOf(LightColors to LightSemanticColors, DarkColors to DarkSemanticColors).forEach { (_, semantic) ->
            listOf(
                "shortage" to semantic.warning,
                "pending/renderer note" to semantic.info,
                "save or read failure" to semantic.error,
                "purchase or use confirmed" to semantic.success,
            ).forEach { (name, tone) ->
                text(tone.onContainer, tone.container, name)
                nonText(tone.onContainer, tone.container, "$name glyph")
            }
        }
    }

    @Test
    fun wp5PressedFocusedAndSelectedPairs_lightAndDark_meetContrast() {
        val pressed = installedRippleAlpha("getPressedAlpha")
        val focused = installedRippleAlpha("getFocusedAlpha")
        listOf(LightColors to LightSemanticColors, DarkColors to DarkSemanticColors).forEach { (scheme, _) ->
            listOf(pressed, focused).forEach { alpha ->
                val buy = composite(AsaFeedback.primaryRippleColor.copy(alpha = alpha), scheme.primary)
                text(scheme.onPrimary, buy, "buy/use button a=$alpha")
                nonText(scheme.onPrimary, buy, "primary focus ring a=$alpha")
                val secondary = composite(AsaFeedback.neutralRippleColor.copy(alpha = alpha), scheme.surface)
                text(scheme.primary, secondary, "view/secondary action a=$alpha")
                text(scheme.onSurface, secondary, "card under press a=$alpha")
                val chip = composite(AsaFeedback.neutralRippleColor.copy(alpha = alpha), scheme.primaryContainer)
                text(scheme.onPrimaryContainer, chip, "selected chip a=$alpha")
                nonText(scheme.primary, chip, "selected chip check/border a=$alpha")
            }
            // Disabled buy keeps disabled semantics; its shortage is explained in readable text outside it.
            val disabledFill = composite(scheme.onSurface.copy(alpha = 0.12f), scheme.surface)
            val disabledText = composite(scheme.onSurface.copy(alpha = 0.38f), disabledFill)
            assertTrue(contrastRatio(disabledText, disabledFill) < 4.5)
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

    // Public Material 3 API, so this stays common code (no JVM reflection).
    private fun installedRippleAlpha(getter: String): Float {
        val ripple = androidx.compose.material3.RippleDefaults.RippleAlpha
        return when (getter) {
            "getPressedAlpha" -> ripple.pressedAlpha
            "getFocusedAlpha" -> ripple.focusedAlpha
            else -> error("unknown ripple alpha $getter")
        }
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
