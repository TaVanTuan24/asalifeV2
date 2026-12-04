package io.github.tavantuan24.asalife.feature.corner

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.tavantuan24.asalife.domain.model.PurchaseResult
import io.github.tavantuan24.asalife.domain.model.ShopSnapshot
import io.github.tavantuan24.asalife.domain.repository.ProfileRepository
import io.github.tavantuan24.asalife.domain.repository.ShopRepository
import io.github.tavantuan24.asalife.domain.usecase.ObserveWalletUseCase
import io.github.tavantuan24.asalife.domain.usecase.PurchaseItemUseCase
import io.github.tavantuan24.asalife.feature.home.AsaInteractionController
import io.github.tavantuan24.asalife.platform.NoOpSoundPlayer
import io.github.tavantuan24.asalife.platform.SoundEffect
import io.github.tavantuan24.asalife.platform.SoundPlayer
import kotlin.coroutines.cancellation.CancellationException
import kotlin.uuid.ExperimentalUuidApi
import kotlin.uuid.Uuid
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch

class ShopViewModel(
    private val profileRepository: ProfileRepository,
    private val shopRepository: ShopRepository,
    private val purchaseItem: PurchaseItemUseCase,
    private val observeWallet: ObserveWalletUseCase,
    private val savedStateHandle: SavedStateHandle,
    private val character: AsaInteractionController,
    private val sounds: SoundPlayer = NoOpSoundPlayer,
) : ViewModel() {
    private val _state = MutableStateFlow<ShopUiState>(ShopUiState.Loading)
    val state: StateFlow<ShopUiState> = _state.asStateFlow()
    private val _purchaseState = MutableStateFlow<ShopPurchaseState>(ShopPurchaseState.Idle)
    val purchaseState: StateFlow<ShopPurchaseState> = _purchaseState.asStateFlow()
    private val _lastConfirmedShop = MutableStateFlow<ShopSnapshot?>(null)

    /** Display-only fallback while a read fails; never makes anything buyable. */
    val lastConfirmedShop: StateFlow<ShopSnapshot?> = _lastConfirmedShop.asStateFlow()

    private var loadJob: Job? = null
    private var loadGeneration = 0
    private var userId: String? = null
    private var purchaseBusy = false
    private var busyItemId: String? = null
    private var busyAction: String? = null
    private var message: String? = null
    private var lastShop: ShopSnapshot? = null
    private var lastWallet: Long = 0L
    private var loaded = false
    private var reconcileRequested = false

    init {
        pendingOperation()?.let { _purchaseState.value = ShopPurchaseState.Checking(it.first) }
        load()
    }

    /** Only a finished result is cleared; an unresolved purchase keeps its lock. */
    fun clearResolvedPurchaseFeedback() {
        if (_purchaseState.value is ShopPurchaseState.Resolved) _purchaseState.value = ShopPurchaseState.Idle
    }

    fun retry() {
        if (_state.value is ShopUiState.Loading || purchaseBusy) return
        val pending = pendingOperation()
        reconcileRequested = pending != null
        if (pending != null) _purchaseState.value = ShopPurchaseState.Checking(pending.first, reconciling = true)
        loaded = false
        lastShop = null
        message = null
        load()
    }

    /** The older per-screen category, used once to seed the shared Corner filter. */
    fun savedCategory(): String? = savedStateHandle.get<String>(KEY_CATEGORY)

    fun selectCategory(code: String) {
        val category = runCatching { ShopCategory.valueOf(code) }.getOrNull() ?: return
        savedStateHandle[KEY_CATEGORY] = category.name
        publish()
    }

    fun adoptLegacy(category: String?, item: String?, operation: String?) {
        var changed = false
        if (!category.isNullOrBlank() && savedStateHandle.get<String>(KEY_CATEGORY) == null) {
            savedStateHandle[KEY_CATEGORY] = category
            changed = true
        }
        if (!item.isNullOrBlank() && !operation.isNullOrBlank() && pendingOperation() == null) {
            savedStateHandle[KEY_ITEM] = item
            savedStateHandle[KEY_OP] = operation
            _purchaseState.value = ShopPurchaseState.Checking(item)
            changed = true
        }
        if (changed) publish()
    }

    fun buy(itemId: String) {
        if (purchaseBusy || !loaded || userId == null) return
        if (pendingOperation() != null) return
        val id = userId ?: return
        val operationId = newOperation(itemId)
        _purchaseState.value = ShopPurchaseState.Buying(itemId)
        startPurchase(id, itemId, operationId)
    }

    private fun load() {
        val generation = ++loadGeneration
        val shouldReconcile = reconcileRequested
        reconcileRequested = false
        loadJob?.cancel()
        _state.value = ShopUiState.Loading
        loadJob = viewModelScope.launch {
            try {
                val id = profileRepository.initialize().id
                if (generation != loadGeneration) return@launch
                userId = id
                var reconciled = false
                combine(
                    shopRepository.observeShop(id),
                    observeWallet(id),
                ) { shop, balance -> shop to balance }
                    .collect { (shop, balance) ->
                        if (generation != loadGeneration) return@collect
                        loaded = true
                        lastShop = shop
                        lastWallet = balance
                        _lastConfirmedShop.value = shop
                        publish()
                        if (shouldReconcile && !reconciled) {
                            reconciled = true
                            val pending = pendingOperation()
                            if (pending != null && !purchaseBusy) {
                                startPurchase(id, pending.first, pending.second)
                            }
                        }
                    }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Throwable) {
                if (generation != loadGeneration) return@launch
                loaded = false
                lastShop = null
                pendingOperation()?.let { _purchaseState.value = ShopPurchaseState.Checking(it.first) }
                _state.value = ShopUiState.Error
            }
        }
    }

    private fun publish() {
        val shop = lastShop
        if (!loaded || shop == null) return
        if (_state.value is ShopUiState.Error && !loaded) return
        if (shop.items.isEmpty() && shop.inventory.isEmpty()) {
            _state.value = ShopUiState.Empty(lastWallet)
            return
        }
        _state.value = ShopUiState.Content(
            balance = shop.balance,
            items = shop.items,
            inventory = shop.inventory,
            equipment = shop.equipment,
            busyItemId = busyItemId,
            busyAction = busyAction,
            message = message,
            pendingPurchase = pendingOperation() != null,
            selectedCategory = selectedCategory(),
        )
    }

    private fun pendingOperation(): Pair<String, String>? {
        val item = savedStateHandle.get<String>(KEY_ITEM) ?: return null
        val operation = savedStateHandle.get<String>(KEY_OP) ?: return null
        if (item.isBlank() || operation.isBlank()) return null
        return item to operation
    }

    private fun startPurchase(id: String, itemId: String, operationId: String) {
        purchaseBusy = true
        busyItemId = itemId
        busyAction = ACTION_BUY
        publish()
        val generation = loadGeneration
        viewModelScope.launch {
            try {
                val result = purchaseItem(id, itemId, operationId)
                message = ShopMessages.forPurchase(result, itemName(itemId))
                if (result.isDefinite()) {
                    clearPending()
                    _purchaseState.value = ShopPurchaseState.Resolved(itemId, result)
                }
                if (result is PurchaseResult.Purchased) {
                    sounds.play(SoundEffect.PURCHASE)
                    character.onPurchased(result.transactionId)
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Throwable) {
                message = ShopMessages.ACTION_ERROR
                _purchaseState.value = ShopPurchaseState.Checking(itemId)
            } finally {
                purchaseBusy = false
                busyItemId = null
                busyAction = null
                if (generation == loadGeneration && loaded) {
                    publish()
                }
            }
        }
    }

    @OptIn(ExperimentalUuidApi::class)
    private fun newOperation(itemId: String): String {
        val created = Uuid.random().toString()
        savedStateHandle[KEY_ITEM] = itemId
        savedStateHandle[KEY_OP] = created
        return created
    }

    private fun clearPending() {
        savedStateHandle.remove<String>(KEY_ITEM)
        savedStateHandle.remove<String>(KEY_OP)
    }

    private fun selectedCategory(): ShopCategory {
        val raw = savedStateHandle.get<String>(KEY_CATEGORY) ?: return ShopCategory.ALL
        return runCatching { ShopCategory.valueOf(raw) }.getOrDefault(ShopCategory.ALL)
    }

    private fun itemName(itemId: String): String {
        val shop = lastShop ?: return itemId
        return shop.items.firstOrNull { it.id == itemId }?.name
            ?: shop.inventory.firstOrNull { it.itemId == itemId }?.name
            ?: itemId
    }

    private fun PurchaseResult.isDefinite(): Boolean = when (this) {
        is PurchaseResult.Purchased,
        is PurchaseResult.AlreadyPurchased,
        PurchaseResult.AlreadyOwned,
        is PurchaseResult.InsufficientFunds,
        PurchaseResult.InvalidItem,
        PurchaseResult.InvalidOperation,
        -> true
    }

    companion object {
        const val KEY_ITEM = "shop_pending_item"
        const val KEY_OP = "shop_pending_operation"
        const val KEY_CATEGORY = "shop_category"
        const val ACTION_BUY = "buy"
    }
}
