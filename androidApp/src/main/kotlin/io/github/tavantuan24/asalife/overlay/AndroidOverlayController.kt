package io.github.tavantuan24.asalife.overlay

import android.content.Context
import android.content.Intent
import androidx.core.content.ContextCompat
import io.github.tavantuan24.asalife.domain.overlay.FloatingAsaEvent
import io.github.tavantuan24.asalife.domain.overlay.FloatingAsaPhase
import io.github.tavantuan24.asalife.domain.overlay.FloatingAsaState
import io.github.tavantuan24.asalife.platform.OverlayController
import io.github.tavantuan24.asalife.platform.OverlayPermissionMonitor
import io.github.tavantuan24.asalife.platform.OverlayResult
import kotlinx.coroutines.flow.Flow

class AndroidOverlayController(
    private val context: Context,
    private val hub: FloatingAsaHub,
    private val permissions: OverlayPermissionMonitor,
) : OverlayController {
    override fun isAvailable(): Boolean = true

    override fun state(): Flow<FloatingAsaState> = hub.state

    override suspend fun enable(): OverlayResult {
        if (!permissions.current().canDrawOverlays) {
            hub.reduce(FloatingAsaEvent.UserEnable)
            return OverlayResult.MissingConsent
        }
        val phase = hub.state.value.phase
        if (
            phase == FloatingAsaPhase.STARTING ||
            phase == FloatingAsaPhase.SHOWN ||
            phase == FloatingAsaPhase.HIDDEN
        ) {
            return OverlayResult.Success
        }
        if (phase == FloatingAsaPhase.OFF || phase == FloatingAsaPhase.REVOKED || phase == FloatingAsaPhase.FAILED) {
            hub.reduce(FloatingAsaEvent.UserEnable)
        }
        if (hub.state.value.phase == FloatingAsaPhase.NEEDS_CONSENT) {
            hub.reduce(FloatingAsaEvent.ConsentGranted)
        }
        return startService()
    }

    override suspend fun disable() {
        hub.reduce(FloatingAsaEvent.UserClose)
        context.stopService(Intent(context, FloatingAsaService::class.java))
    }

    private fun startService(): OverlayResult {
        val intent = Intent(context, FloatingAsaService::class.java).setAction(OverlayIntents.ACTION_START)
        return try {
            ContextCompat.startForegroundService(context, intent)
            OverlayResult.Success
        } catch (error: RuntimeException) {
            hub.reduce(FloatingAsaEvent.StartFailed(error.message ?: "start failed"))
            OverlayResult.Failure(error.message ?: "start failed")
        }
    }
}
