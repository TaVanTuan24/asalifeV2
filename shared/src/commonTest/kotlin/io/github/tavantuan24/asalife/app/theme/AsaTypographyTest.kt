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
        val body = FontFamily.Serif
        val display = FontFamily.Default
        val type = createAsaTypography(body, display)
        assertRole(type.displayLarge, 56, 64, FontWeight.Bold, display)
        assertRole(type.displayMedium, 26, 34, FontWeight.ExtraBold, display)
        assertRole(type.displaySmall, 26, 34, FontWeight.ExtraBold, display)
        assertRole(type.headlineLarge, 26, 34, FontWeight.ExtraBold, display)
        assertRole(type.headlineMedium, 26, 34, FontWeight.ExtraBold, display)
        assertRole(type.headlineSmall, 20, 28, FontWeight.ExtraBold, display)
        assertRole(type.titleLarge, 20, 28, FontWeight.ExtraBold, display)
        assertRole(type.titleMedium, 18, 26, FontWeight.Bold, display)
        assertRole(type.titleSmall, 16, 24, FontWeight.Bold, display)
        assertRole(type.bodyLarge, 16, 24, FontWeight.Normal, body)
        assertRole(type.bodyMedium, 14, 21, FontWeight.Normal, body)
        assertRole(type.bodySmall, 12, 18, FontWeight.Medium, body)
        assertRole(type.labelLarge, 15, 22, FontWeight.ExtraBold, display)
        assertRole(type.labelMedium, 12, 18, FontWeight.Medium, body)
        assertRole(type.labelSmall, 12, 18, FontWeight.Medium, body)
    }

    @Test
    fun clockRole_keepsApprovedMetrics_withoutUnsupportedFontFeatures() {
        val clock = createAsaTypography(FontFamily.SansSerif).displayLarge
        assertEquals(56.sp, clock.fontSize)
        assertEquals(64.sp, clock.lineHeight)
        assertEquals(FontWeight.Bold, clock.fontWeight)
        assertEquals(0.sp, clock.letterSpacing)
        assertEquals(FontSynthesis.None, clock.fontSynthesis)
        assertNull(clock.fontFeatureSettings)
        assertEquals(FontFamily.SansSerif, clock.fontFamily)
    }

    private fun assertRole(style: TextStyle, size: Int, line: Int, weight: FontWeight, family: FontFamily) {
        assertEquals(size.sp, style.fontSize)
        assertEquals(line.sp, style.lineHeight)
        assertEquals(weight, style.fontWeight)
        assertEquals(0.sp, style.letterSpacing)
        assertEquals(FontSynthesis.None, style.fontSynthesis)
        assertNull(style.fontFeatureSettings)
        assertEquals(family, style.fontFamily)
    }
}
