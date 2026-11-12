package io.github.tavantuan24.asalife.feature.inventory

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.tavantuan24.asalife.art.AsaReactionPhase
import io.github.tavantuan24.asalife.domain.model.CompanionEquipment
import io.github.tavantuan24.asalife.domain.model.ConsumeResult
import io.github.tavantuan24.asalife.domain.model.EquipResult
import io.github.tavantuan24.asalife.domain.model.ShopSnapshot
import io.github.tavantuan24.asalife.domain.repository.ProfileRepository
import io.github.tavantuan24.asalife.domain.repository.ShopRepository
import io.github.tavantuan24.asalife.domain.usecase.ConsumeItemUseCase
import io.github.tavantuan24.asalife.domain.usecase.EquipItemUseCase
import io.github.tavantuan24.asalife.feature.home.AsaInteractionController
import io.github.tavantuan24.asalife.feature.home.AsaPresentationState
import io.github.tavantuan24.asalife.feature.home.AsaSurface
import io.github.tavantuan24.asalife.feature.shop.ShopCategory
import kotlin.coroutines.cancellation.CancellationException
import kotlin.uuid.ExperimentalUuidApi
import kotlin.uuid.Uuid
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class InventoryViewModel(
    private val profileRepository: ProfileRepository,
    private val shopRepository: ShopRepository,
    private val equipItem: EquipItemUseCase,
    private val consumeItem: ConsumeItemUseCase,
    private val characterController: AsaInteractionController,
    private val timeChanges: Flow<Unit>,
    private val savedStateHandle: SavedStateHandle,
) : ViewModel() {
    private val _state = MutableStateFlow<InventoryUiState>(InventoryUiState.Loading)
    val state: StateFlow<InventoryUiState> = _state.asStateFlow()
    val character: StateFlow<AsaPresentationState> = characterController.state
    private val _mutationsBlocked = MutableStateFlow(false)

    /** True while a use is busy, unconfirmed or still animating, including during reloads. */
    val mutationsBlocked: StateFlow<Boolean> = _mutationsBlocked.asStateFlow()
    private val _lastConfirmedShop = MutableStateFlow<ShopSnapshot?>(null)

    /** Display-only fallback while a read fails. */
    val lastConfirmedShop: StateFlow<ShopSnapshot?> = _lastConfirmedShop.asStateFlow()

    private var loadJob: Job? = null
    private var visibleJob: Job? = null
    private var loadGeneration = 0
    private var userId: String? = null
    private var loaded = false
    private var consumeBusy = false
    private var equipBusy = false
    private var busyItemId: String? = null
    private var busyAction: String? = null
    private var notice: InventoryNotice? = null
    private var lastShop: ShopSnapshot? = null
    private var reconcileRequested = false
    private var eating = false

    init {
        viewModelScope.launch {
            characterController.state.collect { presentation ->
                eating = presentation.animation.phase == AsaReactionPhase.EATING
                publish()
            }
        }
        load()
    }

    fun onResume() {
        if (visibleJob?.isActive == true) return
        visibleJob = viewModelScope.launch {
            characterController.runVisible(AsaSurface.INVENTORY, timeChanges)
        }
    }

    fun onPause() {
        visibleJob?.cancel()
        visibleJob = null
    }

    fun onTapAsa() {
        characterController.onTap()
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
            changed = true
        }
        syncBlocked()
        if (changed) publish()
    }

    fun retry() {
        if (_state.value is InventoryUiState.Loading || consumeBusy || equipBusy) return
        reconcileRequested = pendingOperation() != null
        loaded = false
        lastShop = null
        load()
    }

    fun consume(itemId: String) {
        if (consumeBusy || equipBusy || !loaded || eating || pendingOperation() != null) return
        val id = userId ?: return
        val operationId = newOperation(itemId)
        startConsume(id, itemId, operationId, replay = false)
    }

    fun equip(itemId: String) {
        if (consumeBusy || equipBusy || !loaded || pendingOperation() != null || eating) return
        val id = userId ?: return
        equipBusy = true
        busyItemId = itemId
        busyAction = ACTION_EQUIP
        publish()
        val generation = loadGeneration
        viewModelScope.launch {
            try {
                val result = equipItem(id, itemId)
                notice = noticeForEquip(result, itemName(itemId))
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Throwable) {
                notice = InventoryNotice(InventoryNoticeKind.ACTION_ERROR, itemName(itemId))
            } finally {
                equipBusy = false
                busyItemId = null
                busyAction = null
                syncBlocked()
                if (generation == loadGeneration && loaded) publish()
            }
        }
    }

    private fun load() {
        val generation = ++loadGeneration
        val shouldReconcile = reconcileRequested
        reconcileRequested = false
        loadJob?.cancel()
        syncBlocked()
        _state.value = InventoryUiState.Loading
        loadJob = viewModelScope.launch {
            try {
                val id = profileRepository.initialize().id
                if (generation != loadGeneration) return@launch
                userId = id
                var reconciled = false
                shopRepository.observeShop(id).collect { shop ->
                    if (generation != loadGeneration) return@collect
                    loaded = true
                    lastShop = shop
                    _lastConfirmedShop.value = shop
                    publish()
                    if (shouldReconcile && !reconciled) {
                        reconciled = true
                        val pending = pendingOperation()
                        if (pending != null && !consumeBusy) {
                            startConsume(id, pending.first, pending.second, replay = true)
                        }
                    }
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Throwable) {
                if (generation != loadGeneration) return@launch
                loaded = false
                lastShop = null
                syncBlocked()
                _state.value = InventoryUiState.Error(pendingOperation() != null)
            }
        }
    }

    private fun syncBlocked() {
        _mutationsBlocked.value = consumeBusy || equipBusy || eating || pendingOperation() != null
    }

    private fun publish() {
        syncBlocked()
        if (!loaded) return
        val shop = lastShop ?: return
        val pending = pendingOperation() != null
        if (shop.inventory.isEmpty()) {
            _state.value = InventoryUiState.Empty(
                equipment = shop.equipment,
                message = notice,
                pendingConsumption = pending,
                eating = eating,
                balance = shop.balance,
            )
            return
        }
        _state.value = InventoryUiState.Content(
            balance = shop.balance,
            inventory = shop.inventory,
            equipment = shop.equipment,
            busyItemId = busyItemId,
            busyAction = busyAction,
            message = notice,
            pendingConsumption = pending,
            selectedCategory = selectedCategory(),
            eating = eating,
        )
    }

    private fun startConsume(id: String, itemId: String, operationId: String, replay: Boolean) {
        consumeBusy = true
        busyItemId = itemId
        busyAction = ACTION_CONSUME
        publish()
        val generation = loadGeneration
        val assetKey = itemAsset(itemId)
        viewModelScope.launch {
            try {
                val result = consumeItem(id, itemId, operationId)
                notice = noticeForConsume(result, itemName(itemId))
                if (result.isDefinite()) {
                    clearPending()
                }
                if (result is ConsumeResult.Consumed && assetKey != null) {
                    characterController.onConsumed(operationId, assetKey)
                    eating = characterController.state.value.animation.phase == AsaReactionPhase.EATING
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Throwable) {
                notice = InventoryNotice(InventoryNoticeKind.ACTION_ERROR, itemName(itemId))
            } finally {
                consumeBusy = false
                busyItemId = null
                busyAction = null
                syncBlocked()
                if (generation == loadGeneration && loaded) publish()
            }
        }
    }

    private fun ConsumeResult.isDefinite(): Boolean = true

    private fun noticeForConsume(result: ConsumeResult, name: String): InventoryNotice = when (result) {
        is ConsumeResult.Consumed, is ConsumeResult.AlreadyConsumed -> InventoryNotice(InventoryNoticeKind.CONSUMED, name)
        ConsumeResult.OutOfStock -> InventoryNotice(InventoryNoticeKind.OUT_OF_STOCK, name)
        ConsumeResult.NotConsumable -> InventoryNotice(InventoryNoticeKind.NOT_CONSUMABLE, name)
        ConsumeResult.InvalidItem -> InventoryNotice(InventoryNoticeKind.INVALID_ITEM, name)
        ConsumeResult.InvalidOperation -> InventoryNotice(InventoryNoticeKind.INVALID_OPERATION, name)
    }

    private fun noticeForEquip(result: EquipResult, name: String): InventoryNotice = when (result) {
        EquipResult.Equipped, EquipResult.AlreadyEquipped, EquipResult.Removed ->
            InventoryNotice(InventoryNoticeKind.EQUIPPED, name)
        EquipResult.NotOwned -> InventoryNotice(InventoryNoticeKind.NOT_OWNED, name)
        EquipResult.UnsupportedSlot -> InventoryNotice(InventoryNoticeKind.UNSUPPORTED, name)
        EquipResult.InvalidItem -> InventoryNotice(InventoryNoticeKind.INVALID_ITEM, name)
    }

    @OptIn(ExperimentalUuidApi::class)
    private fun newOperation(itemId: String): String {
        val created = Uuid.random().toString()
        savedStateHandle[KEY_ITEM] = itemId
        savedStateHandle[KEY_OP] = created
        return created
    }

    private fun pendingOperation(): Pair<String, String>? {
        val item = savedStateHandle.get<String>(KEY_ITEM) ?: return null
        val operation = savedStateHandle.get<String>(KEY_OP) ?: return null
        if (item.isBlank() || operation.isBlank()) return null
        return item to operation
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
        return shop.inventory.firstOrNull { it.itemId == itemId }?.name
            ?: shop.items.firstOrNull { it.id == itemId }?.name
            ?: itemId
    }

    private fun itemAsset(itemId: String): String? {
        val shop = lastShop ?: return null
        return shop.inventory.firstOrNull { it.itemId == itemId }?.assetKey
            ?: shop.items.firstOrNull { it.id == itemId }?.assetKey
    }

    companion object {
        const val KEY_ITEM = "inventory_pending_item"
        const val KEY_OP = "inventory_pending_operation"
        const val KEY_CATEGORY = "inventory_category"
        const val ACTION_CONSUME = "consume"
        const val ACTION_EQUIP = "equip"
    }
}
