package io.github.tavantuan24.asalife.domain.repository

import io.github.tavantuan24.asalife.domain.overlay.BubbleEdge
import io.github.tavantuan24.asalife.domain.overlay.BubblePosition
import io.github.tavantuan24.asalife.domain.overlay.BubbleSize
import kotlinx.coroutines.flow.Flow

data class OverlayPreferences(
    val enabled: Boolean = false,
    val size: BubbleSize = BubbleSize.M,
    val edge: BubbleEdge = BubbleEdge.RIGHT,
    val yFraction: Float = BubblePosition.DEFAULT_Y_FRACTION,
    val xFraction: Float = BubblePosition.legacyXFraction(BubbleEdge.RIGHT),
)

interface OverlayPreferencesRepository {
    fun observe(userId: String): Flow<OverlayPreferences>

    suspend fun read(userId: String): OverlayPreferences

    suspend fun setEnabled(userId: String, enabled: Boolean)

    suspend fun setSize(userId: String, size: BubbleSize)
    suspend fun setPosition(userId: String, xFraction: Float, yFraction: Float)
}
