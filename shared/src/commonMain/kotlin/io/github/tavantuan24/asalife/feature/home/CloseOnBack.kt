package io.github.tavantuan24.asalife.feature.home

import androidx.compose.runtime.Composable

@Composable
expect fun CloseOnBack(enabled: Boolean, onBack: () -> Unit)
