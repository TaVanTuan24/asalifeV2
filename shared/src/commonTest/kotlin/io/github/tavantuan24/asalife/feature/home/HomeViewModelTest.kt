package io.github.tavantuan24.asalife.feature.home

import androidx.lifecycle.viewModelScope
import io.github.tavantuan24.asalife.domain.model.HomeSnapshot
import io.github.tavantuan24.asalife.domain.model.UserProfile
import io.github.tavantuan24.asalife.domain.repository.ProfileRepository
import io.github.tavantuan24.asalife.domain.repository.SettingsRepository
import io.github.tavantuan24.asalife.platform.CharacterRenderMode
import io.github.tavantuan24.asalife.domain.time.TimeEnvironment
import io.github.tavantuan24.asalife.domain.time.TimeZoneProvider
import io.github.tavantuan24.asalife.feature.home.AsaInteractionController
import io.github.tavantuan24.asalife.art.AsaReactionPhase
import io.github.tavantuan24.asalife.art.AsaExpression
import kotlin.test.assertNull
import kotlinx.coroutines.launch
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlin.time.Clock
import kotlin.time.Instant
import kotlinx.datetime.TimeZone
import io.github.tavantuan24.asalife.domain.model.EquippedDecoration
import io.github.tavantuan24.asalife.domain.model.RoomSlot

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
                equippedOutfitName = "Bộ đồ ngủ",
                equippedOutfitAssetKey = "outfit.pajama.v1",
            )
            advanceUntilIdle()
            assertEquals(1, calls)
            val content = viewModel.state.value as HomeUiState.Content
            assertEquals(50L, content.coinBalance)
            assertEquals("outfit.pajama.v1", content.equippedOutfitAssetKey)
            assertEquals("Bộ đồ ngủ", content.equippedOutfitName)
        } finally {
            Dispatchers.resetMain()
        }
    }

    @Test
    fun live2dTap_reactsWithoutABubble_whileTheSpriteTapStillTalks() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        try {
            val repository = object : ProfileRepository {
                override suspend fun initialize(): UserProfile = profile
                override fun observeHome(): Flow<HomeSnapshot?> = MutableStateFlow(snapshot(50L))
            }
            val viewModel = homeModel(repository)
            viewModel.onResume()
            runCurrent()
            viewModel.onTapAsaLive2d()
            val tapped = viewModel.character.value
            assertEquals(AsaReactionPhase.TAP_HAPPY, tapped.animation.phase)
            assertNull(tapped.bubbleLine)
            viewModel.onPause()
            viewModel.viewModelScope.cancel()

            val sprite = homeModel(repository)
            sprite.onResume()
            runCurrent()
            sprite.onTapAsa()
            assertEquals(DialogueLineId.TAP_1, sprite.character.value.bubbleLine)
            sprite.onPause()
            sprite.viewModelScope.cancel()
        } finally {
            Dispatchers.resetMain()
        }
    }

    @Test
    fun roomEmission_preservesCurrentBubbleAndDoesNotPlayHistoricalReactions() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        try {
            val home = MutableStateFlow(snapshot(50L))
            val repository = object : ProfileRepository {
                override suspend fun initialize(): UserProfile = profile
                override fun observeHome(): Flow<HomeSnapshot?> = home
            }
            val viewModel = homeModel(repository)
            viewModel.onResume()
            runCurrent()
            viewModel.onTapAsa()
            val tapped = viewModel.character.value
            assertEquals(AsaReactionPhase.TAP_HAPPY, tapped.animation.phase)
            assertEquals(DialogueLineId.TAP_1, tapped.bubbleLine)
            home.value = snapshot(80L).copy(
                equippedOutfitName = "Bộ đồ ngủ",
                equippedOutfitAssetKey = "outfit.pajama.v1",
                equippedDecorations = listOf(EquippedDecoration(RoomSlot.VASE, "decor_vase", "Bình hoa anh đào", "decor.vase.v1")),
            )
            runCurrent()
            val after = viewModel.character.value
            assertEquals(tapped.bubbleLine, after.bubbleLine)
            assertEquals(tapped.animation.phase, after.animation.phase)
            assertEquals(tapped.animation.expression, after.animation.expression)
            val content = viewModel.state.value as HomeUiState.Content
            assertEquals(80L, content.coinBalance)
            assertEquals("decor.vase.v1", content.equippedDecorations.single().assetKey)
            viewModel.onPause()

            val historical = MutableStateFlow(
                snapshot(150L).copy(
                    equippedOutfitAssetKey = "outfit.pajama.v1",
                    equippedDecorations = listOf(EquippedDecoration(RoomSlot.VASE, "decor_vase", "Bình hoa anh đào", "decor.vase.v1")),
                ),
            )
            val historicalRepository = object : ProfileRepository {
                override suspend fun initialize(): UserProfile = profile
                override fun observeHome(): Flow<HomeSnapshot?> = historical
            }
            val fresh = homeModel(historicalRepository)
            fresh.onResume()
            runCurrent()
            assertNull(fresh.character.value.bubbleLine)
            assertEquals(AsaReactionPhase.REST, fresh.character.value.animation.phase)
            assertEquals(AsaExpression.IDLE, fresh.character.value.animation.expression)
            fresh.onPause()
            viewModel.viewModelScope.cancel()
            fresh.viewModelScope.cancel()
        } finally {
            Dispatchers.resetMain()
        }
    }

    @Test
    fun hiddenCommittedEvent_playsOnceOnResumeAndPauseStopsDeadlines() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        Dispatchers.setMain(dispatcher)
        try {
            val base = Instant.parse("2026-11-03T12:00:00Z")
            val clock = object : Clock {
                override fun now(): Instant = Instant.fromEpochMilliseconds(base.toEpochMilliseconds() + testScheduler.currentTime)
            }
            val time = TimeEnvironment(clock, TimeZoneProvider { TimeZone.UTC })
            val controller = AsaInteractionController(time)
            val home = MutableStateFlow(snapshot(50L))
            val repository = object : ProfileRepository {
                override suspend fun initialize(): UserProfile = profile
                override fun observeHome(): Flow<HomeSnapshot?> = home
            }
            val viewModel = HomeViewModel(repository, controller, emptyFlow())
            runCurrent()
            controller.onQuestAwarded("quest-hidden")
            controller.onPurchased("purchase-hidden")
            runCurrent()
            assertNull(viewModel.character.value.bubbleLine)
            viewModel.onResume()
            runCurrent()
            val shown = viewModel.character.value
            assertEquals(AsaReactionPhase.PURCHASE, shown.animation.phase)
            assertEquals(AsaExpression.HAPPY, shown.animation.expression)
            assertEquals(DialogueLineId.PURCHASE_1, shown.bubbleLine)
            controller.onPurchased("purchase-hidden")
            runCurrent()
            assertEquals(DialogueLineId.PURCHASE_1, viewModel.character.value.bubbleLine)
            viewModel.onPause()
            runCurrent()
            assertEquals(AsaReactionPhase.REST, viewModel.character.value.animation.phase)
            assertNull(viewModel.character.value.bubbleLine)
            advanceTimeBy(5_000)
            runCurrent()
            assertEquals(AsaReactionPhase.REST, viewModel.character.value.animation.phase)
            assertEquals(AsaExpression.IDLE, viewModel.character.value.animation.expression)

            val inventory = launch { controller.runVisible(AsaSurface.INVENTORY, emptyFlow()) }
            runCurrent()
            controller.onQuestAwarded("quest-visible")
            runCurrent()
            assertEquals(AsaReactionPhase.CELEBRATING, controller.state.value.animation.phase)
            assertEquals(DialogueLineId.QUEST_1, controller.state.value.bubbleLine)
            viewModel.onPause()
            runCurrent()
            assertEquals(AsaReactionPhase.CELEBRATING, controller.state.value.animation.phase)
            inventory.cancel()
            runCurrent()
            assertEquals(AsaReactionPhase.REST, controller.state.value.animation.phase)

            val first = launch { controller.runVisible(AsaSurface.HOME, emptyFlow()) }
            runCurrent()
            val replacement = launch { controller.runVisible(AsaSurface.HOME, emptyFlow()) }
            first.cancel()
            runCurrent()
            controller.onQuestAwarded("quest-after-replace")
            runCurrent()
            assertEquals(AsaReactionPhase.CELEBRATING, controller.state.value.animation.phase)
            assertEquals(DialogueLineId.QUEST_2, controller.state.value.bubbleLine)
            replacement.cancel()
            runCurrent()
            viewModel.viewModelScope.cancel()
            runCurrent()
            assertFalse(viewModel.state.value is HomeUiState.Error)
        } finally {
            Dispatchers.resetMain()
        }
    }

    @Test
    fun live2dFailure_clearsWhenModeReturnsToLive2d() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        try {
            val settings = RenderModeSettings()
            val repository = object : ProfileRepository {
                override suspend fun initialize(): UserProfile = profile
                override fun observeHome(): Flow<HomeSnapshot?> = flowOf(snapshot(12L))
            }
            val viewModel = homeModel(repository, settings)
            advanceUntilIdle()
            viewModel.markLive2dFailed()
            settings.emit("LIVE2D")
            advanceUntilIdle()
            assertEquals(CharacterRenderMode.LIVE2D, viewModel.renderMode.value)
            assertTrue(viewModel.live2dFailed.value)
            settings.emit("LIVE2D")
            advanceUntilIdle()
            assertTrue(viewModel.live2dFailed.value)
            settings.emit("SPRITE")
            advanceUntilIdle()
            assertEquals(CharacterRenderMode.SPRITE, viewModel.renderMode.value)
            assertTrue(viewModel.live2dFailed.value)
            settings.emit("LIVE2D")
            advanceUntilIdle()
            assertEquals(CharacterRenderMode.LIVE2D, viewModel.renderMode.value)
            assertFalse(viewModel.live2dFailed.value)
            viewModel.viewModelScope.cancel()
        } finally {
            Dispatchers.resetMain()
        }
    }

    private val profile = UserProfile("profile-1", "Bạn", "UNSET", 10L)

    private fun snapshot(balance: Long) = HomeSnapshot(profile, balance)

    private fun homeModel(
        repository: ProfileRepository,
        settings: SettingsRepository? = null,
    ) = HomeViewModel(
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
        settings = settings,
    )
}

private class RenderModeSettings : SettingsRepository {
    private val modes = MutableSharedFlow<String?>(replay = 1, extraBufferCapacity = 16)

    fun emit(mode: String?) {
        check(modes.tryEmit(mode))
    }

    override fun observeSound(userId: String): Flow<Boolean?> = emptyFlow()

    override suspend fun setSoundEnabled(userId: String, enabled: Boolean) = Unit

    override fun observeCharacterRenderMode(userId: String): Flow<String?> = modes

    override suspend fun setCharacterRenderMode(userId: String, mode: String) {
        emit(mode)
    }
}
