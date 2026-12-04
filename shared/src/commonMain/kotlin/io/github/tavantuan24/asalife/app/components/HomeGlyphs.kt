package io.github.tavantuan24.asalife.app.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.unit.dp

@Composable
fun MoreGlyph(color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier.size(24.dp)) {
        val radius = size.minDimension * 0.08f
        val y = size.height / 2f
        listOf(0.22f, 0.5f, 0.78f).forEach { fraction ->
            drawCircle(color, radius, Offset(size.width * fraction, y))
        }
    }
}

@Composable
fun HouseGlyph(color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier.size(24.dp)) {
        val roof = Path().apply {
            moveTo(size.width * 0.5f, size.height * 0.16f)
            lineTo(size.width * 0.16f, size.height * 0.48f)
            lineTo(size.width * 0.84f, size.height * 0.48f)
            close()
        }
        drawPath(roof, color)
        drawRoundRect(
            color = color,
            topLeft = Offset(size.width * 0.28f, size.height * 0.46f),
            size = Size(size.width * 0.44f, size.height * 0.38f),
            cornerRadius = CornerRadius(size.minDimension * 0.04f),
        )
    }
}

@Composable
fun BagGlyph(color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier.size(24.dp)) {
        drawRoundRect(
            color = color,
            topLeft = Offset(size.width * 0.18f, size.height * 0.34f),
            size = Size(size.width * 0.64f, size.height * 0.48f),
            cornerRadius = CornerRadius(size.minDimension * 0.12f),
        )
        drawArc(
            color = color,
            startAngle = 200f,
            sweepAngle = 140f,
            useCenter = false,
            topLeft = Offset(size.width * 0.3f, size.height * 0.12f),
            size = Size(size.width * 0.4f, size.height * 0.36f),
            style = Stroke(width = size.minDimension * 0.08f, cap = StrokeCap.Round),
        )
    }
}

@Composable
fun ChatGlyph(color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier.size(24.dp)) {
        drawRoundRect(
            color = color,
            topLeft = Offset(size.width * 0.12f, size.height * 0.16f),
            size = Size(size.width * 0.76f, size.height * 0.52f),
            cornerRadius = CornerRadius(size.minDimension * 0.18f),
        )
        val tail = Path().apply {
            moveTo(size.width * 0.28f, size.height * 0.64f)
            lineTo(size.width * 0.24f, size.height * 0.86f)
            lineTo(size.width * 0.48f, size.height * 0.66f)
            close()
        }
        drawPath(tail, color)
    }
}

@Composable
fun CalendarGlyph(color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier.size(24.dp)) {
        val stroke = size.minDimension * 0.08f
        drawRoundRect(
            color = color,
            topLeft = Offset(size.width * 0.16f, size.height * 0.22f),
            size = Size(size.width * 0.68f, size.height * 0.60f),
            cornerRadius = CornerRadius(size.minDimension * 0.08f),
            style = Stroke(width = stroke),
        )
        drawLine(
            color,
            Offset(size.width * 0.16f, size.height * 0.40f),
            Offset(size.width * 0.84f, size.height * 0.40f),
            stroke,
        )
        drawLine(color, Offset(size.width * 0.34f, size.height * 0.14f), Offset(size.width * 0.34f, size.height * 0.30f), stroke, StrokeCap.Round)
        drawLine(color, Offset(size.width * 0.66f, size.height * 0.14f), Offset(size.width * 0.66f, size.height * 0.30f), stroke, StrokeCap.Round)
    }
}

@Composable
fun PlusGlyph(color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier.size(22.dp)) {
        val stroke = size.minDimension * 0.12f
        drawLine(color, Offset(size.width * 0.22f, size.height / 2f), Offset(size.width * 0.78f, size.height / 2f), stroke, StrokeCap.Round)
        drawLine(color, Offset(size.width / 2f, size.height * 0.22f), Offset(size.width / 2f, size.height * 0.78f), stroke, StrokeCap.Round)
    }
}

@Composable
fun PersonGlyph(color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier.size(24.dp)) {
        drawCircle(color, size.minDimension * 0.16f, Offset(size.width / 2f, size.height * 0.30f))
        drawArc(
            color = color,
            startAngle = 200f,
            sweepAngle = 140f,
            useCenter = true,
            topLeft = Offset(size.width * 0.16f, size.height * 0.46f),
            size = Size(size.width * 0.68f, size.height * 0.70f),
        )
    }
}

@Composable
fun SpeakerGlyph(color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier.size(18.dp)) {
        val body = Path().apply {
            moveTo(size.width * 0.16f, size.height * 0.38f)
            lineTo(size.width * 0.36f, size.height * 0.38f)
            lineTo(size.width * 0.56f, size.height * 0.20f)
            lineTo(size.width * 0.56f, size.height * 0.80f)
            lineTo(size.width * 0.36f, size.height * 0.62f)
            lineTo(size.width * 0.16f, size.height * 0.62f)
            close()
        }
        drawPath(body, color)
        drawArc(
            color = color,
            startAngle = -40f,
            sweepAngle = 80f,
            useCenter = false,
            topLeft = Offset(size.width * 0.50f, size.height * 0.28f),
            size = Size(size.width * 0.32f, size.height * 0.44f),
            style = Stroke(width = size.minDimension * 0.08f, cap = StrokeCap.Round),
        )
    }
}

@Composable
fun StopGlyph(color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier.size(18.dp)) {
        drawRoundRect(
            color = color,
            topLeft = Offset(size.width * 0.28f, size.height * 0.28f),
            size = Size(size.width * 0.44f, size.height * 0.44f),
            cornerRadius = CornerRadius(size.minDimension * 0.08f),
        )
    }
}

@Composable
fun SendGlyph(color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier.size(20.dp)) {
        val plane = Path().apply {
            moveTo(size.width * 0.16f, size.height * 0.48f)
            lineTo(size.width * 0.84f, size.height * 0.18f)
            lineTo(size.width * 0.48f, size.height * 0.84f)
            lineTo(size.width * 0.42f, size.height * 0.54f)
            close()
        }
        drawPath(plane, color)
    }
}

@Composable
fun CloseGlyph(color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier.size(20.dp)) {
        val stroke = size.minDimension * 0.12f
        drawLine(color, Offset(size.width * 0.25f, size.height * 0.25f), Offset(size.width * 0.75f, size.height * 0.75f), stroke, StrokeCap.Round)
        drawLine(color, Offset(size.width * 0.75f, size.height * 0.25f), Offset(size.width * 0.25f, size.height * 0.75f), stroke, StrokeCap.Round)
    }
}

@Composable
fun SunGlyph(color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier.size(40.dp)) {
        drawCircle(color, size.minDimension * 0.22f)
        val stroke = size.minDimension * 0.06f
        for (index in 0 until 8) {
            val angle = (index / 8.0 * 2.0 * kotlin.math.PI).toFloat()
            val inner = size.minDimension * 0.32f
            val outer = size.minDimension * 0.44f
            val center = Offset(size.width / 2f, size.height / 2f)
            drawLine(
                color,
                center + Offset(kotlin.math.cos(angle) * inner, kotlin.math.sin(angle) * inner),
                center + Offset(kotlin.math.cos(angle) * outer, kotlin.math.sin(angle) * outer),
                stroke,
                StrokeCap.Round,
            )
        }
    }
}

@Composable
fun TomatoGlyph(color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier.size(40.dp)) {
        drawCircle(color, size.minDimension * 0.32f, Offset(size.width / 2f, size.height * 0.56f))
        drawRoundRect(
            color = Color(0xFF3E8E41),
            topLeft = Offset(size.width * 0.42f, size.height * 0.12f),
            size = Size(size.width * 0.16f, size.height * 0.16f),
            cornerRadius = CornerRadius(4f),
        )
    }
}

@Composable
fun TargetGlyph(color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier.size(40.dp)) {
        val center = Offset(size.width / 2f, size.height / 2f)
        drawCircle(color, size.minDimension * 0.36f, center, style = Stroke(size.minDimension * 0.08f))
        drawCircle(color, size.minDimension * 0.18f, center, style = Stroke(size.minDimension * 0.08f))
        drawCircle(color, size.minDimension * 0.06f, center)
    }
}

@Composable
fun CheckGlyph(color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier.size(28.dp)) {
        val stroke = size.minDimension * 0.12f
        drawLine(
            color,
            Offset(size.width * 0.22f, size.height * 0.52f),
            Offset(size.width * 0.42f, size.height * 0.72f),
            stroke,
            StrokeCap.Round,
        )
        drawLine(
            color,
            Offset(size.width * 0.42f, size.height * 0.72f),
            Offset(size.width * 0.78f, size.height * 0.28f),
            stroke,
            StrokeCap.Round,
        )
    }
}

@Composable
fun GearGlyph(color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier.size(24.dp)) {
        val tooth = Size(size.width * 0.16f, size.height * 0.2f)
        repeat(8) { i ->
            rotate(i * 45f) {
                drawRoundRect(
                    color = color,
                    topLeft = Offset(center.x - tooth.width / 2, size.height * 0.06f),
                    size = tooth,
                    cornerRadius = CornerRadius(tooth.width * 0.3f),
                )
            }
        }
        drawCircle(color, radius = size.minDimension * 0.3f, style = Stroke(width = size.minDimension * 0.13f))
    }
}

@Composable
fun BellGlyph(color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier.size(24.dp)) {
        val u = size.width / 24f
        val stroke = Stroke(width = 2 * u, cap = StrokeCap.Round, join = StrokeJoin.Round)
        drawPath(
            Path().apply {
                moveTo(6 * u, 16 * u)
                lineTo(6 * u, 11 * u)
                cubicTo(6 * u, 7.7f * u, 8.7f * u, 5 * u, 12 * u, 5 * u)
                cubicTo(15.3f * u, 5 * u, 18 * u, 7.7f * u, 18 * u, 11 * u)
                lineTo(18 * u, 16 * u)
                lineTo(19.5f * u, 18 * u)
                lineTo(4.5f * u, 18 * u)
                close()
            },
            color,
            style = stroke,
        )
        drawLine(color, Offset(10.5f * u, 21 * u), Offset(13.5f * u, 21 * u), 2 * u, StrokeCap.Round)
    }
}
