package io.github.tavantuan24.asalife.feature.onboarding

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.tavantuan24.asalife.domain.model.ProfileCompleteness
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
            val profile = runCatching { profiles.initialize() }.getOrNull()
            val open = profile != null && !ProfileCompleteness.isIncomplete(profile)
            _destination.value = if (open) StartDestination.Home else StartDestination.Onboarding
        }
    }
}
