package io.github.tavantuan24.asalife.feature.overlay

import io.github.tavantuan24.asalife.domain.model.HomeSnapshot
import io.github.tavantuan24.asalife.domain.model.UserProfile
import io.github.tavantuan24.asalife.domain.overlay.BubbleSize
import io.github.tavantuan24.asalife.domain.overlay.FloatingAsaPhase
import io.github.tavantuan24.asalife.domain.overlay.FloatingAsaState
import io.github.tavantuan24.asalife.domain.repository.OverlayPreferences
import io.github.tavantuan24.asalife.domain.repository.OverlayPreferencesRepository
import io.github.tavantuan24.asalife.domain.repository.ProfileRepository
import io.github.tavantuan24.asalife.platform.OverlayController
import io.github.tavantuan24.asalife.platform.OverlayPermissionMonitor
import io.github.tavantuan24.asalife.platform.OverlayPermissionResult
import io.github.tavantuan24.asalife.platform.OverlayPermissionSnapshot
import io.github.tavantuan24.asalife.platform.OverlayResult
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain

@OptIn(ExperimentalCoroutinesApi::class)
class FloatingAsaViewModelTest {
    @Test
    fun toggleWithoutPermission_opensConsentOnce_andLaterKeepsTheBubbleOff() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        try {
            val harness = Harness(canDraw = false, notifications = true)
            val viewModel = harness.viewModel()
            advanceUntilIdle()
            viewModel.onToggle(true)
            advanceUntilIdle()
            assertEquals(1, harness.consentOpens)
            assertTrue(viewModel.state.value.awaitingConsent)
            assertFalse(viewModel.state.value.enabled)
            assertEquals(false, harness.preferences.enabled)
            viewModel.onConsentResult(OverlayPermissionResult.DENIED)
            advanceUntilIdle()
            assertFalse(viewModel.state.value.awaitingConsent)
            assertTrue(viewModel.state.value.missingPermission)
            harness.canDraw = true
            viewModel.onResume()
            advanceUntilIdle()
            assertEquals(1, harness.consentOpens)
            assertEquals(0, harness.overlay.enableCalls)
            assertFalse(viewModel.state.value.enabled)
            assertEquals(0, harness.notificationRequests)
        } finally {
            Dispatchers.resetMain()
        }
    }

    @Test
    fun returningWithPermission_enablesTheBubble_andADeniedNotificationStillLeavesItOn() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        try {
            val harness = Harness(canDraw = false, notifications = false)
            val viewModel = harness.viewModel()
            advanceUntilIdle()
            viewModel.onToggle(true)
            advanceUntilIdle()
            harness.canDraw = true
            viewModel.onConsentResult(OverlayPermissionResult.GRANTED)
            advanceUntilIdle()
            assertTrue(viewModel.state.value.starting)
            assertFalse(viewModel.state.value.enabled)
            assertEquals(0, harness.notificationRequests)
            harness.overlay.states.value = FloatingAsaState(phase = FloatingAsaPhase.HIDDEN)
            advanceUntilIdle()
            assertTrue(viewModel.state.value.enabled)
            assertEquals(1, harness.notificationRequests)
            assertTrue(viewModel.state.value.notificationsBlocked)
            assertEquals(FloatingAsaPhase.HIDDEN, harness.overlay.states.value.phase)
            viewModel.onResume()
            advanceUntilIdle()
            assertEquals(1, harness.notificationRequests)
        } finally {
            Dispatchers.resetMain()
        }
    }

    @Test
    fun close_resetsTheSessionAndSwitch() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        try {
            val harness = Harness(canDraw = true, notifications = true)
            val viewModel = harness.viewModel()
            advanceUntilIdle()
            viewModel.onToggle(true)
            advanceUntilIdle()
            harness.overlay.states.value = FloatingAsaState(phase = FloatingAsaPhase.HIDDEN)
            advanceUntilIdle()
            viewModel.onToggle(false)
            advanceUntilIdle()
            assertFalse(viewModel.state.value.enabled)
            assertEquals(FloatingAsaPhase.OFF, harness.overlay.states.value.phase)
        } finally {
            Dispatchers.resetMain()
        }
    }
}

private class Harness(
    var canDraw: Boolean,
    var notifications: Boolean,
) {
    var preferences = OverlayPreferences()
    var consentOpens = 0
    var notificationRequests = 0
    val overlay = FakeOverlay()
    private val stored = MutableStateFlow(preferences)

    fun viewModel(): FloatingAsaViewModel = FloatingAsaViewModel(
        profiles = object : ProfileRepository {
            override suspend fun initialize(): UserProfile = UserProfile("user", "Bạn", "UNSET", 0L)
            override fun observeHome(): Flow<HomeSnapshot?> = MutableStateFlow(null)
        },
        preferences = object : OverlayPreferencesRepository {
            override fun observe(userId: String): Flow<OverlayPreferences> = stored
            override suspend fun read(userId: String): OverlayPreferences = preferences
            override suspend fun setEnabled(userId: String, enabled: Boolean) {
                preferences = preferences.copy(enabled = enabled)
                stored.value = preferences
            }
            override suspend fun setSize(userId: String, size: BubbleSize) {
                preferences = preferences.copy(size = size)
                stored.value = preferences
            }
            override suspend fun setPosition(userId: String, xFraction: Float, yFraction: Float) {
                preferences = preferences.copy(xFraction = xFraction, yFraction = yFraction)
                stored.value = preferences
            }
        },
        overlay = overlay.also { it.permitted = { canDraw } },
        permissions = object : OverlayPermissionMonitor {
            override fun current(): OverlayPermissionSnapshot = OverlayPermissionSnapshot(canDraw, notifications)
            override suspend fun requestOverlayPermission() = OverlayPermissionResult.DENIED
            override fun requestNotifications() {
                notificationRequests += 1
            }
        },
    ).also { model ->
        // Count consent navigation separately from the machine.
        CoroutineScope(Dispatchers.Unconfined).launch {
            model.openConsent.collect { consentOpens += 1 }
        }
    }
}

private class FakeOverlay : OverlayController {
    var permitted: () -> Boolean = { true }
    var enableCalls = 0
    val states = MutableStateFlow(FloatingAsaState())
    override fun isAvailable(): Boolean = true
    override fun state(): Flow<FloatingAsaState> = states
    override suspend fun enable(): OverlayResult {
        enableCalls += 1
        if (!permitted()) return OverlayResult.MissingConsent
        states.value = FloatingAsaState(phase = FloatingAsaPhase.STARTING)
        return OverlayResult.Success
    }
    override suspend fun disable() {
        states.value = FloatingAsaState()
    }
}
