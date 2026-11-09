package io.github.tavantuan24.asalife.app.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes
import androidx.compose.ui.unit.dp

object AsaShapes {
    val button: RoundedCornerShape = RoundedCornerShape(16.dp)
    val field: RoundedCornerShape = RoundedCornerShape(14.dp)
    val card: RoundedCornerShape = RoundedCornerShape(20.dp)
    val sheet: RoundedCornerShape = RoundedCornerShape(
        topStart = 28.dp,
        topEnd = 28.dp,
        bottomEnd = 0.dp,
        bottomStart = 0.dp,
    )
    val chip: RoundedCornerShape = RoundedCornerShape(percent = 50)
}

internal val AsaMaterialShapes: Shapes = Shapes(
    extraSmall = RoundedCornerShape(4.dp),
    small = RoundedCornerShape(14.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(28.dp),
)
