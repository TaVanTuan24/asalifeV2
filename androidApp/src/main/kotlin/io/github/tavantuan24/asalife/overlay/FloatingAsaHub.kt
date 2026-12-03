package io.github.tavantuan24.asalife.overlay

import android.util.Log
import io.github.tavantuan24.asalife.domain.overlay.FloatingAsaEvent
import io.github.tavantuan24.asalife.domain.overlay.FloatingAsaPhase
import io.github.tavantuan24.asalife.domain.overlay.FloatingAsaState
import io.github.tavantuan24.asalife.domain.overlay.FloatingAsaStateMachine
import io.github.tavantuan24.asalife.domain.overlay.FloatingAsaTransition
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex

class FloatingAsaHub {
    internal val preferenceUpdates = Mutex()
    internal var restoreAllowed = true
    internal var generation = 0L
        private set

    private val _state = MutableStateFlow(FloatingAsaState())
    val state: StateFlow<FloatingAsaState> = _state.asStateFlow()

    fun reduce(event: FloatingAsaEvent): FloatingAsaTransition {
        val transition = FloatingAsaStateMachine.reduce(_state.value, event) { message ->
            Log.i(TAG, message)
        }
        if (_state.value.phase != FloatingAsaPhase.STARTING && transition.state.phase == FloatingAsaPhase.STARTING) {
            generation += 1
        }
        _state.value = transition.state
        return transition
    }

    fun reset() {
        restoreAllowed = true
        generation += 1
        _state.value = FloatingAsaState()
    }

    companion object {
        const val TAG = "FloatingAsa"
    }
}
