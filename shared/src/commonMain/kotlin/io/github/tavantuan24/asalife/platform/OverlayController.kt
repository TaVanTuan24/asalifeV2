package io.github.tavantuan24.asalife.platform

import io.github.tavantuan24.asalife.domain.overlay.FloatingAsaState
import kotlinx.coroutines.flow.Flow

interface OverlayController {
    fun isAvailable(): Boolean

    suspend fun enable(): OverlayResult

    suspend fun disable()

    fun state(): Flow<FloatingAsaState>
}
