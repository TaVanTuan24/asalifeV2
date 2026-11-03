package io.github.tavantuan24.asalife.feature.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.tavantuan24.asalife.domain.repository.ProfileRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class HomeViewModel(
    private val repository: ProfileRepository,
) : ViewModel() {
    private val _state = MutableStateFlow<HomeUiState>(HomeUiState.Loading)
    val state: StateFlow<HomeUiState> = _state.asStateFlow()
    private var job: Job? = null

    init {
        begin()
    }

    fun retry() {
        if (_state.value is HomeUiState.Loading || _state.value is HomeUiState.Content) {
            return
        }
        begin()
    }

    private fun begin() {
        job?.cancel()
        _state.value = HomeUiState.Loading
        job = viewModelScope.launch {
            try {
                repository.initialize()
                repository.observeHome().collect { snapshot ->
                    _state.value = if (snapshot == null) {
                        HomeUiState.Empty
                    } else {
                        HomeUiState.Content(
                            profile = snapshot.profile,
                            coinBalance = snapshot.coinBalance,
                            equippedOutfitId = snapshot.equippedOutfitId,
                            equippedOutfitName = snapshot.equippedOutfitName,
                            equippedOutfitAssetKey = snapshot.equippedOutfitAssetKey,
                            equippedAccessoryId = snapshot.equippedAccessoryId,
                            equippedAccessoryName = snapshot.equippedAccessoryName,
                            equippedAccessoryAssetKey = snapshot.equippedAccessoryAssetKey,
                        )
                    }
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Throwable) {
                _state.value = HomeUiState.Error
            }
        }
    }
}
