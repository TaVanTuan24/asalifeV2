package io.github.tavantuan24.asalife.overlay

import android.app.Activity
import io.github.tavantuan24.asalife.AsaLifeApplication
import io.github.tavantuan24.asalife.domain.overlay.FloatingAsaEvent
import io.github.tavantuan24.asalife.domain.overlay.FloatingAsaPhase

object FloatingAsaStartup {
    suspend fun sync(activity: Activity) {
        val app = activity.application as? AsaLifeApplication ?: return
        val container = app.realContainerOrNull() ?: return
        val profile = runCatching { container.profileRepository.initialize() }.getOrNull() ?: return
        val prefs = container.overlayPreferences.read(profile.id)
        val permitted = container.overlayPermissions.current().canDrawOverlays
        val hub = app.floatingAsaHub
        if (prefs.enabled && !permitted) {
            hub.reduce(FloatingAsaEvent.PermissionRevoked)
            container.overlayPreferences.setEnabled(profile.id, false)
            return
        }
        hub.reduce(FloatingAsaEvent.UserShow)
        hub.reduce(FloatingAsaEvent.AppForeground)
        val phase = hub.state.value.phase
        val waitingForReturn = phase == FloatingAsaPhase.NEEDS_CONSENT && permitted
        val shouldStart = prefs.enabled && permitted && phase == FloatingAsaPhase.OFF
        // enable() starts the service at most once while it is already starting or visible.
        if (waitingForReturn) {
            container.overlayPreferences.setEnabled(profile.id, true)
            container.overlayController.enable()
        } else if (shouldStart) {
            container.overlayController.enable()
        }
    }
}
