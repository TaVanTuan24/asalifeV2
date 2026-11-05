package io.github.tavantuan24.asalife.overlay

import io.github.tavantuan24.asalife.domain.overlay.FloatingAsaEvent
import io.github.tavantuan24.asalife.domain.overlay.FloatingAsaStateMachine

/**
 * Process foreground hides the bubble without stopping the service.
 * A manual hide stays hidden until the user opens the app or chooses “Hiện lại”.
 */
class FloatingAsaForegroundController(
    private val hub: FloatingAsaHub,
) {
    fun onProcessStart() {
        hub.reduce(FloatingAsaEvent.AppForeground)
    }

    fun onProcessStop() {
        hub.reduce(FloatingAsaEvent.AppBackground)
    }

    fun onUserHide() {
        hub.reduce(FloatingAsaEvent.UserHide)
    }

    fun onUserShow() {
        hub.reduce(FloatingAsaEvent.UserShow)
    }

    fun shouldAttach(permitted: Boolean): Boolean =
        permitted && FloatingAsaStateMachine.shouldShowBubble(hub.state.value)
}
