package io.github.tavantuan24.asalife.app.theme

import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color

internal val LegacyLightColors = lightColorScheme(
    primary = Color(0xFF6F5AA8),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFE6DEFF),
    onPrimaryContainer = Color(0xFF241448),
    secondary = Color(0xFFB85B78),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFFFD9E3),
    onSecondaryContainer = Color(0xFF3F1020),
    background = Color(0xFFFFF8F1),
    onBackground = Color(0xFF2C2433),
    surface = Color(0xFFFFF8F1),
    onSurface = Color(0xFF2C2433),
    surfaceVariant = Color(0xFFF3E6F8),
    onSurfaceVariant = Color(0xFF4A4054),
    error = Color(0xFFBA1A1A),
    onError = Color(0xFFFFFFFF),
)

internal val LegacyDarkColors = darkColorScheme(
    primary = Color(0xFFD4C4FF),
    onPrimary = Color(0xFF351F63),
    primaryContainer = Color(0xFF4C3A7A),
    onPrimaryContainer = Color(0xFFE6DEFF),
    secondary = Color(0xFFFFB1C6),
    onSecondary = Color(0xFF5C2034),
    secondaryContainer = Color(0xFF7A3950),
    onSecondaryContainer = Color(0xFFFFD9E3),
    background = Color(0xFF1C1224),
    onBackground = Color(0xFFF6F0FA),
    surface = Color(0xFF26182F),
    onSurface = Color(0xFFF6F0FA),
    surfaceVariant = Color(0xFF3A2A46),
    onSurfaceVariant = Color(0xFFD5C6E2),
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005),
)

internal val LegacyTypography = Typography()

internal val LegacyShapes: Shapes = Shapes()
