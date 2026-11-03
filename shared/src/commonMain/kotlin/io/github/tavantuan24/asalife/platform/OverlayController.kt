package io.github.tavantuan24.asalife.platform

interface OverlayController {
    fun isAvailable(): Boolean

    suspend fun enable(): OverlayResult

    suspend fun disable()
}
