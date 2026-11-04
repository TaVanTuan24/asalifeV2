package io.github.tavantuan24.asalife.art

import io.github.tavantuan24.asalife.domain.model.RoomSlot

enum class RoomScaleMode {
    FIT,
    CROP,
}

data class RoomPoint(val x: Float, val y: Float)

data class DecorPlacement(
    val slot: RoomSlot,
    val centerX: Float,
    val bottomY: Float,
    val width: Float,
)

object RoomLayout {
    const val CANVAS_WIDTH = 941f
    const val CANVAS_HEIGHT = 1672f

    fun scale(viewWidth: Float, viewHeight: Float, mode: RoomScaleMode): Float {
        if (viewWidth <= 0f || viewHeight <= 0f) return 1f
        val sx = viewWidth / CANVAS_WIDTH
        val sy = viewHeight / CANVAS_HEIGHT
        return if (mode == RoomScaleMode.CROP) maxOf(sx, sy) else minOf(sx, sy)
    }

    fun mapPoint(
        canvasX: Float,
        canvasY: Float,
        viewWidth: Float,
        viewHeight: Float,
        mode: RoomScaleMode,
    ): RoomPoint {
        val scale = scale(viewWidth, viewHeight, mode)
        val drawnW = CANVAS_WIDTH * scale
        val drawnH = CANVAS_HEIGHT * scale
        val left = (viewWidth - drawnW) / 2f
        val top = (viewHeight - drawnH) / 2f
        return RoomPoint(left + canvasX * scale, top + canvasY * scale)
    }

    fun place(
        slot: RoomSlot,
        viewWidth: Float,
        viewHeight: Float,
        mode: RoomScaleMode,
    ): DecorPlacement {
        val anchor = mapPoint(slot.canvasX, slot.canvasY, viewWidth, viewHeight, mode)
        return DecorPlacement(
            slot = slot,
            centerX = anchor.x,
            bottomY = anchor.y,
            width = slot.widthPx * scale(viewWidth, viewHeight, mode),
        )
    }

    fun drawOrder(slots: Iterable<RoomSlot>): List<RoomSlot> =
        slots.sortedWith(compareBy({ it.canvasY }, { it.canvasX }))
}
