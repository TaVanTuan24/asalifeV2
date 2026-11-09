package io.github.tavantuan24.asalife.app.theme

import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontSynthesis
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class AsaTypographyTest {
    @Test
    fun allMaterialRoles_useApprovedMetricsAndBundledWeights() {
        val type = createAsaTypography(FontFamily.Default)
        assertRole(type.displayLarge, 56, 64, FontWeight.Medium)
        assertRole(type.displayMedium, 26, 34, FontWeight.SemiBold)
        assertRole(type.displaySmall, 26, 34, FontWeight.SemiBold)
        assertRole(type.headlineLarge, 26, 34, FontWeight.SemiBold)
        assertRole(type.headlineMedium, 26, 34, FontWeight.SemiBold)
        assertRole(type.headlineSmall, 20, 28, FontWeight.SemiBold)
        assertRole(type.titleLarge, 20, 28, FontWeight.SemiBold)
        assertRole(type.titleMedium, 18, 26, FontWeight.SemiBold)
        assertRole(type.titleSmall, 16, 24, FontWeight.Medium)
        assertRole(type.bodyLarge, 16, 24, FontWeight.Normal)
        assertRole(type.bodyMedium, 14, 21, FontWeight.Normal)
        assertRole(type.bodySmall, 12, 18, FontWeight.Medium)
        assertRole(type.labelLarge, 15, 22, FontWeight.SemiBold)
        assertRole(type.labelMedium, 12, 18, FontWeight.Medium)
        assertRole(type.labelSmall, 12, 18, FontWeight.Medium)
    }

    @Test
    fun clockRole_keepsApprovedMetrics_withoutUnsupportedFontFeatures() {
        val clock = createAsaTypography(FontFamily.SansSerif).displayLarge
        assertEquals(56.sp, clock.fontSize)
        assertEquals(64.sp, clock.lineHeight)
        assertEquals(FontWeight.Medium, clock.fontWeight)
        assertEquals(0.sp, clock.letterSpacing)
        assertEquals(FontSynthesis.None, clock.fontSynthesis)
        assertNull(clock.fontFeatureSettings)
        assertEquals(FontFamily.SansSerif, clock.fontFamily)
    }

    private fun assertRole(style: TextStyle, size: Int, line: Int, weight: FontWeight) {
        assertEquals(size.sp, style.fontSize)
        assertEquals(line.sp, style.lineHeight)
        assertEquals(weight, style.fontWeight)
        assertEquals(0.sp, style.letterSpacing)
        assertEquals(FontSynthesis.None, style.fontSynthesis)
        assertNull(style.fontFeatureSettings)
        assertEquals(FontFamily.Default, style.fontFamily)
    }
}
