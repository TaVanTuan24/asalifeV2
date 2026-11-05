package io.github.tavantuan24.asalife.domain.overlay

import kotlin.math.roundToInt

enum class BubbleEdge {
    LEFT,
    RIGHT,
}

enum class BubbleSize(val dp: Int) {
    S(72),
    M(96),
    L(128),
    ;

    companion object {
        fun fromStored(value: String?): BubbleSize =
            entries.firstOrNull { it.name.equals(value, ignoreCase = true) } ?: M
    }
}

data class BubbleInsets(
    val left: Int = 0,
    val top: Int = 0,
    val right: Int = 0,
    val bottom: Int = 0,
)

data class BubbleScreen(
    val widthPx: Int,
    val heightPx: Int,
    val insets: BubbleInsets = BubbleInsets(),
)

data class BubbleAnchor(
    val edge: BubbleEdge,
    val yFraction: Float,
)

data class BubblePoint(
    val x: Int,
    val y: Int,
)

data class BubbleBounds(
    val minX: Int,
    val minY: Int,
    val maxX: Int,
    val maxY: Int,
)

object BubblePosition {
    const val DEFAULT_Y_FRACTION = 0.5f

    fun bounds(bubblePx: Int, screen: BubbleScreen): BubbleBounds {
        val bubble = bubblePx.coerceAtLeast(0)
        val width = screen.widthPx.coerceAtLeast(0)
        val height = screen.heightPx.coerceAtLeast(0)
        val left = screen.insets.left.coerceIn(0, width)
        val top = screen.insets.top.coerceIn(0, height)
        val right = screen.insets.right.coerceIn(0, width - left)
        val bottom = screen.insets.bottom.coerceIn(0, height - top)
        val (minX, maxX) = axis(width, left, right, bubble)
        val (minY, maxY) = axis(height, top, bottom, bubble)
        return BubbleBounds(minX, minY, maxX, maxY)
    }

    fun clamp(x: Int, y: Int, bubblePx: Int, screen: BubbleScreen): BubblePoint {
        val box = bounds(bubblePx, screen)
        return BubblePoint(
            x = x.coerceIn(box.minX, box.maxX),
            y = y.coerceIn(box.minY, box.maxY),
        )
    }

    fun snapToEdge(x: Int, y: Int, bubblePx: Int, screen: BubbleScreen): BubbleAnchor {
        val point = clamp(x, y, bubblePx, screen)
        val box = bounds(bubblePx, screen)
        val center = point.x + bubblePx.coerceAtLeast(0) / 2
        val edge = if (center < screen.widthPx.coerceAtLeast(0) / 2) BubbleEdge.LEFT else BubbleEdge.RIGHT
        val span = box.maxY - box.minY
        val fraction = if (span <= 0) {
            0f
        } else {
            (point.y - box.minY).toFloat() / span.toFloat()
        }
        return BubbleAnchor(edge, fraction.coerceIn(0f, 1f))
    }

    fun restore(anchor: BubbleAnchor, bubblePx: Int, screen: BubbleScreen): BubblePoint {
        val box = bounds(bubblePx, screen)
        val fraction = anchor.yFraction.coerceIn(0f, 1f)
        val y = box.minY + ((box.maxY - box.minY) * fraction).roundToInt()
        val x = if (anchor.edge == BubbleEdge.LEFT) box.minX else box.maxX
        return clamp(x, y, bubblePx, screen)
    }

    private fun axis(length: Int, startInset: Int, endInset: Int, bubble: Int): Pair<Int, Int> {
        val safeSpan = length - startInset - endInset
        return if (bubble <= safeSpan) {
            startInset to (length - endInset - bubble)
        } else if (bubble <= length) {
            0 to (length - bubble)
        } else {
            0 to 0
        }
    }
}
