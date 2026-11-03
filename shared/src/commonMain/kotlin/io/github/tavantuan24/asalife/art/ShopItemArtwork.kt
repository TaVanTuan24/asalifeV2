package io.github.tavantuan24.asalife.art

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp

@Composable
fun ShopItemArtwork(
    assetKey: String,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    testTag: String? = null,
) {
    val artwork = AssetCatalog.itemArtworkFor(assetKey)
    val semantics = if (contentDescription == null) {
        Modifier.clearAndSetSemantics { }
    } else {
        Modifier.semantics { this.contentDescription = contentDescription }
    }
    Canvas(
        modifier
            .size(72.dp)
            .then(if (testTag != null) Modifier.testTag(testTag) else Modifier)
            .then(semantics),
    ) {
        drawItemGlyph(artwork)
    }
}

internal fun DrawScope.drawItemGlyph(artwork: ItemArtwork) {
    when (artwork) {
        ItemArtwork.SAKURA -> drawSakuraThumb()
        ItemArtwork.EVENING -> drawEveningThumb()
        ItemArtwork.BOW -> drawBowThumb()
        ItemArtwork.STAR -> drawStarThumb()
        ItemArtwork.COOKIE -> drawCookieThumb()
        ItemArtwork.ONIGIRI -> drawOnigiriThumb()
        ItemArtwork.TEA -> drawTeaThumb()
        ItemArtwork.PLANT -> drawPlantThumb()
        ItemArtwork.LAMP -> drawLampThumb()
        ItemArtwork.WALLPAPER -> drawWallpaperThumb()
        ItemArtwork.UNKNOWN -> drawUnknownThumb()
    }
}

private fun DrawScope.drawSakuraThumb() {
    drawRoundRect(Color(0xFFF48FB1), Offset(size.width * 0.28f, size.height * 0.22f), Size(size.width * 0.44f, size.height * 0.58f), CornerRadius(18f, 18f))
    drawCircle(Color(0xFFFFF8FB), size.minDimension * 0.08f, Offset(size.width * 0.42f, size.height * 0.48f))
    drawCircle(Color(0xFFFFF8FB), size.minDimension * 0.07f, Offset(size.width * 0.58f, size.height * 0.58f))
    drawCircle(Color(0xFFC2185B), size.minDimension * 0.025f, Offset(size.width * 0.42f, size.height * 0.48f))
}

private fun DrawScope.drawEveningThumb() {
    drawRoundRect(Color(0xFF3949AB), Offset(size.width * 0.28f, size.height * 0.2f), Size(size.width * 0.44f, size.height * 0.62f), CornerRadius(16f, 16f))
    drawRoundRect(Color(0xFFFFC857), Offset(size.width * 0.34f, size.height * 0.24f), Size(size.width * 0.32f, size.height * 0.08f), CornerRadius(4f, 4f))
    drawRoundRect(Color(0xFFFFC857), Offset(size.width * 0.32f, size.height * 0.72f), Size(size.width * 0.36f, size.height * 0.06f), CornerRadius(3f, 3f))
}

private fun DrawScope.drawBowThumb() {
    drawOval(Color(0xFFFF6FA5), Offset(size.width * 0.12f, size.height * 0.34f), Size(size.width * 0.34f, size.height * 0.28f))
    drawOval(Color(0xFFFF6FA5), Offset(size.width * 0.54f, size.height * 0.34f), Size(size.width * 0.34f, size.height * 0.28f))
    drawCircle(Color(0xFFAD1457), size.minDimension * 0.1f, Offset(size.width * 0.5f, size.height * 0.48f))
}

private fun DrawScope.drawStarThumb() {
    val path = Path()
    val cx = size.width * 0.5f
    val cy = size.height * 0.5f
    val r = size.minDimension * 0.32f
    val points = listOf(
        Offset(cx, cy - r),
        Offset(cx + r * 0.28f, cy - r * 0.28f),
        Offset(cx + r, cy),
        Offset(cx + r * 0.28f, cy + r * 0.28f),
        Offset(cx, cy + r),
        Offset(cx - r * 0.28f, cy + r * 0.28f),
        Offset(cx - r, cy),
        Offset(cx - r * 0.28f, cy - r * 0.28f),
    )
    points.forEachIndexed { index, point ->
        if (index == 0) path.moveTo(point.x, point.y) else path.lineTo(point.x, point.y)
    }
    path.close()
    drawPath(path, Color(0xFFFFC857))
}

private fun DrawScope.drawCookieThumb() {
    drawCircle(Color(0xFF8D6E63), size.minDimension * 0.28f, Offset(size.width * 0.5f, size.height * 0.5f))
    drawCircle(Color(0xFF4E342E), size.minDimension * 0.045f, Offset(size.width * 0.4f, size.height * 0.42f))
    drawCircle(Color(0xFF4E342E), size.minDimension * 0.04f, Offset(size.width * 0.58f, size.height * 0.5f))
    drawCircle(Color(0xFF4E342E), size.minDimension * 0.035f, Offset(size.width * 0.46f, size.height * 0.62f))
}

private fun DrawScope.drawOnigiriThumb() {
    val path = Path()
    path.moveTo(size.width * 0.5f, size.height * 0.22f)
    path.lineTo(size.width * 0.78f, size.height * 0.74f)
    path.lineTo(size.width * 0.22f, size.height * 0.74f)
    path.close()
    drawPath(path, Color(0xFFFFF8E1))
    drawRoundRect(Color(0xFF1B5E20), Offset(size.width * 0.32f, size.height * 0.5f), Size(size.width * 0.36f, size.height * 0.12f), CornerRadius(3f, 3f))
}

private fun DrawScope.drawTeaThumb() {
    drawRoundRect(Color(0xFFECEFF1), Offset(size.width * 0.28f, size.height * 0.42f), Size(size.width * 0.4f, size.height * 0.28f), CornerRadius(10f, 10f))
    drawOval(Color(0xFFC5E1A5), Offset(size.width * 0.34f, size.height * 0.4f), Size(size.width * 0.28f, size.height * 0.12f))
    drawArc(Color(0xFF90A4AE), 200f, 140f, false, Offset(size.width * 0.38f, size.height * 0.18f), Size(size.width * 0.1f, size.height * 0.18f), style = Stroke(width = 3f))
    drawArc(Color(0xFF90A4AE), 200f, 140f, false, Offset(size.width * 0.52f, size.height * 0.16f), Size(size.width * 0.1f, size.height * 0.18f), style = Stroke(width = 3f))
}

private fun DrawScope.drawPlantThumb() {
    drawRoundRect(Color(0xFF8D6E63), Offset(size.width * 0.36f, size.height * 0.62f), Size(size.width * 0.28f, size.height * 0.18f), CornerRadius(4f, 4f))
    drawCircle(Color(0xFF66BB6A), size.minDimension * 0.16f, Offset(size.width * 0.4f, size.height * 0.42f))
    drawCircle(Color(0xFF2E7D32), size.minDimension * 0.14f, Offset(size.width * 0.58f, size.height * 0.38f))
    drawCircle(Color(0xFF81C784), size.minDimension * 0.12f, Offset(size.width * 0.5f, size.height * 0.28f))
}

private fun DrawScope.drawLampThumb() {
    drawRoundRect(Color(0xFFFFE082), Offset(size.width * 0.32f, size.height * 0.22f), Size(size.width * 0.36f, size.height * 0.28f), CornerRadius(12f, 12f))
    drawRect(Color(0xFF6D4C41), Offset(size.width * 0.46f, size.height * 0.5f), Size(size.width * 0.08f, size.height * 0.22f))
    drawRoundRect(Color(0xFF5D4037), Offset(size.width * 0.3f, size.height * 0.7f), Size(size.width * 0.4f, size.height * 0.08f), CornerRadius(4f, 4f))
}

private fun DrawScope.drawWallpaperThumb() {
    drawRect(Color(0xFFE1BEE7), Offset.Zero, size)
    val step = size.minDimension * 0.22f
    var y = step * 0.4f
    while (y < size.height) {
        var x = step * 0.3f
        while (x < size.width) {
            drawCircle(Color(0xFFCE93D8), step * 0.18f, Offset(x, y))
            x += step
        }
        y += step
    }
}

private fun DrawScope.drawUnknownThumb() {
    drawRoundRect(Color(0xFFB0BEC5), Offset(size.width * 0.22f, size.height * 0.22f), Size(size.width * 0.56f, size.height * 0.56f), CornerRadius(8f, 8f), style = Stroke(width = 4f))
    drawLine(Color(0xFF78909C), Offset(size.width * 0.32f, size.height * 0.5f), Offset(size.width * 0.68f, size.height * 0.5f), strokeWidth = 4f)
}
