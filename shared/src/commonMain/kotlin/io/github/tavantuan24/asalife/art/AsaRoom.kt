package io.github.tavantuan24.asalife.art

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color

@Composable
fun AsaRoom(
    decorationAssetKey: String?,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val decoration = AssetCatalog.resolveDecorationKey(decorationAssetKey)
    Box(modifier) {
        Canvas(Modifier.fillMaxSize()) {
            if (decoration == AssetCatalog.WALLPAPER_DECOR) {
                drawRect(Color(0xFFF3E5F5))
                val step = size.minDimension * 0.18f
                var y = step
                while (y < size.height) {
                    var x = step
                    while (x < size.width) {
                        drawCircle(Color(0xFFE1BEE7), step * 0.16f, Offset(x, y))
                        x += step
                    }
                    y += step
                }
            } else {
                drawRect(Color(0xFFFFF8F2))
                drawRect(Color(0xFFFFE0B2), Offset(0f, size.height * 0.72f), Size(size.width, size.height * 0.28f))
            }
        }
        if (decoration == AssetCatalog.PLANT_DECOR || decoration == AssetCatalog.LAMP_DECOR) {
            Canvas(Modifier.fillMaxSize()) {
                val left = size.width * 0.08f
                val floor = size.height * 0.78f
                if (decoration == AssetCatalog.PLANT_DECOR) {
                    drawRoundRect(Color(0xFF8D6E63), Offset(left, floor - 28f), Size(36f, 28f), CornerRadius(6f, 6f))
                    drawCircle(Color(0xFF66BB6A), 18f, Offset(left + 10f, floor - 40f))
                    drawCircle(Color(0xFF2E7D32), 16f, Offset(left + 28f, floor - 48f))
                    drawCircle(Color(0xFF81C784), 14f, Offset(left + 18f, floor - 62f))
                } else {
                    drawRoundRect(Color(0xFFFFE082), Offset(left, floor - 78f), Size(34f, 28f), CornerRadius(8f, 8f))
                    drawRect(Color(0xFF6D4C41), Offset(left + 14f, floor - 50f), Size(8f, 36f))
                    drawRoundRect(Color(0xFF5D4037), Offset(left - 4f, floor - 16f), Size(46f, 10f), CornerRadius(4f, 4f))
                }
            }
        }
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            content()
        }
    }
}
