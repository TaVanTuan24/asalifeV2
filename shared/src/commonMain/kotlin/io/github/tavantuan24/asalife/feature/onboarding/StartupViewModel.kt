package io.github.tavantuan24.asalife.feature.onboarding

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.tavantuan24.asalife.domain.repository.ProfileRepository
import io.github.tavantuan24.asalife.domain.repository.SettingsRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

enum class StartDestination {
    Loading,
    Onboarding,
    Home,
}

class StartupViewModel(
    private val profiles: ProfileRepository,
    private val settings: SettingsRepository?,
) : ViewModel() {
    private val _destination = MutableStateFlow(StartDestination.Loading)
    val destination: StateFlow<StartDestination> = _destination.asStateFlow()

    init {
        viewModelScope.launch {
            if (settings == null) {
                _destination.value = StartDestination.Home
                return@launch
            }
            val profile = runCatching { profiles.initialize() }.getOrNull()
            if (profile == null) {
                _destination.value = StartDestination.Home
                return@launch
            }
            val complete = runCatching { settings.onboardingComplete(profile.id) }.getOrDefault(true)
            _destination.value = if (complete) StartDestination.Home else StartDestination.Onboarding
        }
    }
}
