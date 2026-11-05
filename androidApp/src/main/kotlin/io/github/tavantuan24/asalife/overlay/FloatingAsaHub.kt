package io.github.tavantuan24.asalife.overlay

import android.util.Log
import io.github.tavantuan24.asalife.domain.overlay.FloatingAsaEvent
import io.github.tavantuan24.asalife.domain.overlay.FloatingAsaState
import io.github.tavantuan24.asalife.domain.overlay.FloatingAsaStateMachine
import io.github.tavantuan24.asalife.domain.overlay.FloatingAsaTransition
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class FloatingAsaHub {
    private val _state = MutableStateFlow(FloatingAsaState())
    val state: StateFlow<FloatingAsaState> = _state.asStateFlow()

    fun reduce(event: FloatingAsaEvent): FloatingAsaTransition {
        val transition = FloatingAsaStateMachine.reduce(_state.value, event) { message ->
            Log.i(TAG, message)
        }
        _state.value = transition.state
        return transition
    }

    fun reset() {
        _state.value = FloatingAsaState()
    }

    companion object {
        const val TAG = "FloatingAsa"
    }
}
