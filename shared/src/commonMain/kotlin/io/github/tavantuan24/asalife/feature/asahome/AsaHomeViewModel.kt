package io.github.tavantuan24.asalife.feature.asahome

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.tavantuan24.asalife.asahome.ApplyStyleResult
import io.github.tavantuan24.asalife.asahome.AsaHomeFeature
import io.github.tavantuan24.asalife.asahome.catalog.FurnitureDef
import io.github.tavantuan24.asalife.asahome.catalog.HouseDef
import io.github.tavantuan24.asalife.asahome.catalog.StyleDef
import io.github.tavantuan24.asalife.asahome.catalog.StyleSurface
import io.github.tavantuan24.asalife.asahome.data.HomeProjectStatus
import io.github.tavantuan24.asalife.asahome.data.SeedResult
import io.github.tavantuan24.asalife.asahome.economy.CompleteProjectResult
import io.github.tavantuan24.asalife.asahome.economy.HomePurchaseResult
import io.github.tavantuan24.asalife.asahome.economy.Offer
import io.github.tavantuan24.asalife.asahome.economy.SelectHouseResult
import io.github.tavantuan24.asalife.asahome.projects.ProjectDef
import io.github.tavantuan24.asalife.asahome.projects.HomeUnlocks
import kotlin.coroutines.cancellation.CancellationException
import kotlin.time.Clock
import kotlin.uuid.ExperimentalUuidApi
import kotlin.uuid.Uuid
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class AsaHomeTab { Houses, Shop, Inventory, Projects, Styles }

data class AsaHomeInventoryRow(val def: FurnitureDef, val quantity: Long, val placed: Long) {
    val stored: Long get() = (quantity - placed).coerceAtLeast(0L)
}

data class AsaHomeProjectRow(val offer: Offer<ProjectDef>, val recordId: String?, val remainingMinutes: Long)

data class AsaHomeStyleRow(val style: StyleDef, val unlocked: Boolean, val applied: Boolean)

/** Result of the last action, rendered as a status message (text resolved in the UI). */
sealed interface AsaHomeNotice {
    data class Bought(val name: String) : AsaHomeNotice
    data class Insufficient(val missing: Long) : AsaHomeNotice
    data class Locked(val reason: HomePurchaseResult) : AsaHomeNotice
    data class Selected(val name: String) : AsaHomeNotice
    data class ProjectStarted(val name: String) : AsaHomeNotice
    data class ProjectDone(val name: String) : AsaHomeNotice
    data class ProjectWait(val minutes: Long) : AsaHomeNotice
    data object StyleApplied : AsaHomeNotice
    data object Failed : AsaHomeNotice
}

data class AsaHomeRoomChoice(
    val roomId: String,
    val name: String,
    val unlocked: Boolean,
    val active: Boolean,
)

data class AsaHomeUiState(
    val loading: Boolean = true,
    val failed: Boolean = false,
    val tab: AsaHomeTab = AsaHomeTab.Houses,
    val balance: Long = 0L,
    val activeHouseId: String? = null,
    val activeRoomId: String? = null,
    val rooms: List<AsaHomeRoomChoice> = emptyList(),
    val houses: List<Offer<HouseDef>> = emptyList(),
    val shop: List<Offer<FurnitureDef>> = emptyList(),
    val inventory: List<AsaHomeInventoryRow> = emptyList(),
    val projects: List<AsaHomeProjectRow> = emptyList(),
    val styles: List<AsaHomeStyleRow> = emptyList(),
    val busy: Boolean = false,
    val notice: AsaHomeNotice? = null,
)

/**
 * AsaHome hub: houses, furniture shop, inventory, renovation projects and room styles. Every write goes
 * through the economy use cases (one wallet, atomic purchase); this class only orchestrates and refreshes.
 */
@OptIn(ExperimentalUuidApi::class)
class AsaHomeViewModel(
    private val feature: AsaHomeFeature,
    initialTab: AsaHomeTab = AsaHomeTab.Houses,
    private val now: () -> Long = { Clock.System.now().toEpochMilliseconds() },
    private val newOperationId: () -> String = { Uuid.random().toString() },
) : ViewModel() {
    private val mutable = MutableStateFlow(AsaHomeUiState(tab = initialTab))
    val state: StateFlow<AsaHomeUiState> = mutable.asStateFlow()

    init {
        refresh()
    }

    fun selectTab(tab: AsaHomeTab) = mutable.update { it.copy(tab = tab) }

    fun dismissNotice() = mutable.update { it.copy(notice = null) }

    fun refresh() {
        viewModelScope.launch { reload() }
    }

    private suspend fun reload() {
        try {
            if (feature.ensureReady() !is SeedResult.Ready) {
                mutable.update { it.copy(loading = false, failed = true) }
                return
            }
            val uid = feature.userId()
            val econ = feature.stateLoader.load(uid)
            val catalog = feature.catalog
            val houseId = econ.activeHouseId
            val roomId = econ.activeRoomId
            val inventory = feature.furniture.inventory(uid)
                .filter { it.quantity > 0L }
                .mapNotNull { row -> catalog.furniture(row.furnitureId)?.let { AsaHomeInventoryRow(it, row.quantity, row.placed) } }
                .sortedBy { it.def.name }
            val projects = if (houseId == null) emptyList() else feature.rules.projectOffers(econ, houseId).map { offer ->
                val record = econ.projects.firstOrNull { it.projectDefId == offer.item.id && it.status == HomeProjectStatus.ACTIVE }
                val remaining = record?.let { ((it.startedAt + offer.item.durationMillis - now()).coerceAtLeast(0L) + 59_999L) / 60_000L } ?: 0L
                AsaHomeProjectRow(offer, record?.id, remaining)
            }
            val unlocks = HomeUnlocks(catalog, econ.completedProjectIds)
            val rooms = if (houseId == null) emptyList() else catalog.rooms(houseId).map { room ->
                AsaHomeRoomChoice(room.roomId, room.name, unlocks.isRoomUnlocked(room), room.roomId == roomId)
            }
            val styles = if (houseId == null || roomId == null) emptyList() else {
                val room = catalog.room(houseId, roomId)
                val look = feature.home.appearances(uid, houseId).firstOrNull { it.roomId == roomId }
                val wall = look?.wallStyleId ?: room?.defaultWallStyleId
                val floor = look?.floorStyleId ?: room?.defaultFloorStyleId
                catalog.styles.map { style ->
                    val applied = if (style.surface == StyleSurface.WALL) style.id == wall else style.id == floor
                    AsaHomeStyleRow(style, unlocks.isStyleUnlocked(houseId, style.id), applied)
                }
            }
            mutable.update {
                it.copy(
                    loading = false,
                    failed = false,
                    balance = econ.balance,
                    activeHouseId = houseId,
                    activeRoomId = roomId,
                    rooms = rooms,
                    houses = feature.rules.houseOffers(econ),
                    shop = feature.rules.furnitureOffers(econ),
                    inventory = inventory,
                    projects = projects,
                    styles = styles,
                )
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            mutable.update { it.copy(loading = false, failed = true) }
        }
    }

    fun buyHouse(houseId: String) = act {
        val name = feature.catalog.house(houseId)?.name.orEmpty()
        purchaseNotice(feature.buyHouse(feature.userId(), houseId, newOperationId()), name)
    }

    fun selectHouse(houseId: String) = act {
        when (feature.selectHouse(feature.userId(), houseId)) {
            is SelectHouseResult.Selected -> AsaHomeNotice.Selected(feature.catalog.house(houseId)?.name.orEmpty())
            else -> AsaHomeNotice.Failed
        }
    }

    fun selectRoom(roomId: String) = act {
        val houseId = state.value.activeHouseId ?: return@act AsaHomeNotice.Failed
        val name = feature.catalog.room(houseId, roomId)?.name.orEmpty()
        when (feature.selectHouse(feature.userId(), houseId, roomId)) {
            is SelectHouseResult.Selected -> AsaHomeNotice.Selected(name)
            is SelectHouseResult.RoomLocked -> AsaHomeNotice.Failed
            else -> AsaHomeNotice.Failed
        }
    }

    fun buyFurniture(furnitureId: String) = act {
        val name = feature.catalog.furniture(furnitureId)?.name.orEmpty()
        purchaseNotice(feature.buyFurniture(feature.userId(), furnitureId, 1L, newOperationId()), name)
    }

    fun startProject(projectId: String) = act {
        val name = feature.catalog.project(projectId)?.name.orEmpty()
        when (val result = feature.startProject(feature.userId(), projectId, newOperationId())) {
            is HomePurchaseResult.Purchased, is HomePurchaseResult.AlreadyPurchased -> AsaHomeNotice.ProjectStarted(name)
            else -> purchaseNotice(result, name)
        }
    }

    fun completeProject(recordId: String) = act {
        when (val result = feature.completeProject(feature.userId(), recordId)) {
            is CompleteProjectResult.Completed -> AsaHomeNotice.ProjectDone(feature.catalog.project(result.projectDefId)?.name.orEmpty())
            is CompleteProjectResult.AlreadyCompleted -> AsaHomeNotice.ProjectDone("")
            is CompleteProjectResult.NotReady -> AsaHomeNotice.ProjectWait((result.remainingMillis + 59_999L) / 60_000L)
            else -> AsaHomeNotice.Failed
        }
    }

    fun applyStyle(styleId: String) = act {
        val s = state.value
        val house = s.activeHouseId
        val room = s.activeRoomId
        if (house == null || room == null) return@act AsaHomeNotice.Failed
        when (feature.applyStyle(feature.userId(), house, room, styleId)) {
            ApplyStyleResult.Applied -> AsaHomeNotice.StyleApplied
            else -> AsaHomeNotice.Failed
        }
    }

    private fun purchaseNotice(result: HomePurchaseResult, name: String): AsaHomeNotice = when (result) {
        is HomePurchaseResult.Purchased, is HomePurchaseResult.AlreadyPurchased -> AsaHomeNotice.Bought(name)
        is HomePurchaseResult.InsufficientFunds -> AsaHomeNotice.Insufficient(result.missing)
        is HomePurchaseResult.Locked, is HomePurchaseResult.TierTooLow, is HomePurchaseResult.NeedsProject,
        is HomePurchaseResult.QuantityCapReached, HomePurchaseResult.AlreadyOwned, HomePurchaseResult.HouseNotOwned,
        -> AsaHomeNotice.Locked(result)
        HomePurchaseResult.InvalidItem, HomePurchaseResult.InvalidOperation -> AsaHomeNotice.Failed
    }

    private fun act(block: suspend () -> AsaHomeNotice) {
        if (mutable.value.busy) return
        mutable.update { it.copy(busy = true, notice = null) }
        viewModelScope.launch {
            val notice = try {
                block()
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                AsaHomeNotice.Failed
            }
            reload()
            mutable.update { it.copy(busy = false, notice = notice) }
        }
    }
}
