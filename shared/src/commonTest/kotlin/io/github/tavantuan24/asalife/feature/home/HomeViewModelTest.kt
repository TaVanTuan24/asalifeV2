package io.github.tavantuan24.asalife.feature.home

import androidx.lifecycle.viewModelScope
import io.github.tavantuan24.asalife.domain.model.HomeSnapshot
import io.github.tavantuan24.asalife.domain.model.UserProfile
import io.github.tavantuan24.asalife.domain.repository.ProfileRepository
import io.github.tavantuan24.asalife.domain.time.TimeEnvironment
import io.github.tavantuan24.asalife.domain.time.TimeZoneProvider
import io.github.tavantuan24.asalife.feature.home.AsaInteractionController
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlin.time.Clock
import kotlin.time.Instant
import kotlinx.datetime.TimeZone

@OptIn(ExperimentalCoroutinesApi::class)
class HomeViewModelTest {
    @Test
    fun loading_thenShowsRepositoryProfileAndBalance() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        try {
            val home = MutableStateFlow<HomeSnapshot?>(snapshot(41L))
            val ready = CompletableDeferred<Unit>()
            var calls = 0
            var inFlight = 0
            var maxInFlight = 0
            val repository = object : ProfileRepository {
                override suspend fun initialize(): UserProfile {
                    calls += 1
                    inFlight += 1
                    maxInFlight = maxOf(maxInFlight, inFlight)
                    try {
                        ready.await()
                        return profile
                    } finally {
                        inFlight -= 1
                    }
                }

                override fun observeHome(): Flow<HomeSnapshot?> = home
            }
            val viewModel = homeModel(repository)
            runCurrent()
            assertEquals(HomeUiState.Loading, viewModel.state.value)
            assertEquals(1, calls)
            viewModel.retry()
            runCurrent()
            assertEquals(1, calls)
            assertEquals(1, maxInFlight)
            ready.complete(Unit)
            advanceUntilIdle()
            assertEquals(41L, (viewModel.state.value as HomeUiState.Content).coinBalance)
            home.value = snapshot(73L)
            advanceUntilIdle()
            val content = viewModel.state.value as HomeUiState.Content
            assertEquals("Bạn", content.profile.displayName)
            assertEquals(73L, content.coinBalance)
        } finally {
            Dispatchers.resetMain()
        }
    }

    @Test
    fun initializationFailure_thenRetryRecovers() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        try {
            var fail = true
            var calls = 0
            val home = MutableStateFlow<HomeSnapshot?>(snapshot(41L))
            val repository = object : ProfileRepository {
                override suspend fun initialize(): UserProfile {
                    calls += 1
                    if (fail) error("database unavailable")
                    return profile
                }

                override fun observeHome(): Flow<HomeSnapshot?> = home
            }
            val viewModel = homeModel(repository)
            advanceUntilIdle()
            assertEquals(HomeUiState.Error, viewModel.state.value)
            assertEquals(1, calls)
            fail = false
            viewModel.retry()
            assertEquals(HomeUiState.Loading, viewModel.state.value)
            viewModel.retry()
            advanceUntilIdle()
            assertEquals(2, calls)
            assertEquals(41L, (viewModel.state.value as HomeUiState.Content).coinBalance)
        } finally {
            Dispatchers.resetMain()
        }
    }

    @Test
    fun missingProfile_showsEmptyAndCancellationIsNotAnError() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        try {
            val emptyRepository = object : ProfileRepository {
                override suspend fun initialize(): UserProfile = profile
                override fun observeHome(): Flow<HomeSnapshot?> = flowOf(null)
            }
            val emptyModel = homeModel(emptyRepository)
            advanceUntilIdle()
            assertEquals(HomeUiState.Empty, emptyModel.state.value)
            emptyModel.viewModelScope.cancel()
            advanceUntilIdle()
            assertEquals(HomeUiState.Empty, emptyModel.state.value)
            assertFalse(emptyModel.state.value is HomeUiState.Error)

            val started = CompletableDeferred<Unit>()
            val hanging = object : ProfileRepository {
                override suspend fun initialize(): UserProfile {
                    started.complete(Unit)
                    suspendCancellableCoroutine<Nothing> { }
                }

                override fun observeHome(): Flow<HomeSnapshot?> = emptyFlow()
            }
            val loadingModel = homeModel(hanging)
            advanceUntilIdle()
            assertTrue(started.isCompleted)
            assertEquals(HomeUiState.Loading, loadingModel.state.value)
            loadingModel.viewModelScope.cancel()
            advanceUntilIdle()
            assertFalse(loadingModel.state.value is HomeUiState.Error)
        } finally {
            Dispatchers.resetMain()
        }
    }

    @kotlinx.coroutines.ExperimentalCoroutinesApi
    @Test
    fun equipmentEmission_updatesOutfitWithoutReinitializing() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        try {
            var calls = 0
            val home = MutableStateFlow(snapshot(50L))
            val repository = object : ProfileRepository {
                override suspend fun initialize(): UserProfile { calls += 1; return profile }
                override fun observeHome() = home
            }
            val viewModel = homeModel(repository)
            advanceUntilIdle()
            assertEquals(1, calls)
            home.value = snapshot(50L).copy(
                equippedOutfitName = "Váy hoa anh đào",
                equippedOutfitAssetKey = "outfit.sakura.v1",
            )
            advanceUntilIdle()
            assertEquals(1, calls)
            val content = viewModel.state.value as HomeUiState.Content
            assertEquals(50L, content.coinBalance)
            assertEquals("outfit.sakura.v1", content.equippedOutfitAssetKey)
            assertEquals("Váy hoa anh đào", content.equippedOutfitName)
        } finally {
            Dispatchers.resetMain()
        }
    }

    private val profile = UserProfile("profile-1", "Bạn", "UNSET", 10L)

    private fun snapshot(balance: Long) = HomeSnapshot(profile, balance)

    private fun homeModel(repository: ProfileRepository) = HomeViewModel(
        repository,
        AsaInteractionController(
            TimeEnvironment(
                object : Clock {
                    override fun now(): Instant = Instant.parse("2026-11-03T12:00:00Z")
                },
                TimeZoneProvider { TimeZone.UTC },
            ),
        ),
        emptyFlow(),
    )
}
