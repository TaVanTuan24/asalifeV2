package io.github.tavantuan24.asalife.app.theme

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

object AsaSpacing {
    val xxs: Dp = 4.dp
    val xs: Dp = 8.dp
    val sm: Dp = 12.dp
    val md: Dp = 16.dp
    val lg: Dp = 24.dp
    val xl: Dp = 32.dp
}

object AsaSizes {
    val minTouchTarget: Dp = 48.dp
    val primaryMinHeight: Dp = 56.dp
    val controlMinHeight: Dp = 48.dp
    val icon: Dp = 24.dp
    val chipCheck: Dp = 18.dp
    val border: Dp = 1.dp
    val selectedBorder: Dp = 2.dp
    val focusBorder: Dp = 2.dp
    val buttonPadding: PaddingValues = PaddingValues(horizontal = 20.dp, vertical = 12.dp)
    val chipPadding: PaddingValues = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
}

object AsaElevation {
    val card: Dp = 0.dp
    val raised: Dp = 1.dp
    val floating: Dp = 3.dp
    val sheet: Dp = 8.dp
}
