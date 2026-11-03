package io.github.tavantuan24.asalife.feature.shop

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.tavantuan24.asalife.domain.model.PurchaseResult
import io.github.tavantuan24.asalife.domain.model.ShopSnapshot
import io.github.tavantuan24.asalife.domain.repository.ProfileRepository
import io.github.tavantuan24.asalife.domain.repository.ShopRepository
import io.github.tavantuan24.asalife.domain.usecase.EquipItemUseCase
import io.github.tavantuan24.asalife.domain.usecase.ObserveWalletUseCase
import io.github.tavantuan24.asalife.domain.usecase.PurchaseItemUseCase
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
    private val equipItem: EquipItemUseCase,
    private val observeWallet: ObserveWalletUseCase,
    private val savedStateHandle: SavedStateHandle,
) : ViewModel() {
    private val _state = MutableStateFlow<ShopUiState>(ShopUiState.Loading)
    val state: StateFlow<ShopUiState> = _state.asStateFlow()

    private var loadJob: Job? = null
    private var userId: String? = null
    private var purchaseBusy = false
    private var equipBusy = false
    private var busyItemId: String? = null
    private var busyAction: String? = null
    private var message: String? = null
    private var lastShop: ShopSnapshot? = null
    private var lastWallet: Long = 0L
    private var loaded = false
    private var autoReconciledOp: String? = null

    init {
        load()
    }

    fun retry() {
        if (_state.value is ShopUiState.Loading || purchaseBusy || equipBusy) return
        val pendingItem = savedStateHandle.get<String>(KEY_ITEM)
        val pendingOp = savedStateHandle.get<String>(KEY_OP)
        if (pendingItem != null && pendingOp != null && userId != null && loaded) {
            buy(pendingItem)
            return
        }
        loaded = false
        message = null
        userId = null
        load()
    }

    fun buy(itemId: String) {
        if (purchaseBusy || equipBusy) return
        val id = userId ?: return
        if (!loaded) return
        val operationId = operationFor(itemId)
        if (operationId == null) {
            val pendingItem = savedStateHandle.get<String>(KEY_ITEM) ?: return
            val pendingOp = savedStateHandle.get<String>(KEY_OP) ?: return
            startPurchase(id, pendingItem, pendingOp)
            return
        }
        startPurchase(id, itemId, operationId)
    }

    fun equip(itemId: String) {
        if (purchaseBusy || equipBusy) return
        val id = userId ?: return
        if (!loaded) return
        equipBusy = true
        busyItemId = itemId
        busyAction = ACTION_EQUIP
        publish()
        viewModelScope.launch {
            try {
                val result = equipItem(id, itemId)
                message = ShopMessages.forEquip(result, itemName(itemId))
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Throwable) {
                message = ShopMessages.ACTION_ERROR
            } finally {
                equipBusy = false
                busyItemId = null
                busyAction = null
                publish()
            }
        }
    }

    private fun load() {
        loadJob?.cancel()
        _state.value = ShopUiState.Loading
        loadJob = viewModelScope.launch {
            try {
                val id = profileRepository.initialize().id
                userId = id
                combine(
                    shopRepository.observeShop(id),
                    observeWallet(id),
                ) { shop, balance -> shop to balance }
                    .collect { (shop, balance) ->
                        loaded = true
                        lastShop = shop
                        lastWallet = balance
                        maybeReconcilePending()
                        publish()
                    }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Throwable) {
                _state.value = ShopUiState.Error
            }
        }
    }

    private fun publish() {
        val shop = lastShop
        if (!loaded || shop == null) return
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
        )
    }

    private fun maybeReconcilePending() {
        if (purchaseBusy || equipBusy || !loaded || userId == null) return
        val pending = pendingOperation() ?: return
        if (pending.second == autoReconciledOp) return
        autoReconciledOp = pending.second
        buy(pending.first)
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
        viewModelScope.launch {
            try {
                val result = purchaseItem(id, itemId, operationId)
                message = ShopMessages.forPurchase(result, itemName(itemId))
                if (result.isDefinite()) {
                    clearPending()
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Throwable) {
                message = ShopMessages.ACTION_ERROR
            } finally {
                purchaseBusy = false
                busyItemId = null
                busyAction = null
                publish()
            }
        }
    }

    @OptIn(ExperimentalUuidApi::class)
    private fun operationFor(itemId: String): String? {
        val pendingItem = savedStateHandle.get<String>(KEY_ITEM)
        val pendingOp = savedStateHandle.get<String>(KEY_OP)
        if (pendingItem != null && pendingOp != null) {
            return if (pendingItem == itemId) pendingOp else null
        }
        val created = Uuid.random().toString()
        savedStateHandle[KEY_ITEM] = itemId
        savedStateHandle[KEY_OP] = created
        return created
    }

    private fun clearPending() {
        savedStateHandle.remove<String>(KEY_ITEM)
        savedStateHandle.remove<String>(KEY_OP)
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
        const val ACTION_BUY = "buy"
        const val ACTION_EQUIP = "equip"
    }
}
