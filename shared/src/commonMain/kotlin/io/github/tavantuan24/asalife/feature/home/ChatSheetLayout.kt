package io.github.tavantuan24.asalife.feature.home

import androidx.compose.foundation.layout.size
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import io.github.tavantuan24.asalife.art.AsaSpriteRegistry
import io.github.tavantuan24.asalife.art.spriteScale

/**
 * Where Asa's chin sits in her drawing, which is fitted (aspect kept, centred) into the chat stage.
 * Faded lines start below it, so they may cross her body but never her face.
 */
data class ChatAsaFigure(
    val heightPerWidth: Float,
    val chinFraction: Float,
    /** Drawn by AsaCharacter: pixel-art scale (spriteScale) and feet on the stage's bottom edge. */
    val pixelSprite: Boolean = false,
) {
    /** The chin's distance from the top of a [width] x [height] stage, in the same units. */
    fun chinY(width: Float, height: Float): Float {
        if (pixelSprite) {
            val bodyFrame = AsaSpriteRegistry.BODY_HEIGHT.toFloat()
            val body = bodyFrame * spriteScale(width, height, AsaSpriteRegistry.FRAME_WIDTH.toFloat(), bodyFrame)
            return height - (1f - chinFraction) * body
        }
        val drawn = minOf(height, width * heightPerWidth)
        return (height - drawn) / 2f + chinFraction * drawn
    }

    /** The width the figure is drawn at when fitted into [r]. */
    private fun drawnWidth(r: Rect): Float = minOf(r.width, r.height / heightPerWidth)

    /**
     * Scale (about [view]'s centre) and shift that move the figure fitted in [view] to where it
     * would be fitted in [area]. Home moves its Live2D stage this way: resizing the GL surface
     * blanks Asa for seconds and leaves render artefacts.
     */
    fun moveInto(view: Rect, area: Rect): ChatFigureMove {
        if (view.width <= 0f || view.height <= 0f || area.width <= 0f || area.height <= 0f) return ChatFigureMove.None
        return ChatFigureMove(
            scale = drawnWidth(area) / drawnWidth(view),
            dx = area.center.x - view.center.x,
            dy = area.center.y - view.center.y,
        )
    }

    companion object {
        /** asa.moc3 canvas is 864x1152 for every outfit; her chin is at 16% of it (measured on Pixel 7a). */
        val Live2D = ChatAsaFigure(1152f / 864f, 0.16f)

        /** 384px chibi body frame; the big head puts the chin near 40% of it. */
        val Sprite = ChatAsaFigure(1f, 0.40f, pixelSprite = true)
    }
}
data class ChatFigureMove(val scale: Float, val dx: Float, val dy: Float) {
    companion object {
        val None = ChatFigureMove(1f, 0f, 0f)
    }
}
/** The tallest chat stage seen so far; a new width or top (rotation, cutout) starts over. */
internal fun tallestStage(previous: Rect?, current: Rect): Rect =
    if (previous == null || !sameColumn(previous, current) || current.height > previous.height) current else previous
/**
 * The area Home fits Asa into. It stays the tallest stage seen while chatting, so the keyboard or a
 * taller dialog box covers her legs instead of shrinking her up to the ceiling. When her chin would
 * sit less than [faceRoom] above the current stage's bottom, she moves up at the same size.
 */
internal fun chatAsaArea(tallest: Rect, current: Rect, figure: ChatAsaFigure, faceRoom: Float): Rect {
    if (!sameColumn(tallest, current) || tallest.height < current.height) return current
    val chin = tallest.top + figure.chinY(tallest.width, tallest.height)
    return tallest.translate(0f, minOf(0f, current.bottom - faceRoom - chin))
}
private fun sameColumn(a: Rect, b: Rect): Boolean =
    abs(a.left - b.left) < 1f && abs(a.right - b.right) < 1f && abs(a.top - b.top) < 1f
/**
 * The dialog box's height cap: what the sheet has left after the top bar, the composer and a sliver
 * of stage, so a card never pushes the field off screen. A card may use more than a plain line.
 */
internal fun storyBoxMax(room: Dp, hasCard: Boolean): Dp =
    (room - STORY_BOX_RESERVED).coerceIn(STORY_BOX_FLOOR, if (hasCard) STORY_BOX_CARD_MAX else STORY_BOX_LINE_MAX)
/** Top bar (64), composer band (80), the box's outer margins (32) and a 48dp sliver of stage. */
private val STORY_BOX_RESERVED = 224.dp
private val STORY_BOX_FLOOR = 120.dp
private val STORY_BOX_LINE_MAX = 220.dp
private val STORY_BOX_CARD_MAX = 320.dp
