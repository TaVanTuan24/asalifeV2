package io.github.tavantuan24.asalife.app.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf

/** The user's Giao diện choice, stored in `app_settings.themeChoice`. */
enum class AsaThemeChoice {
    SYSTEM,
    LIGHT,
    DARK,
    ;

    companion object {
        fun fromStored(value: String?): AsaThemeChoice = entries.firstOrNull { it.name == value } ?: SYSTEM
    }
}

/** Null means "follow the system", so screens outside the app root behave as before. */
val LocalAsaDarkTheme = compositionLocalOf<Boolean?> { null }

@Composable
fun asaDarkTheme(): Boolean = LocalAsaDarkTheme.current ?: isSystemInDarkTheme()

@Composable
fun AsaThemeChoice.isDark(): Boolean = when (this) {
    AsaThemeChoice.SYSTEM -> isSystemInDarkTheme()
    AsaThemeChoice.LIGHT -> false
    AsaThemeChoice.DARK -> true
}
