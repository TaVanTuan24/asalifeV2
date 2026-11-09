package io.github.tavantuan24.asalife.app.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color

internal fun compositeOver(foreground: Color, background: Color): Color {
    val alpha = foreground.alpha
    val rest = 1f - alpha
    return Color(
        red = foreground.red * alpha + background.red * rest,
        green = foreground.green * alpha + background.green * rest,
        blue = foreground.blue * alpha + background.blue * rest,
        alpha = 1f,
    )
}

object AsaFeedback {
    val primaryRippleColor: Color = Color(0xFF000000)
    val neutralRippleColor: Color = Color(0xFFFFFFFF)
}

@Immutable
data class AsaStatusColors(
    val foreground: Color,
    val onForeground: Color,
    val container: Color,
    val onContainer: Color,
)

@Immutable
data class AsaSemanticColors(
    val surfaceRaised: Color,
    val divider: Color,
    val scrim: Color,
    val success: AsaStatusColors,
    val warning: AsaStatusColors,
    val error: AsaStatusColors,
    val info: AsaStatusColors,
)

internal val LightSemanticColors = AsaSemanticColors(
    surfaceRaised = Color(0xFFF0EBF6),
    divider = Color(0xFFDED7E6),
    scrim = Color.Black.copy(alpha = 0.32f),
    success = AsaStatusColors(Color(0xFF256C51), Color(0xFFFFFFFF), Color(0xFFE2F2E9), Color(0xFF256C51)),
    warning = AsaStatusColors(Color(0xFF805200), Color(0xFFFFFFFF), Color(0xFFFFF0CF), Color(0xFF805200)),
    error = AsaStatusColors(Color(0xFFAA3346), Color(0xFFFFFFFF), Color(0xFFFCE4E8), Color(0xFF631D2A)),
    info = AsaStatusColors(Color(0xFF285C90), Color(0xFFFFFFFF), Color(0xFFE4EFFB), Color(0xFF285C90)),
)

internal val DarkSemanticColors = AsaSemanticColors(
    surfaceRaised = Color(0xFF2C2535),
    divider = Color(0xFF483F52),
    scrim = Color.Black.copy(alpha = 0.48f),
    success = AsaStatusColors(Color(0xFF9CDBB8), Color(0xFF123828), Color(0xFF193D2D), Color(0xFF9CDBB8)),
    warning = AsaStatusColors(Color(0xFFF0CC83), Color(0xFF3D2C0B), Color(0xFF43331A), Color(0xFFF0CC83)),
    error = AsaStatusColors(Color(0xFFFFB2BD), Color(0xFF601422), Color(0xFF4B2330), Color(0xFFFFD9DE)),
    info = AsaStatusColors(Color(0xFFACCDF5), Color(0xFF10324F), Color(0xFF23374D), Color(0xFFACCDF5)),
)

private val FixedPrimary = Color(0xFFE6DEFF)
private val FixedPrimaryDim = Color(0xFFD4C4FF)
private val FixedOnPrimary = Color(0xFF241448)
private val FixedOnPrimaryVariant = Color(0xFF493769)
private val FixedSecondary = Color(0xFFF8E2EC)
private val FixedSecondaryDim = Color(0xFFF2B7CE)
private val FixedOnSecondary = Color(0xFF54233A)
private val FixedOnSecondaryVariant = Color(0xFF52243A)
private val FixedTertiary = Color(0xFFE4EFFB)
private val FixedTertiaryDim = Color(0xFFACCDF5)
private val FixedOnTertiary = Color(0xFF285C90)
private val FixedOnTertiaryVariant = Color(0xFF23374D)

internal val LightColors: ColorScheme = lightColorScheme(
    primary = Color(0xFF6F5AA8),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFE6DEFF),
    onPrimaryContainer = Color(0xFF241448),
    inversePrimary = Color(0xFFD4C4FF),
    secondary = Color(0xFF9A4565),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFF8E2EC),
    onSecondaryContainer = Color(0xFF54233A),
    tertiary = LightSemanticColors.info.foreground,
    onTertiary = LightSemanticColors.info.onForeground,
    tertiaryContainer = LightSemanticColors.info.container,
    onTertiaryContainer = LightSemanticColors.info.onContainer,
    background = Color(0xFFFAF8FC),
    onBackground = Color(0xFF292332),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF292332),
    surfaceVariant = LightSemanticColors.surfaceRaised,
    onSurfaceVariant = Color(0xFF655C70),
    surfaceTint = Color(0xFF6F5AA8),
    inverseSurface = Color(0xFF211B29),
    inverseOnSurface = Color(0xFFF5EFF8),
    error = LightSemanticColors.error.foreground,
    onError = LightSemanticColors.error.onForeground,
    errorContainer = LightSemanticColors.error.container,
    onErrorContainer = LightSemanticColors.error.onContainer,
    outline = Color(0xFF887B96),
    outlineVariant = LightSemanticColors.divider,
    scrim = Color(0xFF000000),
    surfaceBright = Color(0xFFFFFFFF),
    surfaceDim = LightSemanticColors.surfaceRaised,
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFFFFFFF),
    surfaceContainer = Color(0xFFFFFFFF),
    surfaceContainerHigh = LightSemanticColors.surfaceRaised,
    surfaceContainerHighest = LightSemanticColors.surfaceRaised,
    primaryFixed = FixedPrimary,
    primaryFixedDim = FixedPrimaryDim,
    onPrimaryFixed = FixedOnPrimary,
    onPrimaryFixedVariant = FixedOnPrimaryVariant,
    secondaryFixed = FixedSecondary,
    secondaryFixedDim = FixedSecondaryDim,
    onSecondaryFixed = FixedOnSecondary,
    onSecondaryFixedVariant = FixedOnSecondaryVariant,
    tertiaryFixed = FixedTertiary,
    tertiaryFixedDim = FixedTertiaryDim,
    onTertiaryFixed = FixedOnTertiary,
    onTertiaryFixedVariant = FixedOnTertiaryVariant,
)

internal val DarkColors: ColorScheme = darkColorScheme(
    primary = Color(0xFFD4C4FF),
    onPrimary = Color(0xFF351F63),
    primaryContainer = Color(0xFF493769),
    onPrimaryContainer = Color(0xFFEDE4FF),
    inversePrimary = Color(0xFF6F5AA8),
    secondary = Color(0xFFF2B7CE),
    onSecondary = Color(0xFF52243A),
    secondaryContainer = Color(0xFF512F40),
    onSecondaryContainer = Color(0xFFFFDCE9),
    tertiary = DarkSemanticColors.info.foreground,
    onTertiary = DarkSemanticColors.info.onForeground,
    tertiaryContainer = DarkSemanticColors.info.container,
    onTertiaryContainer = DarkSemanticColors.info.onContainer,
    background = Color(0xFF17131D),
    onBackground = Color(0xFFF5EFF8),
    surface = Color(0xFF211B29),
    onSurface = Color(0xFFF5EFF8),
    surfaceVariant = DarkSemanticColors.surfaceRaised,
    onSurfaceVariant = Color(0xFFC4B9CE),
    surfaceTint = Color(0xFFD4C4FF),
    inverseSurface = Color(0xFFF5EFF8),
    inverseOnSurface = Color(0xFF292332),
    error = DarkSemanticColors.error.foreground,
    onError = DarkSemanticColors.error.onForeground,
    errorContainer = DarkSemanticColors.error.container,
    onErrorContainer = DarkSemanticColors.error.onContainer,
    outline = Color(0xFF988BA5),
    outlineVariant = DarkSemanticColors.divider,
    scrim = Color(0xFF000000),
    surfaceBright = DarkSemanticColors.surfaceRaised,
    surfaceDim = Color(0xFF17131D),
    surfaceContainerLowest = Color(0xFF17131D),
    surfaceContainerLow = Color(0xFF211B29),
    surfaceContainer = Color(0xFF211B29),
    surfaceContainerHigh = DarkSemanticColors.surfaceRaised,
    surfaceContainerHighest = DarkSemanticColors.surfaceRaised,
    primaryFixed = FixedPrimary,
    primaryFixedDim = FixedPrimaryDim,
    onPrimaryFixed = FixedOnPrimary,
    onPrimaryFixedVariant = FixedOnPrimaryVariant,
    secondaryFixed = FixedSecondary,
    secondaryFixedDim = FixedSecondaryDim,
    onSecondaryFixed = FixedOnSecondary,
    onSecondaryFixedVariant = FixedOnSecondaryVariant,
    tertiaryFixed = FixedTertiary,
    tertiaryFixedDim = FixedTertiaryDim,
    onTertiaryFixed = FixedOnTertiary,
    onTertiaryFixedVariant = FixedOnTertiaryVariant,
)
