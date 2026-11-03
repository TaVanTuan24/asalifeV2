package io.github.tavantuan24.asalife.art

import androidx.compose.foundation.Canvas
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.clearAndSetSemantics
import kotlin.math.min
import androidx.compose.ui.unit.dp

private const val DESIGN_W = 200f
private const val DESIGN_H = 260f

private val Hair = Color(0xFF5C3A7A)
private val Skin = Color(0xFFFFD7C2)
private val Blush = Color(0xFFF2A3B5)
private val Ink = Color(0xFF2C2140)
private val Dress = Color(0xFF8E7CC3)
private val Trim = Color(0xFFF2B6C6)
private val Sakura = Color(0xFFF48FB1)
private val SakuraDeep = Color(0xFFC2185B)
private val Petal = Color(0xFFFFF8FB)
private val BowPink = Color(0xFFFF6FA5)
private val BowKnot = Color(0xFFAD1457)
private val Star = Color(0xFFFFC857)
private val Mouth = Color(0xFF6B3A4A)
private val Indigo = Color(0xFF3949AB)
private val Gold = Color(0xFFFFC857)
private val Cookie = Color(0xFF8D6E63)
private val Chip = Color(0xFF4E342E)
private val Rice = Color(0xFFFFF8E1)
private val Seaweed = Color(0xFF2E7D32)
private val Tea = Color(0xFFC5E1A5)
private val Cup = Color(0xFFECEFF1)

private class AsaCanvas(
    val scope: DrawScope,
    val scale: Float,
    val ox: Float,
    val oy: Float,
) {
    fun x(value: Float) = ox + value * scale

    fun y(value: Float) = oy + value * scale

    fun s(value: Float) = value * scale

    fun circle(cx: Float, cy: Float, radius: Float, color: Color) {
        scope.drawCircle(color, s(radius), Offset(x(cx), y(cy)))
    }

    fun oval(cx: Float, cy: Float, w: Float, h: Float, color: Color) {
        scope.drawOval(
            color = color,
            topLeft = Offset(x(cx - w / 2f), y(cy - h / 2f)),
            size = Size(s(w), s(h)),
        )
    }

    fun roundRect(left: Float, top: Float, w: Float, h: Float, radius: Float, color: Color) {
        scope.drawRoundRect(
            color = color,
            topLeft = Offset(x(left), y(top)),
            size = Size(s(w), s(h)),
            cornerRadius = CornerRadius(s(radius), s(radius)),
        )
    }

    fun line(x1: Float, y1: Float, x2: Float, y2: Float, color: Color, stroke: Float) {
        scope.drawLine(
            color = color,
            start = Offset(x(x1), y(y1)),
            end = Offset(x(x2), y(y2)),
            strokeWidth = s(stroke),
            cap = StrokeCap.Round,
        )
    }

    fun arc(
        cx: Float,
        cy: Float,
        w: Float,
        h: Float,
        start: Float,
        sweep: Float,
        color: Color,
        stroke: Float,
    ) {
        scope.drawArc(
            color = color,
            startAngle = start,
            sweepAngle = sweep,
            useCenter = false,
            topLeft = Offset(x(cx - w / 2f), y(cy - h / 2f)),
            size = Size(s(w), s(h)),
            style = Stroke(width = s(stroke), cap = StrokeCap.Round),
        )
    }

    fun star(cx: Float, cy: Float, radius: Float, color: Color) {
        val path = Path()
        val points = listOf(
            cx to cy - radius,
            cx + radius * 0.28f to cy - radius * 0.28f,
            cx + radius to cy,
            cx + radius * 0.28f to cy + radius * 0.28f,
            cx to cy + radius,
            cx - radius * 0.28f to cy + radius * 0.28f,
            cx - radius to cy,
            cx - radius * 0.28f to cy - radius * 0.28f,
        )
        points.forEachIndexed { index, (px, py) ->
            if (index == 0) path.moveTo(x(px), y(py)) else path.lineTo(x(px), y(py))
        }
        path.close()
        scope.drawPath(path, color)
    }
}

@Composable
fun AsaCharacter(
    expression: AsaExpression,
    modifier: Modifier = Modifier,
    outfitAssetKey: String = AssetCatalog.DEFAULT_OUTFIT,
    accessoryAssetKey: String? = null,
    contentDescription: String,
    motionFrame: AsaMotionFrame = AsaMotionFrame.Still,
    eatingAssetKey: String? = null,
    decorative: Boolean = false,
) {
    val outfit = AssetCatalog.resolveOutfitKey(outfitAssetKey)
    val accessory = AssetCatalog.resolveAccessoryKey(accessoryAssetKey)
    val food = eatingAssetKey?.let(AssetCatalog::itemArtworkFor)?.takeIf { it != ItemArtwork.UNKNOWN }
    val backdrop = MaterialTheme.colorScheme.surfaceVariant
    val semanticsModifier = if (decorative) {
        Modifier.clearAndSetSemantics { }
    } else {
        Modifier.semantics {
            this.contentDescription = contentDescription
            role = Role.Image
        }
    }
    Canvas(
        modifier.then(semanticsModifier),
    ) {
        val scale = min(size.width / DESIGN_W, size.height / DESIGN_H)
        val shift = motionFrame.translateYDp.dp.toPx()
        withTransform({
            translate(top = shift)
            scale(motionFrame.scale, motionFrame.scale, Offset(size.width / 2f, size.height / 2f))
        }) {
            val canvas = AsaCanvas(
                scope = this,
                scale = scale,
                ox = (size.width - DESIGN_W * scale) / 2f,
                oy = (size.height - DESIGN_H * scale) / 2f,
            )
            canvas.circle(100f, 128f, 92f, backdrop)
            drawBaseLayer(canvas, expression)
            drawOutfitLayer(canvas, outfit)
            drawFaceLayer(canvas, expression, motionFrame.eyesClosed)
            if (accessory != null) {
                drawAccessoryLayer(canvas, accessory)
            }
            if (food != null) {
                drawHeldFood(canvas, food, motionFrame.foodOffsetDp)
            }
        }
    }
}

private fun drawBaseLayer(canvas: AsaCanvas, expression: AsaExpression) {
    canvas.circle(100f, 78f, 56f, Hair)
    canvas.circle(52f, 90f, 10f, Skin)
    canvas.circle(148f, 90f, 10f, Skin)
    canvas.circle(100f, 86f, 46f, Skin)
    canvas.oval(100f, 58f, 78f, 36f, Hair)
    canvas.roundRect(86f, 124f, 28f, 22f, 10f, Skin)
    if (expression == AsaExpression.CELEBRATING) {
        canvas.roundRect(28f, 78f, 18f, 52f, 9f, Skin)
        canvas.roundRect(154f, 78f, 18f, 52f, 9f, Skin)
        canvas.circle(37f, 74f, 11f, Skin)
        canvas.circle(163f, 74f, 11f, Skin)
    } else {
        canvas.roundRect(34f, 132f, 18f, 58f, 9f, Skin)
        canvas.roundRect(148f, 132f, 18f, 58f, 9f, Skin)
        canvas.circle(43f, 194f, 11f, Skin)
        canvas.circle(157f, 194f, 11f, Skin)
    }
}

private fun drawOutfitLayer(canvas: AsaCanvas, outfitKey: String) {
    when (outfitKey) {
        AssetCatalog.SAKURA_OUTFIT -> drawSakuraDress(canvas)
        AssetCatalog.EVENING_OUTFIT -> drawEveningDress(canvas)
        else -> drawDefaultDress(canvas)
    }
}

private fun drawEveningDress(canvas: AsaCanvas) {
    canvas.roundRect(62f, 132f, 76f, 98f, 28f, Indigo)
    canvas.roundRect(78f, 132f, 44f, 14f, 6f, Gold)
    canvas.roundRect(70f, 210f, 60f, 8f, 4f, Gold)
}

private fun drawSakuraDress(canvas: AsaCanvas) {
    canvas.roundRect(60f, 132f, 80f, 96f, 30f, Sakura)
    canvas.roundRect(74f, 132f, 52f, 18f, 8f, SakuraDeep)
    canvas.circle(76f, 178f, 7f, Petal)
    canvas.circle(100f, 194f, 8f, Petal)
    canvas.circle(124f, 178f, 7f, Petal)
    canvas.circle(76f, 178f, 2.4f, SakuraDeep)
    canvas.circle(100f, 194f, 2.6f, SakuraDeep)
    canvas.circle(124f, 178f, 2.4f, SakuraDeep)
    canvas.circle(88f, 164f, 4f, Petal)
    canvas.circle(112f, 160f, 4f, Petal)
}

private fun drawDefaultDress(canvas: AsaCanvas) {
    canvas.roundRect(68f, 136f, 64f, 78f, 22f, Dress)
    canvas.roundRect(84f, 136f, 32f, 16f, 8f, Trim)
    canvas.circle(100f, 168f, 5f, Trim)
}

private fun drawFaceLayer(canvas: AsaCanvas, expression: AsaExpression, eyesClosed: Boolean) {
    canvas.circle(78f, 92f, 7f, Blush)
    canvas.circle(122f, 92f, 7f, Blush)
    when (expression) {
        AsaExpression.IDLE -> {
            if (eyesClosed) closedEye(canvas, 78f) else openEye(canvas, 78f)
            if (eyesClosed) closedEye(canvas, 122f) else openEye(canvas, 122f)
            canvas.arc(100f, 104f, 18f, 12f, 20f, 140f, Mouth, 2.4f)
        }
        AsaExpression.HAPPY -> {
            canvas.arc(78f, 80f, 18f, 12f, 200f, 140f, Ink, 2.8f)
            canvas.arc(122f, 80f, 18f, 12f, 200f, 140f, Ink, 2.8f)
            canvas.arc(100f, 100f, 36f, 22f, 15f, 150f, Mouth, 3f)
        }
        AsaExpression.SLEEPY -> {
            canvas.roundRect(68f, 78f, 20f, 5f, 2.5f, Ink)
            canvas.roundRect(112f, 78f, 20f, 5f, 2.5f, Ink)
            canvas.line(90f, 108f, 110f, 108f, Mouth, 2.4f)
            canvas.line(150f, 48f, 158f, 40f, Ink, 2.2f)
            canvas.line(158f, 40f, 166f, 50f, Ink, 2.2f)
        }
        AsaExpression.TALKING -> {
            if (eyesClosed) closedEye(canvas, 78f) else openEye(canvas, 78f)
            if (eyesClosed) closedEye(canvas, 122f) else openEye(canvas, 122f)
            canvas.oval(100f, 110f, 18f, 16f, Mouth)
            canvas.oval(100f, 108f, 8f, 5f, Color(0xFFFFF1F4))
        }
        AsaExpression.CELEBRATING -> {
            canvas.arc(78f, 78f, 18f, 12f, 200f, 140f, Ink, 2.8f)
            canvas.arc(122f, 78f, 18f, 12f, 200f, 140f, Ink, 2.8f)
            canvas.arc(100f, 98f, 34f, 20f, 15f, 150f, Mouth, 3f)
            canvas.star(36f, 42f, 12f, Star)
            canvas.star(164f, 36f, 10f, Star)
            canvas.star(100f, 22f, 8f, Star)
        }
    }
}

private fun openEye(canvas: AsaCanvas, cx: Float) {
    canvas.oval(cx, 80f, 14f, 16f, Color.White)
    canvas.circle(cx, 82f, 4.2f, Ink)
    canvas.circle(cx - 1.5f, 80f, 1.4f, Color.White)
}

private fun closedEye(canvas: AsaCanvas, cx: Float) {
    canvas.arc(cx, 80f, 16f, 10f, 200f, 140f, Ink, 2.6f)
}

private fun drawAccessoryLayer(canvas: AsaCanvas, accessoryKey: String) {
    if (accessoryKey == AssetCatalog.BOW_ACCESSORY) {
        canvas.oval(76f, 48f, 26f, 16f, BowPink)
        canvas.oval(124f, 48f, 26f, 16f, BowPink)
        canvas.circle(100f, 48f, 7f, BowKnot)
        canvas.roundRect(96f, 52f, 8f, 16f, 3f, BowKnot)
    } else if (accessoryKey == AssetCatalog.STAR_ACCESSORY) {
        canvas.star(128f, 40f, 14f, Star)
        canvas.circle(128f, 40f, 3f, Gold)
    }
}

private fun drawHeldFood(canvas: AsaCanvas, food: ItemArtwork, offsetDp: Float) {
    val dy = offsetDp * 0.6f
    when (food) {
        ItemArtwork.COOKIE -> {
            canvas.circle(146f, 118f + dy, 16f, Cookie)
            canvas.circle(140f, 112f + dy, 2.2f, Chip)
            canvas.circle(152f, 120f + dy, 2.2f, Chip)
            canvas.circle(144f, 126f + dy, 2f, Chip)
        }
        ItemArtwork.ONIGIRI -> {
            canvas.roundRect(132f, 104f + dy, 28f, 24f, 4f, Rice)
            canvas.roundRect(136f, 112f + dy, 20f, 8f, 2f, Seaweed)
        }
        ItemArtwork.TEA -> {
            canvas.roundRect(132f, 112f + dy, 24f, 16f, 6f, Cup)
            canvas.oval(144f, 112f + dy, 16f, 8f, Tea)
            canvas.arc(140f, 100f + dy, 8f, 10f, 200f, 120f, Color(0xFFB0BEC5), 1.6f)
            canvas.arc(150f, 98f + dy, 8f, 10f, 200f, 120f, Color(0xFFB0BEC5), 1.6f)
        }
        else -> canvas.circle(146f, 118f + dy, 10f, Cookie)
    }
}
