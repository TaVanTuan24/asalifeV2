package io.github.tavantuan24.asalife.app.theme

import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

object AsaClay {
    val lipDepth: Dp = 4.dp
    val pressDepth: Dp = 3.dp

    /** The darker "lip" under a filled control, the same in light and dark. */
    fun lipFor(fill: Color): Color = compositeOver(Color.Black.copy(alpha = 0.28f), fill)
}

/** Cozy Clay depth: a copy of [shape] drawn [depth] lower, behind the content. Layout size is unchanged. */
fun Modifier.clayLip(color: Color, shape: Shape, depth: Dp = AsaClay.lipDepth): Modifier = drawBehind {
    val outline = shape.createOutline(size, layoutDirection, this)
    translate(top = depth.toPx()) { drawOutline(outline, color) }
}
