package io.github.tavantuan24.asalife.feature.home

import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Composable

@Composable
actual fun CloseOnBack(enabled: Boolean, onBack: () -> Unit) {
    BackHandler(enabled = enabled, onBack = onBack)
}
