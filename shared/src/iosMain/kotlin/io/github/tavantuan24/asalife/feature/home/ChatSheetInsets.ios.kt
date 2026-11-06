package io.github.tavantuan24.asalife.feature.home

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.window.DialogProperties

internal actual fun chatSheetDialogProperties(): DialogProperties =
    DialogProperties(
        dismissOnBackPress = true,
        dismissOnClickOutside = false,
        usePlatformDefaultWidth = false,
    )

@Composable
internal actual fun Modifier.chatSheetAboveSystemUi(): Modifier =
    windowInsetsPadding(WindowInsets.safeDrawing)
