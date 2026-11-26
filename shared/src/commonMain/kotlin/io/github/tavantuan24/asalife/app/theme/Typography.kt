package io.github.tavantuan24.asalife.app.theme

import androidx.compose.material3.Typography
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontSynthesis
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import io.github.tavantuan24.asalife.resources.Res
import io.github.tavantuan24.asalife.resources.be_vietnam_pro_medium
import io.github.tavantuan24.asalife.resources.be_vietnam_pro_regular
import io.github.tavantuan24.asalife.resources.be_vietnam_pro_semibold
import io.github.tavantuan24.asalife.resources.nunito_variable
import org.jetbrains.compose.resources.Font

@Composable
internal fun rememberBeVietnamProFontFamily(): FontFamily {
    val regular = Font(Res.font.be_vietnam_pro_regular, FontWeight.Normal, FontStyle.Normal)
    val medium = Font(Res.font.be_vietnam_pro_medium, FontWeight.Medium, FontStyle.Normal)
    val semibold = Font(Res.font.be_vietnam_pro_semibold, FontWeight.SemiBold, FontStyle.Normal)
    return remember(regular, medium, semibold) { FontFamily(regular, medium, semibold) }
}

/** Cozy Clay display face: headings, numbers and buttons. One variable file covers both weights. */
@Composable
internal fun rememberNunitoFontFamily(): FontFamily {
    @Composable
    fun nunito(weight: FontWeight) =
        Font(Res.font.nunito_variable, weight, FontStyle.Normal, FontVariation.Settings(FontVariation.weight(weight.weight)))
    val bold = nunito(FontWeight.Bold)
    val extraBold = nunito(FontWeight.ExtraBold)
    return remember(bold, extraBold) { FontFamily(bold, extraBold) }
}

/** [display] sets headings, titles, the clock and buttons; [body] sets everything else. */
internal fun createAsaTypography(body: FontFamily, display: FontFamily = body): Typography {
    fun style(size: Int, line: Int, weight: FontWeight, fontFamily: FontFamily = display) = TextStyle(
        fontFamily = fontFamily,
        fontWeight = weight,
        fontSize = size.sp,
        lineHeight = line.sp,
        letterSpacing = 0.sp,
        fontSynthesis = FontSynthesis.None,
    )
    return Typography(
        displayLarge = style(56, 64, FontWeight.Bold),
        displayMedium = style(26, 34, FontWeight.ExtraBold),
        displaySmall = style(26, 34, FontWeight.ExtraBold),
        headlineLarge = style(26, 34, FontWeight.ExtraBold),
        headlineMedium = style(26, 34, FontWeight.ExtraBold),
        headlineSmall = style(20, 28, FontWeight.ExtraBold),
        titleLarge = style(20, 28, FontWeight.ExtraBold),
        titleMedium = style(18, 26, FontWeight.Bold),
        titleSmall = style(16, 24, FontWeight.Bold),
        bodyLarge = style(16, 24, FontWeight.Normal, body),
        bodyMedium = style(14, 21, FontWeight.Normal, body),
        bodySmall = style(12, 18, FontWeight.Medium, body),
        labelLarge = style(15, 22, FontWeight.ExtraBold),
        labelMedium = style(12, 18, FontWeight.Medium, body),
        labelSmall = style(12, 18, FontWeight.Medium, body),
    )
}
