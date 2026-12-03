package io.github.tavantuan24.asalife.overlay

import android.content.Context
import android.content.Intent
import android.util.Log
import androidx.core.content.ContextCompat
import io.github.tavantuan24.asalife.domain.overlay.BubbleFreePosition
import io.github.tavantuan24.asalife.domain.overlay.FloatingAsaEvent
import io.github.tavantuan24.asalife.domain.overlay.FloatingAsaPhase
import io.github.tavantuan24.asalife.domain.overlay.FloatingAsaState
import io.github.tavantuan24.asalife.domain.repository.OverlayPreferencesRepository
import io.github.tavantuan24.asalife.domain.repository.ProfileRepository
import io.github.tavantuan24.asalife.platform.OverlayController
import io.github.tavantuan24.asalife.platform.OverlayPermissionMonitor
import io.github.tavantuan24.asalife.platform.OverlayResult
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

class AndroidOverlayController(
    private val context: Context,
    private val hub: FloatingAsaHub,
    private val permissions: OverlayPermissionMonitor,
    private val profiles: ProfileRepository,
    private val preferences: OverlayPreferencesRepository,
) : OverlayController {
    override fun isAvailable(): Boolean = true

    override fun state(): Flow<FloatingAsaState> = hub.state

    override suspend fun enable(): OverlayResult = hub.preferenceUpdates.withLock {
        enableLocked()
    }

    private fun enableLocked(): OverlayResult {
        if (!permissions.current().canDrawOverlays) return OverlayResult.MissingConsent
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

    internal suspend fun restore() = hub.preferenceUpdates.withLock {
        if (!hub.restoreAllowed || hub.state.value.phase != FloatingAsaPhase.OFF) return@withLock
        val id = profiles.initialize().id
        if (!preferences.read(id).enabled) return@withLock
        if (enableLocked() == OverlayResult.MissingConsent) {
            hub.reduce(FloatingAsaEvent.PermissionRevoked)
            preferences.setEnabled(id, false)
        } else if (hub.state.value.phase == FloatingAsaPhase.FAILED) {
            hub.restoreAllowed = false
            preferences.setEnabled(id, false)
        }
    }

    internal suspend fun serviceReady(userId: String, generation: Long): Boolean = hub.preferenceUpdates.withLock {
        if (hub.generation != generation || hub.state.value.phase != FloatingAsaPhase.STARTING) return@withLock false
        preferences.setEnabled(userId, true)
        hub.restoreAllowed = true
        hub.reduce(FloatingAsaEvent.ServiceStarted)
        true
    }

    internal suspend fun savePosition(userId: String, position: BubbleFreePosition) = withContext(NonCancellable) {
        hub.preferenceUpdates.withLock {
            preferences.setPosition(userId, position.xFraction, position.yFraction)
        }
    }

    override suspend fun disable() = stop(FloatingAsaEvent.UserClose)

    internal suspend fun stop(event: FloatingAsaEvent, generation: Long? = null): Unit = withContext(NonCancellable) {
        hub.preferenceUpdates.withLock {
            if (generation != null && hub.generation != generation) return@withLock
            hub.restoreAllowed = false
            hub.reduce(event)
            try {
                preferences.setEnabled(profiles.initialize().id, false)
            } catch (error: Exception) {
                Log.w(FloatingAsaHub.TAG, "Could not save overlay stop", error)
            } finally {
                context.stopService(Intent(context, FloatingAsaService::class.java))
            }
        }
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
