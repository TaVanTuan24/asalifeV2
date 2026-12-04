package io.github.tavantuan24.asalife.app.components

import androidx.compose.runtime.Composable

@Composable
expect fun CloseOnBack(enabled: Boolean, onBack: () -> Unit)
