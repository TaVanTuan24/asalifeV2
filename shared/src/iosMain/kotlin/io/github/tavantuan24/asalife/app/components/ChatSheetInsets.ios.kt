package io.github.tavantuan24.asalife.app.components

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.window.DialogProperties

internal actual fun chatSheetDialogProperties(): DialogProperties =
    DialogProperties(
        dismissOnBackPress = true,
        dismissOnClickOutside = false,
        usePlatformDefaultWidth = false,
    )

@Composable
internal actual fun rememberChatSheetInsets(): ChatSheetInsetPadding {
    val density = LocalDensity.current
    val layoutDirection = LocalLayoutDirection.current
    val safe = WindowInsets.safeDrawing
    return ChatSheetInsetPadding(
        windowStart = with(density) { safe.getLeft(density, layoutDirection).toDp() },
        windowTop = with(density) { safe.getTop(density).toDp() },
        windowEnd = with(density) { safe.getRight(density, layoutDirection).toDp() },
        contentBottom = with(density) { safe.getBottom(density).toDp() },
    )
}
