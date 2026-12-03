package io.github.tavantuan24.asalife.data.repository

import io.github.tavantuan24.asalife.data.local.AsaLifeDatabase
import io.github.tavantuan24.asalife.data.local.entity.OverlayPreferenceRow
import io.github.tavantuan24.asalife.domain.overlay.BubbleEdge
import io.github.tavantuan24.asalife.domain.overlay.BubblePosition
import io.github.tavantuan24.asalife.domain.overlay.BubbleSize
import io.github.tavantuan24.asalife.domain.repository.OverlayPreferences
import io.github.tavantuan24.asalife.domain.repository.OverlayPreferencesRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class RoomOverlayPreferencesRepository(
    private val database: AsaLifeDatabase,
) : OverlayPreferencesRepository {
    override fun observe(userId: String): Flow<OverlayPreferences> =
        database.settingsDao().observeOverlay(userId).map { it.toPreferences() }

    override suspend fun read(userId: String): OverlayPreferences =
        database.settingsDao().overlay(userId).toPreferences()

    override suspend fun setEnabled(userId: String, enabled: Boolean) {
        database.settingsDao().setFloatingAsaEnabled(userId, enabled)
    }

    override suspend fun setSize(userId: String, size: BubbleSize) {
        database.settingsDao().setBubbleSize(userId, size.name)
    }

    override suspend fun setPosition(userId: String, xFraction: Float, yFraction: Float) {
        database.settingsDao().setBubblePosition(
            userId,
            xFraction.coerceIn(0f, 1f).toDouble(),
            yFraction.coerceIn(0f, 1f).toDouble(),
        )
    }
}

private fun OverlayPreferenceRow?.toPreferences(): OverlayPreferences {
    if (this == null) return OverlayPreferences()
    val edge = BubbleEdge.entries.firstOrNull { it.name.equals(bubbleEdge, ignoreCase = true) } ?: BubbleEdge.RIGHT
    return OverlayPreferences(
        enabled = floatingAsaEnabled,
        size = BubbleSize.fromStored(bubbleSize),
        edge = edge,
        yFraction = bubbleYFraction.toFloat().coerceIn(0f, 1f).takeUnless { it.isNaN() }
            ?: BubblePosition.DEFAULT_Y_FRACTION,
        xFraction = bubbleXFraction.toFloat().let { stored ->
            if (stored < 0f || stored.isNaN()) BubblePosition.legacyXFraction(edge) else stored.coerceIn(0f, 1f)
        },
    )
}
