package io.github.tavantuan24.asalife.feature.inventory

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import io.github.tavantuan24.asalife.domain.model.CompanionEquipment
import io.github.tavantuan24.asalife.domain.model.ConsumeResult
import io.github.tavantuan24.asalife.domain.model.EquipResult
import io.github.tavantuan24.asalife.domain.model.InventoryItem
import io.github.tavantuan24.asalife.domain.model.ItemType
import io.github.tavantuan24.asalife.domain.model.ShopItem
import io.github.tavantuan24.asalife.domain.model.ShopSnapshot
import io.github.tavantuan24.asalife.domain.model.UserProfile
import io.github.tavantuan24.asalife.domain.repository.CompanionRepository
import io.github.tavantuan24.asalife.domain.repository.ProfileRepository
import io.github.tavantuan24.asalife.domain.repository.ShopRepository
import io.github.tavantuan24.asalife.domain.time.TimeEnvironment
import io.github.tavantuan24.asalife.domain.time.TimeZoneProvider
import io.github.tavantuan24.asalife.domain.usecase.ConsumeItemUseCase
import io.github.tavantuan24.asalife.domain.usecase.EquipItemUseCase
import io.github.tavantuan24.asalife.feature.home.AsaInteractionController
import io.github.tavantuan24.asalife.feature.home.DialogueKind
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Clock
import kotlin.time.Instant
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.cancel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.datetime.TimeZone

@OptIn(ExperimentalCoroutinesApi::class)
class InventoryViewModelTest {
    private val time = TimeEnvironment(object : Clock { override fun now() = Instant.parse("2026-11-03T12:00:00Z") }, TimeZoneProvider { TimeZone.UTC })

    @Test
    fun loadingEmptyErrorAndRetry_followObservedInventoryWithoutOptimisticChanges() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        try {
            val shop = MutableStateFlow(emptyShop())
            var fail = false
            val viewModel = model(shop, SavedStateHandle()) { _, _ ->
                if (fail) error("down")
                ConsumeResult.OutOfStock
            }
            runCurrent()
            assertTrue(viewModel.state.value is InventoryUiState.Empty)
            shop.value = cookieShop(2)
            runCurrent()
            val content = viewModel.state.value as InventoryUiState.Content
            assertEquals(2L, content.inventory.single().quantity)
            fail = true
            viewModel.retry()
            runCurrent()
            assertTrue(viewModel.state.value is InventoryUiState.Content)
            viewModel.consume("food_cookie")
            runCurrent()
            assertTrue(viewModel.state.value is InventoryUiState.Content)
            assertEquals(2L, (viewModel.state.value as InventoryUiState.Content).inventory.single().quantity)
        } finally {
            Dispatchers.resetMain()
        }
    }

    @Test
    fun doubleTapAndEatingPhase_issueOneUseAndReactOnlyAfterCommit() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        try {
            val shop = MutableStateFlow(cookieShop(2))
            val hold = CompletableDeferred<ConsumeResult>()
            val calls = mutableListOf<String>()
            val viewModel = model(shop, SavedStateHandle()) { _, operation ->
                calls += operation
                hold.await()
            }
            runCurrent()
            viewModel.onResume()
            runCurrent()
            repeat(5) { viewModel.consume("food_cookie") }
            runCurrent()
            assertEquals(1, calls.size)
            assertNull(viewModel.character.value.bubbleLine)
            assertEquals(2L, (viewModel.state.value as InventoryUiState.Content).inventory.single().quantity)
            hold.complete(ConsumeResult.Consumed(calls.single(), "food_cookie"))
            shop.value = cookieShop(1)
            runCurrent()
            assertEquals(1L, (viewModel.state.value as InventoryUiState.Content).inventory.single().quantity)
            assertTrue(viewModel.character.value.bubbleLine != null)
            val after = viewModel.state.value as InventoryUiState.Content
            assertEquals(io.github.tavantuan24.asalife.art.AsaReactionPhase.EATING, viewModel.character.value.animation.phase)
            assertFalse(after.canConsume(after.inventory.single()))
            viewModel.onPause()
            viewModel.viewModelScope.cancel()
            runCurrent()
        } finally {
            Dispatchers.resetMain()
        }
    }

    @Test
    fun unresolvedUse_blocksOtherItemsAndRetryResubscribesWithOriginalId() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        try {
            val handle = SavedStateHandle()
            var subscriptions = 0
            val calls = mutableListOf<String>()
            val fail = CompletableDeferred<Unit>()
            val shops = object : ShopRepository {
                override fun observeShop(userId: String) = flow {
                    subscriptions += 1
                    emit(cookieShop(2))
                    if (subscriptions == 1) {
                        fail.await()
                        error("stream failed")
                    }
                    emit(cookieShop(2))
                    suspendCancellableCoroutine<Nothing> { }
                }
                override suspend fun purchase(userId: String, itemId: String, operationId: String) = error("unused")
                override suspend fun consume(userId: String, itemId: String, operationId: String): ConsumeResult {
                    calls += operationId
                    if (calls.size == 1) error("locked")
                    return ConsumeResult.Consumed(operationId, itemId)
                }
            }
            val viewModel = direct(shops, handle)
            runCurrent()
            viewModel.consume("food_cookie")
            runCurrent()
            assertEquals(1, calls.size)
            fail.complete(Unit)
            runCurrent()
            assertTrue(viewModel.state.value is InventoryUiState.Error)
            val operation = handle.get<String>(InventoryViewModel.KEY_OP)
            viewModel.consume("food_onigiri")
            runCurrent()
            assertEquals(1, calls.size)
            viewModel.retry()
            runCurrent()
            assertEquals(listOf(operation, operation), calls)
        } finally {
            Dispatchers.resetMain()
        }
    }

    @Test
    fun recreatedPendingAlreadyConsumed_clearsWithoutSecondAnimationOrQuantityChange() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        try {
            val operation = "33333333-3333-4333-8333-333333333333"
            val handle = SavedStateHandle()
            handle[InventoryViewModel.KEY_ITEM] = "food_cookie"
            handle[InventoryViewModel.KEY_OP] = operation
            val calls = mutableListOf<String>()
            val shop = MutableStateFlow(cookieShop(1))
            val viewModel = model(shop, handle) { _, op ->
                calls += op
                ConsumeResult.AlreadyConsumed(op, "food_cookie")
            }
            runCurrent()
            assertEquals(emptyList<String>(), calls)
            viewModel.retry()
            runCurrent()
            assertEquals(listOf(operation), calls)
            assertTrue(viewModel.state.value is InventoryUiState.Content)
            assertNull(viewModel.character.value.bubbleLine)
            assertEquals(1L, (viewModel.state.value as InventoryUiState.Content).inventory.single().quantity)
            assertEquals(null, handle.get<String>(InventoryViewModel.KEY_OP))
        } finally {
            Dispatchers.resetMain()
        }
    }

    private fun cookie(quantity: Long) = InventoryItem("food_cookie", "Bánh quy", ItemType.FOOD, "food.cookie.v1", quantity, false)

    private fun cookieShop(quantity: Long) = ShopSnapshot(
        20L,
        listOf(ShopItem("food_cookie", ItemType.FOOD, "Bánh quy", 30L, "food.cookie.v1", true, true, quantity)),
        listOf(cookie(quantity)),
        CompanionEquipment(),
    )

    private fun emptyShop() = ShopSnapshot(20L, emptyList(), emptyList(), CompanionEquipment())

    private fun model(
        shop: MutableStateFlow<ShopSnapshot>,
        handle: SavedStateHandle,
        consume: suspend (String, String) -> ConsumeResult,
    ): InventoryViewModel {
        val shops = object : ShopRepository {
            override fun observeShop(userId: String) = shop
            override suspend fun purchase(userId: String, itemId: String, operationId: String) = error("unused")
            override suspend fun consume(userId: String, itemId: String, operationId: String) = consume(itemId, operationId)
        }
        return direct(shops, handle)
    }

    private fun direct(shops: ShopRepository, handle: SavedStateHandle): InventoryViewModel {
        val profiles = object : ProfileRepository {
            override suspend fun initialize() = UserProfile("user", "Bạn", "UNSET", 1L)
            override fun observeHome() = emptyFlow<io.github.tavantuan24.asalife.domain.model.HomeSnapshot?>()
        }
        val companion = object : CompanionRepository {
            override fun observeEquipment(userId: String) = emptyFlow<CompanionEquipment>()
            override suspend fun equip(userId: String, itemId: String) = EquipResult.Equipped
        }
        return InventoryViewModel(
            profiles,
            shops,
            EquipItemUseCase(companion),
            ConsumeItemUseCase(shops),
            AsaInteractionController(time),
            emptyFlow(),
            handle,
        )
    }
}
