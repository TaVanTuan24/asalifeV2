package io.github.tavantuan24.asalife.feature.corner

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import io.github.tavantuan24.asalife.domain.model.CompanionEquipment
import io.github.tavantuan24.asalife.domain.model.ConsumeResult
import io.github.tavantuan24.asalife.domain.model.EquipResult
import io.github.tavantuan24.asalife.domain.model.InventoryItem
import io.github.tavantuan24.asalife.domain.model.ItemType
import io.github.tavantuan24.asalife.domain.model.PurchaseResult
import io.github.tavantuan24.asalife.domain.model.ShopItem
import io.github.tavantuan24.asalife.domain.model.ShopSnapshot
import io.github.tavantuan24.asalife.domain.model.UserProfile
import io.github.tavantuan24.asalife.domain.repository.CompanionRepository
import io.github.tavantuan24.asalife.domain.repository.ProfileRepository
import io.github.tavantuan24.asalife.domain.repository.ShopRepository
import io.github.tavantuan24.asalife.domain.repository.WalletRepository
import io.github.tavantuan24.asalife.domain.usecase.EquipItemUseCase
import io.github.tavantuan24.asalife.domain.usecase.ObserveWalletUseCase
import io.github.tavantuan24.asalife.domain.usecase.PurchaseItemUseCase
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
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlin.time.Clock
import kotlin.time.Instant
import kotlinx.datetime.TimeZone

@OptIn(ExperimentalCoroutinesApi::class)
class ShopViewModelTest {
    @Test
    fun busyAndRetry_reusePurchaseOperationAndShowTypedFailures() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        try {
            val shop = MutableStateFlow(snapshot(balance = 10L, owned = false))
            val calls = mutableListOf<String>()
            val hold = CompletableDeferred<PurchaseResult>()
            val handle = SavedStateHandle()
            val viewModel = viewModel(shop, handle) { _, operationId ->
                calls += operationId
                hold.await()
            }
            runCurrent()
            val content = viewModel.state.value as ShopUiState.Content
            repeat(10) { viewModel.buy("accessory_beret") }
            runCurrent()
            assertEquals(1, calls.size)
            val operation = calls.single()
            assertEquals(operation, handle.get<String>(ShopViewModel.KEY_OP))
            viewModel.viewModelScope.cancel()
            val restored = viewModel(shop, handle) { _, operationId ->
                calls += operationId
                hold.await()
            }
            runCurrent()
            restored.retry()
            runCurrent()
            assertEquals(listOf(operation, operation), calls)
            hold.complete(PurchaseResult.InsufficientFunds(80L, 10L))
            runCurrent()
            val updated = restored.state.value as ShopUiState.Content
            assertEquals("Cần 80 xu; bạn đang có 10 xu.", updated.message)
            assertEquals(10L, updated.balance)
            assertFalse(updated.message!!.contains("Exception"))
        } finally {
            Dispatchers.resetMain()
        }
    }

    @Test
    fun ownershipAndFunds_disableBuyAndEnableEquipFromObservedState() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        try {
            val shop = MutableStateFlow(snapshot(balance = 0L, owned = false))
            val viewModel = viewModel(shop, SavedStateHandle()) { _, _ ->
                error("purchase is not part of this test")
            }
            runCurrent()
            var content = viewModel.state.value as ShopUiState.Content
            assertFalse(content.canBuy(content.items.single { it.id == "accessory_beret" }))
            assertFalse(content.canBuy(content.items.single { it.id == "outfit_pajama" }))
            assertTrue(content.inventory.isEmpty())
            shop.value = snapshot(balance = 0L, owned = true)
            runCurrent()
            content = viewModel.state.value as ShopUiState.Content
            assertEquals(0L, content.balance)
            assertFalse(content.canBuy(content.items.first { it.id == "accessory_beret" }))
            val bow = content.inventory.single { it.itemId == "accessory_beret" }
            assertTrue(content.canEquip(bow))
            shop.value = snapshot(balance = 0L, owned = true, equipped = true)
            runCurrent()
            content = viewModel.state.value as ShopUiState.Content
            assertFalse(content.canEquip(content.inventory.single { it.itemId == "accessory_beret" }))
            shop.value = ShopSnapshot(0L, emptyList(), emptyList(), CompanionEquipment())
            runCurrent()
            assertTrue(viewModel.state.value is ShopUiState.Empty)
        } finally {
            Dispatchers.resetMain()
        }
    }

    @Test
    fun restoredCommittedPurchase_reconcilesOriginalOperationAndAllowsAnotherItem() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        try {
            val operation = "11111111-1111-4111-8111-111111111111"
            val shop = MutableStateFlow(snapshot(balance = 0L, owned = true))
            val calls = mutableListOf<Pair<String, String>>()
            val handle = SavedStateHandle()
            handle[ShopViewModel.KEY_ITEM] = "accessory_beret"
            handle[ShopViewModel.KEY_OP] = operation
            val viewModel = viewModel(shop, handle) { itemId, operationId ->
                calls += itemId to operationId
                if (itemId == "accessory_beret") {
                    PurchaseResult.AlreadyPurchased("tx-bow", itemId)
                } else {
                    PurchaseResult.Purchased("tx-sakura", itemId)
                }
            }
            runCurrent()
            assertEquals(emptyList(), calls)
            viewModel.retry()
            runCurrent()
            assertEquals(listOf("accessory_beret" to operation), calls)
            assertEquals(null, handle.get<String>(ShopViewModel.KEY_ITEM))
            assertEquals(null, handle.get<String>(ShopViewModel.KEY_OP))
            val reconciled = viewModel.state.value as ShopUiState.Content
            assertEquals(0L, reconciled.balance)
            assertFalse(reconciled.pendingPurchase)
            assertFalse(reconciled.canBuy(reconciled.items.first { it.id == "accessory_beret" }))
            assertEquals("Đã mua Mũ beret.", reconciled.message)
            shop.value = snapshot(balance = 200L, owned = true)
            runCurrent()
            val funded = viewModel.state.value as ShopUiState.Content
            assertTrue(funded.canBuy(funded.items.first { it.id == "outfit_pajama" }))
            viewModel.buy("outfit_pajama")
            runCurrent()
            assertEquals("outfit_pajama", calls[1].first)
            assertTrue(calls[1].second != operation)
            val bought = viewModel.state.value as ShopUiState.Content
            assertEquals(200L, bought.balance)
            assertFalse(bought.pendingPurchase)
            assertEquals(null, handle.get<String>(ShopViewModel.KEY_OP))
            assertEquals("Đã mua Bộ đồ ngủ.", bought.message)

            val stuckHandle = SavedStateHandle()
            stuckHandle[ShopViewModel.KEY_ITEM] = "accessory_beret"
            stuckHandle[ShopViewModel.KEY_OP] = operation
            var attempts = 0
            val stuckShop = MutableStateFlow(snapshot(balance = 80L, owned = false))
            val stuck = viewModel(stuckShop, stuckHandle) { _, _ ->
                attempts += 1
                if (attempts == 1) error("database locked")
                PurchaseResult.AlreadyPurchased("tx-bow", "accessory_beret")
            }
            runCurrent()
            assertEquals(0, attempts)
            assertTrue((stuck.state.value as ShopUiState.Content).pendingPurchase)
            stuck.retry()
            runCurrent()
            val pending = stuck.state.value as ShopUiState.Content
            assertTrue(pending.pendingPurchase)
            assertEquals(ShopMessages.ACTION_ERROR, pending.message)
            assertEquals(operation, stuckHandle.get<String>(ShopViewModel.KEY_OP))
            stuck.retry()
            runCurrent()
            assertEquals(2, attempts)
            assertFalse((stuck.state.value as ShopUiState.Content).pendingPurchase)
            assertEquals(null, stuckHandle.get<String>(ShopViewModel.KEY_OP))
        } finally {
            Dispatchers.resetMain()
        }
    }

    @Test
    fun unresolvedPurchase_disablesAllBuyButtonsAndOtherItemDoesNotRetry() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        try {
            val shop = MutableStateFlow(snapshot(balance = 200L, owned = false))
            val calls = mutableListOf<Pair<String, String>>()
            val handle = SavedStateHandle()
            val viewModel = viewModel(shop, handle) { itemId, operationId ->
                calls += itemId to operationId
                error("purchase failed")
            }
            runCurrent()
            viewModel.buy("accessory_beret")
            runCurrent()
            assertEquals(1, calls.size)
            val operation = calls.single().second
            viewModel.buy("accessory_beret")
            viewModel.buy("outfit_pajama")
            runCurrent()
            assertEquals(1, calls.size)
            val content = viewModel.state.value as ShopUiState.Content
            assertTrue(content.pendingPurchase)
            assertFalse(content.canBuy(content.items.first { it.id == "accessory_beret" }))
            assertFalse(content.canBuy(content.items.first { it.id == "outfit_pajama" }))
            viewModel.retry()
            runCurrent()
            assertEquals(2, calls.size)
            assertEquals("accessory_beret" to operation, calls[1])
        } finally {
            Dispatchers.resetMain()
        }
    }

    @Test
    fun observationFailure_retryResubscribesBeforeReconcilingSameOperation() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        try {
            val handle = SavedStateHandle()
            handle[ShopViewModel.KEY_ITEM] = "accessory_beret"
            handle[ShopViewModel.KEY_OP] = "11111111-1111-4111-8111-111111111111"
            var subscriptions = 0
            val calls = mutableListOf<String>()
            val release = CompletableDeferred<Unit>()
            val shops = object : ShopRepository {
                override fun observeShop(userId: String) = flow {
                    subscriptions += 1
                    emit(snapshot(80L, false))
                    if (subscriptions == 1) {
                        release.await()
                        error("stream failed")
                    }
                    suspendCancellableCoroutine<Nothing> { }
                }
                override suspend fun purchase(userId: String, itemId: String, operationId: String): PurchaseResult {
                    calls += operationId
                    return PurchaseResult.AlreadyPurchased("tx", itemId)
                }
                override suspend fun consume(userId: String, itemId: String, operationId: String) = error("unused")
            }
            val profiles = object : ProfileRepository {
                override suspend fun initialize() = UserProfile("user", "Bạn", "UNSET", 1L)
                override fun observeHome() = emptyFlow<io.github.tavantuan24.asalife.domain.model.HomeSnapshot?>()
            }
            val wallet = object : WalletRepository {
                override fun observeBalance(userId: String) = MutableStateFlow(80L)
                override fun observeHistory(userId: String) = emptyFlow<List<io.github.tavantuan24.asalife.domain.model.WalletTransaction>>()
            }
            val companion = object : CompanionRepository {
                override fun observeEquipment(userId: String) = emptyFlow<CompanionEquipment>()
                override suspend fun equip(userId: String, itemId: String) = EquipResult.Equipped
            }
            val time = TimeEnvironment(object : Clock { override fun now() = Instant.parse("2026-11-03T12:00:00Z") }, TimeZoneProvider { TimeZone.UTC })
            val viewModel = ShopViewModel(profiles, shops, PurchaseItemUseCase(shops), ObserveWalletUseCase(wallet), handle, AsaInteractionController(time))
            runCurrent()
            assertEquals(emptyList<String>(), calls)
            viewModel.retry()
            runCurrent()
            assertEquals(listOf("11111111-1111-4111-8111-111111111111"), calls)
            release.complete(Unit)
            runCurrent()
            assertTrue(viewModel.state.value is ShopUiState.Error || viewModel.state.value is ShopUiState.Content)
        } finally {
            Dispatchers.resetMain()
        }
    }

    @Test
    fun restoredPending_waitsForRetryAndRepeatedObservationFailureMakesNoPurchase() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        try {
            val operation = "22222222-2222-4222-8222-222222222222"
            val handle = SavedStateHandle()
            handle[ShopViewModel.KEY_ITEM] = "accessory_beret"
            handle[ShopViewModel.KEY_OP] = operation
            var subscriptions = 0
            val calls = mutableListOf<String>()
            val shops = object : ShopRepository {
                override fun observeShop(userId: String) = flow {
                    subscriptions += 1
                    if (subscriptions < 3) error("still down")
                    emit(snapshot(80L, false))
                    suspendCancellableCoroutine<Nothing> { }
                }
                override suspend fun purchase(userId: String, itemId: String, operationId: String): PurchaseResult {
                    calls += operationId
                    return PurchaseResult.AlreadyPurchased("tx", itemId)
                }
                override suspend fun consume(userId: String, itemId: String, operationId: String) = error("unused")
            }
            val profiles = object : ProfileRepository {
                override suspend fun initialize() = UserProfile("user", "Bạn", "UNSET", 1L)
                override fun observeHome() = emptyFlow<io.github.tavantuan24.asalife.domain.model.HomeSnapshot?>()
            }
            val wallet = object : WalletRepository {
                override fun observeBalance(userId: String) = MutableStateFlow(80L)
                override fun observeHistory(userId: String) = emptyFlow<List<io.github.tavantuan24.asalife.domain.model.WalletTransaction>>()
            }
            val companion = object : CompanionRepository {
                override fun observeEquipment(userId: String) = emptyFlow<CompanionEquipment>()
                override suspend fun equip(userId: String, itemId: String) = EquipResult.Equipped
            }
            val time = TimeEnvironment(object : Clock { override fun now() = Instant.parse("2026-11-03T12:00:00Z") }, TimeZoneProvider { TimeZone.UTC })
            val viewModel = ShopViewModel(profiles, shops, PurchaseItemUseCase(shops), ObserveWalletUseCase(wallet), handle, AsaInteractionController(time))
            runCurrent()
            assertEquals(ShopUiState.Error, viewModel.state.value)
            assertEquals(emptyList<String>(), calls)
            viewModel.retry()
            runCurrent()
            assertEquals(ShopUiState.Error, viewModel.state.value)
            assertEquals(emptyList<String>(), calls)
            viewModel.retry()
            runCurrent()
            assertEquals(listOf(operation), calls)
            assertTrue(viewModel.state.value is ShopUiState.Content)
        } finally {
            Dispatchers.resetMain()
        }
    }

    @Test
    fun detailOpen_doesNotAllocateOrPurchase_untilExplicitConfirm() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        try {
            val shop = MutableStateFlow(snapshot(balance = 100L, owned = false))
            val handle = SavedStateHandle()
            val calls = mutableListOf<String>()
            val viewModel = viewModel(shop, handle) { itemId, operationId ->
                calls += operationId
                PurchaseResult.Purchased("tx", itemId)
            }
            runCurrent()
            // Browsing, filtering and clearing feedback are the only things a detail visit does.
            viewModel.selectCategory(ShopCategory.WEARABLES.name)
            viewModel.clearResolvedPurchaseFeedback()
            runCurrent()
            assertEquals(null, handle.get<String>(ShopViewModel.KEY_OP))
            assertEquals(ShopPurchaseState.Idle, viewModel.purchaseState.value)
            assertTrue(calls.isEmpty())
            viewModel.buy("accessory_beret")
            runCurrent()
            assertEquals(1, calls.size)
        } finally {
            Dispatchers.resetMain()
        }
    }

    @Test
    fun typedPurchaseState_waitsForCommitAndKeepsResolvedItemIdentity() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        try {
            val shop = MutableStateFlow(snapshot(balance = 100L, owned = false))
            val hold = CompletableDeferred<PurchaseResult>()
            val viewModel = viewModel(shop, SavedStateHandle()) { _, _ -> hold.await() }
            runCurrent()
            viewModel.buy("accessory_beret")
            assertEquals(ShopPurchaseState.Buying("accessory_beret"), viewModel.purchaseState.value)
            viewModel.selectCategory(ShopCategory.FOOD.name)
            runCurrent()
            assertEquals(ShopPurchaseState.Buying("accessory_beret"), viewModel.purchaseState.value)
            val committed = PurchaseResult.Purchased("tx-9", "accessory_beret")
            hold.complete(committed)
            runCurrent()
            assertEquals(ShopPurchaseState.Resolved("accessory_beret", committed), viewModel.purchaseState.value)
            viewModel.clearResolvedPurchaseFeedback()
            assertEquals(ShopPurchaseState.Idle, viewModel.purchaseState.value)
        } finally {
            Dispatchers.resetMain()
        }
    }

    @Test
    fun typedPendingState_survivesReadFailureAndReusesOriginalOperation() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        try {
            val shop = MutableStateFlow(snapshot(balance = 100L, owned = false))
            val handle = SavedStateHandle(
                mapOf(ShopViewModel.KEY_ITEM to "accessory_beret", ShopViewModel.KEY_OP to "op-original"),
            )
            var failReads = true
            val calls = mutableListOf<String>()
            val viewModel = viewModel(
                shop,
                handle,
                observe = { flow { if (failReads) error("read failed") else shop.collect { emit(it) } } },
            ) { itemId, operationId ->
                calls += operationId
                PurchaseResult.AlreadyPurchased("tx-1", itemId)
            }
            runCurrent()
            assertEquals(ShopUiState.Error, viewModel.state.value)
            assertEquals(ShopPurchaseState.Checking("accessory_beret"), viewModel.purchaseState.value)
            viewModel.clearResolvedPurchaseFeedback()
            assertEquals(ShopPurchaseState.Checking("accessory_beret"), viewModel.purchaseState.value)
            assertTrue(calls.isEmpty())
            viewModel.retry()
            runCurrent()
            assertEquals(ShopPurchaseState.Checking("accessory_beret"), viewModel.purchaseState.value)
            assertEquals("op-original", handle.get<String>(ShopViewModel.KEY_OP))
            assertTrue(calls.isEmpty())
            failReads = false
            viewModel.retry()
            runCurrent()
            assertEquals(listOf("op-original"), calls)
            assertTrue(viewModel.purchaseState.value is ShopPurchaseState.Resolved)
            assertEquals(null, handle.get<String>(ShopViewModel.KEY_OP))
        } finally {
            Dispatchers.resetMain()
        }
    }

    @Test
    fun alreadyPurchasedAndAlreadyOwned_doNotReplaySuccessEffects() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        try {
            val shop = MutableStateFlow(snapshot(balance = 100L, owned = false))
            val played = mutableListOf<io.github.tavantuan24.asalife.platform.SoundEffect>()
            val sounds = object : io.github.tavantuan24.asalife.platform.SoundPlayer {
                override fun play(effect: io.github.tavantuan24.asalife.platform.SoundEffect) {
                    played += effect
                }
            }
            val results = ArrayDeque(
                listOf(
                    PurchaseResult.AlreadyPurchased("tx-1", "accessory_beret"),
                    PurchaseResult.AlreadyOwned,
                    PurchaseResult.Purchased("tx-2", "food_bento"),
                    PurchaseResult.Purchased("tx-3", "food_bento"),
                ),
            )
            val operations = mutableListOf<String>()
            val viewModel = viewModel(shop, SavedStateHandle(), sounds = sounds) { _, operationId ->
                operations += operationId
                results.removeFirst()
            }
            runCurrent()
            viewModel.buy("accessory_beret")
            runCurrent()
            assertTrue(viewModel.purchaseState.value is ShopPurchaseState.Resolved)
            viewModel.buy("accessory_beret")
            runCurrent()
            assertEquals(ShopPurchaseState.Resolved("accessory_beret", PurchaseResult.AlreadyOwned), viewModel.purchaseState.value)
            assertTrue(played.isEmpty())
            viewModel.buy("food_bento")
            runCurrent()
            viewModel.buy("food_bento")
            runCurrent()
            assertEquals(2, played.size)
            // Every deliberate purchase gets its own operation id.
            assertEquals(4, operations.toSet().size)
        } finally {
            Dispatchers.resetMain()
        }
    }

    private fun viewModel(
        shop: MutableStateFlow<ShopSnapshot>,
        handle: SavedStateHandle,
        sounds: io.github.tavantuan24.asalife.platform.SoundPlayer = io.github.tavantuan24.asalife.platform.NoOpSoundPlayer,
        observe: () -> kotlinx.coroutines.flow.Flow<ShopSnapshot> = { shop },
        buy: suspend (itemId: String, operationId: String) -> PurchaseResult,
    ): ShopViewModel {
        val profiles = object : ProfileRepository {
            override suspend fun initialize() = UserProfile("user", "Bạn", "UNSET", 1L)
            override fun observeHome() = emptyFlow<io.github.tavantuan24.asalife.domain.model.HomeSnapshot?>()
        }
        val shops = object : ShopRepository {
            override fun observeShop(userId: String) = observe()
            override suspend fun purchase(userId: String, itemId: String, operationId: String): PurchaseResult {
                return buy(itemId, operationId)
            }

            override suspend fun consume(userId: String, itemId: String, operationId: String): ConsumeResult =
                error("consume is not part of this test")
        }
        val wallet = object : WalletRepository {
            override fun observeBalance(userId: String) = MutableStateFlow(shop.value.balance)
            override fun observeHistory(userId: String) = emptyFlow<List<io.github.tavantuan24.asalife.domain.model.WalletTransaction>>()
        }
        val companion = object : CompanionRepository {
            override fun observeEquipment(userId: String) = emptyFlow<CompanionEquipment>()
            override suspend fun equip(userId: String, itemId: String) = EquipResult.Equipped
        }
        return ShopViewModel(
            profiles,
            shops,
            PurchaseItemUseCase(shops),
            ObserveWalletUseCase(wallet),
            handle,
            AsaInteractionController(
                TimeEnvironment(
                    object : Clock {
                        override fun now(): Instant = Instant.parse("2026-11-03T12:00:00Z")
                    },
                    TimeZoneProvider { TimeZone.UTC },
                ),
            ),
            sounds,
        )
    }

    private fun snapshot(balance: Long, owned: Boolean, equipped: Boolean = false): ShopSnapshot {
        val bow = ShopItem("accessory_beret", ItemType.ACCESSORY, "Mũ beret", 80L, "accessory.beret.v1", false, true, if (owned) 1L else 0L)
        val sakura = ShopItem("outfit_pajama", ItemType.OUTFIT, "Bộ đồ ngủ", 150L, "outfit.pajama.v1", false, true, 0L)
        val inventory = if (owned) {
            listOf(InventoryItem("accessory_beret", "Mũ beret", ItemType.ACCESSORY, "accessory.beret.v1", 1L, equipped))
        } else {
            emptyList()
        }
        return ShopSnapshot(
            balance,
            listOf(bow, sakura),
            inventory,
            CompanionEquipment(accessoryId = if (equipped) "accessory_beret" else null, accessoryName = if (equipped) "Mũ beret" else null),
        )
    }
}
