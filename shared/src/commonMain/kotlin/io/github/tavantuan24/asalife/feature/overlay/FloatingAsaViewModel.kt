package io.github.tavantuan24.asalife.feature.overlay

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.tavantuan24.asalife.domain.overlay.BubbleSize
import io.github.tavantuan24.asalife.domain.overlay.FloatingAsaPhase
import io.github.tavantuan24.asalife.domain.repository.OverlayPreferencesRepository
import io.github.tavantuan24.asalife.domain.repository.ProfileRepository
import io.github.tavantuan24.asalife.platform.OverlayController
import io.github.tavantuan24.asalife.platform.OverlayPermissionMonitor
import io.github.tavantuan24.asalife.platform.OverlayPermissionResult
import io.github.tavantuan24.asalife.platform.OverlayResult
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class FloatingAsaUiState(
    val enabled: Boolean = false,
    val size: BubbleSize = BubbleSize.M,
    val missingPermission: Boolean = false,
    val revoked: Boolean = false,
    val notificationsBlocked: Boolean = false,
    val startFailed: Boolean = false,
    val awaitingConsent: Boolean = false,
    val starting: Boolean = false,
)

class FloatingAsaViewModel(
    private val profiles: ProfileRepository,
    private val preferences: OverlayPreferencesRepository,
    private val overlay: OverlayController,
    private val permissions: OverlayPermissionMonitor,
) : ViewModel() {
    private val _state = MutableStateFlow(FloatingAsaUiState())
    val state: StateFlow<FloatingAsaUiState> = _state.asStateFlow()
    private val consentRequests = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
    val openConsent: SharedFlow<Unit> = consentRequests.asSharedFlow()
    private var userId: String? = null
    private var askNotificationsOnStart = false

    init {
        viewModelScope.launch {
            val profile = runCatching { profiles.initialize() }.getOrNull() ?: return@launch
            userId = profile.id
            launch {
                preferences.observe(profile.id).collect { prefs ->
                    _state.update { it.copy(size = prefs.size) }
                }
            }
        }
        viewModelScope.launch {
            overlay.state().collect { session ->
                val enabled = session.phase == FloatingAsaPhase.SHOWN || session.phase == FloatingAsaPhase.HIDDEN
                val starting = session.phase == FloatingAsaPhase.STARTING
                val revoked = session.phase == FloatingAsaPhase.REVOKED
                val failed = session.phase == FloatingAsaPhase.FAILED
                _state.update {
                    it.copy(
                        enabled = enabled,
                        starting = starting,
                        revoked = revoked,
                        startFailed = failed,
                        awaitingConsent = it.awaitingConsent && !enabled && !starting && !revoked && !failed,
                        notificationsBlocked = enabled && !permissions.current().notificationsEnabled,
                    )
                }
                if (enabled && askNotificationsOnStart) {
                    askNotificationsOnStart = false
                    if (!permissions.current().notificationsEnabled) permissions.requestNotifications()
                }
            }
        }
    }

    fun onToggle(enabled: Boolean) {
        if (enabled && (_state.value.starting || _state.value.awaitingConsent || _state.value.enabled)) return
        viewModelScope.launch {
            if (enabled) {
                requestEnable()
            } else {
                askNotificationsOnStart = false
                overlay.disable()
            }
        }
    }

    fun onConsentResult(result: OverlayPermissionResult) {
        _state.update {
            it.copy(
                awaitingConsent = false,
                missingPermission = result == OverlayPermissionResult.DENIED,
                startFailed = result == OverlayPermissionResult.UNAVAILABLE,
            )
        }
        if (result == OverlayPermissionResult.GRANTED) viewModelScope.launch { requestEnable() }
    }

    fun onResume() {
        _state.update {
            it.copy(
                awaitingConsent = false,
                notificationsBlocked = it.enabled && !permissions.current().notificationsEnabled,
            )
        }
    }

    fun setSize(size: BubbleSize) {
        viewModelScope.launch {
            val id = userId ?: return@launch
            preferences.setSize(id, size)
        }
    }

    private suspend fun requestEnable() {
        if (!permissions.current().canDrawOverlays) {
            showConsent()
            return
        }
        askNotificationsOnStart = true
        _state.update { it.copy(starting = true, missingPermission = false, revoked = false, startFailed = false) }
        when (overlay.enable()) {
            OverlayResult.MissingConsent -> {
                askNotificationsOnStart = false
                showConsent()
            }
            is OverlayResult.Failure, is OverlayResult.Unsupported -> {
                askNotificationsOnStart = false
                _state.update { it.copy(starting = false, startFailed = true) }
            }
            OverlayResult.Success -> Unit
        }
    }

    private fun showConsent() {
        _state.update {
            it.copy(starting = false, awaitingConsent = true, missingPermission = false, revoked = false, startFailed = false)
        }
        consentRequests.tryEmit(Unit)
    }
}

class FloatingAsaConsentViewModel(private val permissions: OverlayPermissionMonitor) : ViewModel() {
    private val _result = MutableStateFlow<OverlayPermissionResult?>(null)
    val result: StateFlow<OverlayPermissionResult?> = _result.asStateFlow()
    private var requesting = false

    fun requestPermission() {
        if (requesting || _result.value != null) return
        requesting = true
        viewModelScope.launch { _result.value = permissions.requestOverlayPermission() }
    }
}
