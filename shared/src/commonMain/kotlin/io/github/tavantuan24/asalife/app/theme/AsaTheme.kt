package io.github.tavantuan24.asalife.app.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.text.font.FontFamily

object AsaDesign {
    val colors: AsaSemanticColors
        @Composable
        @ReadOnlyComposable
        get() = LocalAsaSemanticColors.current
}

internal val LocalAsaSemanticColors = staticCompositionLocalOf<AsaSemanticColors> {
    error("AsaDesign.colors is only available inside AsaTheme or AsaV2Theme")
}

@Composable
fun AsaTheme(
    darkTheme: Boolean = asaDarkTheme(),
    content: @Composable () -> Unit,
) {
    val semantic = if (darkTheme) DarkSemanticColors else LightSemanticColors
    CompositionLocalProvider(LocalAsaSemanticColors provides semantic) {
        MaterialTheme(
            colorScheme = if (darkTheme) LegacyDarkColors else LegacyLightColors,
            typography = LegacyTypography,
            shapes = LegacyShapes,
            content = content,
        )
    }
}

@Composable
fun AsaV2Theme(
    darkTheme: Boolean = asaDarkTheme(),
    useSystemFont: Boolean = false,
    content: @Composable () -> Unit,
) {
    val body = if (useSystemFont) FontFamily.Default else rememberBeVietnamProFontFamily()
    val display = if (useSystemFont) FontFamily.Default else rememberNunitoFontFamily()
    val typography = remember(body, display) { createAsaTypography(body, display) }
    val semantic = if (darkTheme) DarkSemanticColors else LightSemanticColors
    CompositionLocalProvider(LocalAsaSemanticColors provides semantic) {
        MaterialTheme(
            colorScheme = if (darkTheme) DarkColors else LightColors,
            typography = typography,
            shapes = AsaMaterialShapes,
            content = content,
        )
    }
}
