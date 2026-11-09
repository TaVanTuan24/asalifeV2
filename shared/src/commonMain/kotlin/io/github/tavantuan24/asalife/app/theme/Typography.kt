package io.github.tavantuan24.asalife.app.theme

import androidx.compose.material3.Typography
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontSynthesis
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import io.github.tavantuan24.asalife.resources.Res
import io.github.tavantuan24.asalife.resources.be_vietnam_pro_medium
import io.github.tavantuan24.asalife.resources.be_vietnam_pro_regular
import io.github.tavantuan24.asalife.resources.be_vietnam_pro_semibold
import org.jetbrains.compose.resources.Font

@Composable
internal fun rememberBeVietnamProFontFamily(): FontFamily {
    val regular = Font(Res.font.be_vietnam_pro_regular, FontWeight.Normal, FontStyle.Normal)
    val medium = Font(Res.font.be_vietnam_pro_medium, FontWeight.Medium, FontStyle.Normal)
    val semibold = Font(Res.font.be_vietnam_pro_semibold, FontWeight.SemiBold, FontStyle.Normal)
    return remember(regular, medium, semibold) { FontFamily(regular, medium, semibold) }
}

internal fun createAsaTypography(fontFamily: FontFamily): Typography {
    fun style(size: Int, line: Int, weight: FontWeight) = TextStyle(
        fontFamily = fontFamily,
        fontWeight = weight,
        fontSize = size.sp,
        lineHeight = line.sp,
        letterSpacing = 0.sp,
        fontSynthesis = FontSynthesis.None,
    )
    return Typography(
        displayLarge = style(56, 64, FontWeight.Medium),
        displayMedium = style(26, 34, FontWeight.SemiBold),
        displaySmall = style(26, 34, FontWeight.SemiBold),
        headlineLarge = style(26, 34, FontWeight.SemiBold),
        headlineMedium = style(26, 34, FontWeight.SemiBold),
        headlineSmall = style(20, 28, FontWeight.SemiBold),
        titleLarge = style(20, 28, FontWeight.SemiBold),
        titleMedium = style(18, 26, FontWeight.SemiBold),
        titleSmall = style(16, 24, FontWeight.Medium),
        bodyLarge = style(16, 24, FontWeight.Normal),
        bodyMedium = style(14, 21, FontWeight.Normal),
        bodySmall = style(12, 18, FontWeight.Medium),
        labelLarge = style(15, 22, FontWeight.SemiBold),
        labelMedium = style(12, 18, FontWeight.Medium),
        labelSmall = style(12, 18, FontWeight.Medium),
    )
}
