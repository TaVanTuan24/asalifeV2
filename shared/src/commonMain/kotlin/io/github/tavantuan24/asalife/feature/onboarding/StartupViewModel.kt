package io.github.tavantuan24.asalife.feature.onboarding

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.tavantuan24.asalife.domain.repository.ProfileRepository
import io.github.tavantuan24.asalife.domain.repository.SettingsRepository
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

enum class StartDestination {
    Loading,
    Onboarding,
    Home,
    Error,
}

class StartupViewModel(
    private val profiles: ProfileRepository,
    private val settings: SettingsRepository?,
) : ViewModel() {
    private val _destination = MutableStateFlow(StartDestination.Loading)
    val destination: StateFlow<StartDestination> = _destination.asStateFlow()
    private var loadJob: Job? = null

    init {
        launchLoad()
    }

    fun retry() {
        if (loadJob?.isActive == true) return
        _destination.value = StartDestination.Loading
        launchLoad()
    }

    private fun launchLoad() {
        if (loadJob?.isActive == true) return
        loadJob = viewModelScope.launch {
            try {
                val profile = profiles.initialize()
                val complete = settings?.onboardingComplete(profile.id) ?: true
                _destination.value = if (complete) StartDestination.Home else StartDestination.Onboarding
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Throwable) {
                _destination.value = StartDestination.Error
            }
        }
    }
}
