package io.github.tavantuan24.asalife.feature.overlay

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.tavantuan24.asalife.domain.overlay.BubbleSize
import io.github.tavantuan24.asalife.domain.overlay.FloatingAsaBanner
import io.github.tavantuan24.asalife.domain.overlay.FloatingAsaPhase
import io.github.tavantuan24.asalife.domain.repository.OverlayPreferencesRepository
import io.github.tavantuan24.asalife.domain.repository.ProfileRepository
import io.github.tavantuan24.asalife.platform.OverlayController
import io.github.tavantuan24.asalife.platform.OverlayPermissionMonitor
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
    private var askedNotifications = false

    init {
        viewModelScope.launch {
            val profile = runCatching { profiles.initialize() }.getOrNull() ?: return@launch
            userId = profile.id
            launch {
                preferences.observe(profile.id).collect { prefs ->
                    _state.update { current ->
                        current.copy(
                            size = prefs.size,
                            enabled = prefs.enabled && current.revoked.not() && current.startFailed.not(),
                        )
                    }
                }
            }
            launch {
                overlay.state().collect { session ->
                    when {
                        session.phase == FloatingAsaPhase.REVOKED || session.banner == FloatingAsaBanner.REVOKED -> {
                            preferences.setEnabled(profile.id, false)
                            _state.update {
                                it.copy(enabled = false, revoked = true, awaitingConsent = false, missingPermission = false)
                            }
                        }
                        session.phase == FloatingAsaPhase.FAILED || session.banner == FloatingAsaBanner.START_FAILED -> {
                            preferences.setEnabled(profile.id, false)
                            _state.update { it.copy(enabled = false, startFailed = true, awaitingConsent = false) }
                        }
                        session.banner == FloatingAsaBanner.MISSING_PERMISSION && session.phase == FloatingAsaPhase.OFF -> {
                            _state.update { it.copy(enabled = false, missingPermission = true, awaitingConsent = false) }
                        }
                        session.phase == FloatingAsaPhase.SHOWN ||
                            session.phase == FloatingAsaPhase.HIDDEN ||
                            session.phase == FloatingAsaPhase.STARTING -> {
                            maybeAskForNotifications()
                            _state.update {
                                it.copy(
                                    enabled = true,
                                    revoked = false,
                                    startFailed = false,
                                    missingPermission = false,
                                    awaitingConsent = false,
                                    notificationsBlocked = permissions.current().notificationsEnabled.not(),
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    fun onToggle(enabled: Boolean) {
        if (!enabled) {
            viewModelScope.launch {
                overlay.disable()
                userId?.let { preferences.setEnabled(it, false) }
                askedNotifications = false
                _state.update {
                    it.copy(enabled = false, awaitingConsent = false, startFailed = false, notificationsBlocked = false)
                }
            }
            return
        }
        askedNotifications = false
        viewModelScope.launch { requestEnable() }
    }

    fun onConsentLater() {
        viewModelScope.launch {
            _state.update { it.copy(enabled = false, awaitingConsent = false, missingPermission = true) }
        }
    }

    fun onResume() {
        viewModelScope.launch {
            val snapshot = permissions.current()
            val waiting = _state.value.awaitingConsent
            val turnedOn = _state.value.enabled
            if (snapshot.canDrawOverlays && waiting) {
                grant()
                return@launch
            }
            if (!snapshot.canDrawOverlays && (waiting || turnedOn)) {
                userId?.let { preferences.setEnabled(it, false) }
                if (turnedOn) overlay.disable()
                _state.update {
                    it.copy(
                        enabled = false,
                        awaitingConsent = false,
                        missingPermission = waiting || it.missingPermission,
                        revoked = turnedOn || it.revoked,
                    )
                }
                return@launch
            }
            if (turnedOn) maybeAskForNotifications()
            _state.update { it.copy(notificationsBlocked = it.enabled && snapshot.notificationsEnabled.not()) }
        }
    }

    fun setSize(size: BubbleSize) {
        viewModelScope.launch {
            val id = userId ?: return@launch
            val current = preferences.read(id)
            preferences.setPlacement(id, size, current.xFraction, current.yFraction)
            _state.update { it.copy(size = size) }
        }
    }

    private suspend fun requestEnable() {
        if (!permissions.current().canDrawOverlays) {
            overlay.enable()
            _state.update {
                it.copy(enabled = false, awaitingConsent = true, missingPermission = false, revoked = false, startFailed = false)
            }
            consentRequests.tryEmit(Unit)
            return
        }
        grant()
    }

    private suspend fun grant() {
        val id = userId ?: return
        preferences.setEnabled(id, true)
        when (val result = overlay.enable()) {
            OverlayResult.MissingConsent -> {
                preferences.setEnabled(id, false)
                _state.update { it.copy(enabled = false, awaitingConsent = true) }
                consentRequests.tryEmit(Unit)
            }
            is OverlayResult.Failure, is OverlayResult.Unsupported -> {
                preferences.setEnabled(id, false)
                _state.update { it.copy(enabled = false, startFailed = true, awaitingConsent = false) }
            }
            OverlayResult.Success -> {
                maybeAskForNotifications()
                _state.update {
                    it.copy(
                        enabled = true,
                        awaitingConsent = false,
                        missingPermission = false,
                        revoked = false,
                        startFailed = false,
                        notificationsBlocked = permissions.current().notificationsEnabled.not(),
                    )
                }
            }
        }
    }

    private fun maybeAskForNotifications() {
        if (askedNotifications) return
        if (permissions.current().notificationsEnabled) return
        askedNotifications = true
        permissions.requestNotifications()
    }
}
