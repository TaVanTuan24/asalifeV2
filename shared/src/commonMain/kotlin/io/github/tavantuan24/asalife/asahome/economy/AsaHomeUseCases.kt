package io.github.tavantuan24.asalife.asahome.economy

import io.github.tavantuan24.asalife.asahome.catalog.AsaHomeCatalog
import io.github.tavantuan24.asalife.asahome.catalog.HomeCatalog
import io.github.tavantuan24.asalife.asahome.data.HomeProjectStatus
import io.github.tavantuan24.asalife.asahome.data.HomePurchaseKind
import io.github.tavantuan24.asalife.asahome.data.HomePurchaseRecord
import io.github.tavantuan24.asalife.asahome.data.HomePurchaseRepository
import io.github.tavantuan24.asalife.asahome.data.HomePurchaseRequest
import io.github.tavantuan24.asalife.asahome.data.HomeRepository
import io.github.tavantuan24.asalife.asahome.data.HomeStateRecord
import io.github.tavantuan24.asalife.asahome.projects.HomeUnlocks
import kotlin.time.Clock
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

typealias EpochMillisClock = () -> Long

private val systemClock: EpochMillisClock = { Clock.System.now().toEpochMilliseconds() }

/**
 * Shared purchase flow:
 * 1. canonical operationId, else InvalidOperation (nothing read or written);
 * 2. a known operationId is a replay → straight to the primitive, which answers AlreadyPurchased or
 *    InvalidOperation (the rules would wrongly say "already owned");
 * 3. domain rules on fresh state → reject with a precise reason, or
 * 4. the atomic primitive (debit + grant + audit in one BEGIN IMMEDIATE transaction).
 */
private suspend fun purchase(
    loader: HomeEconomyStateLoader,
    purchases: HomePurchaseRepository,
    userId: String,
    operationId: String,
    replay: HomePurchaseRequest,
    decide: (HomeEconomyState) -> PurchaseDecision,
): HomePurchaseResult {
    if (!OperationIds.isValid(operationId)) return HomePurchaseResult.InvalidOperation
    val state = loader.load(userId)
    if (operationId in state.purchaseOperationIds) return purchases.purchase(replay).toHomePurchaseResult()
    return when (val decision = decide(state)) {
        is PurchaseDecision.Reject -> decision.result
        is PurchaseDecision.Commit -> purchases.purchase(decision.plan.toRequest(userId, operationId)).toHomePurchaseResult()
    }
}

/** Grants the free Starter Room on first AsaHome open (invariant I5); safe to call every time. */
class EnsureStarterHomeUseCase(
    private val home: HomeRepository,
    private val catalog: HomeCatalog = AsaHomeCatalog.default,
) {
    suspend operator fun invoke(userId: String): HomeStateRecord? =
        home.ensureStarterHome(userId, catalog.houses.first { it.isFree }.id)
}

class BuyHouseUseCase(
    private val loader: HomeEconomyStateLoader,
    private val purchases: HomePurchaseRepository,
    private val rules: HomeEconomyRules = HomeEconomyRules(AsaHomeCatalog.default),
) {
    suspend operator fun invoke(userId: String, houseId: String, operationId: String): HomePurchaseResult =
        purchase(loader, purchases, userId, operationId, HomePurchaseRequest(userId, operationId, HomePurchaseKind.HOUSE, houseId)) {
            rules.decideHouse(it, houseId)
        }
}

class BuyFurnitureUseCase(
    private val loader: HomeEconomyStateLoader,
    private val purchases: HomePurchaseRepository,
    private val rules: HomeEconomyRules = HomeEconomyRules(AsaHomeCatalog.default),
) {
    suspend operator fun invoke(userId: String, furnitureId: String, quantity: Long, operationId: String): HomePurchaseResult {
        if (quantity <= 0L) return HomePurchaseResult.InvalidOperation
        val replay = HomePurchaseRequest(userId, operationId, HomePurchaseKind.FURNITURE, furnitureId, quantity)
        return purchase(loader, purchases, userId, operationId, replay) { rules.decideFurniture(it, furnitureId, quantity) }
    }
}

/** Pays the project cost; persistence creates an ACTIVE project whose row id is the operationId. */
class StartProjectUseCase(
    private val loader: HomeEconomyStateLoader,
    private val purchases: HomePurchaseRepository,
    private val rules: HomeEconomyRules = HomeEconomyRules(AsaHomeCatalog.default),
) {
    suspend operator fun invoke(userId: String, projectId: String, operationId: String): HomePurchaseResult {
        val def = rules.catalog.project(projectId)
        val replay = HomePurchaseRequest(
            userId, operationId, HomePurchaseKind.PROJECT, projectId, 1L, unitPrice = def?.cost, targetHouseId = def?.houseId,
        )
        return purchase(loader, purchases, userId, operationId, replay) { rules.decideProjectStart(it, projectId) }
    }
}

sealed interface CompleteProjectResult {
    data class Completed(val projectRecordId: String, val projectDefId: String) : CompleteProjectResult
    data class AlreadyCompleted(val projectRecordId: String) : CompleteProjectResult
    data class NotReady(val readyAt: Long, val remainingMillis: Long) : CompleteProjectResult
    data object NotFound : CompleteProjectResult
    data object Cancelled : CompleteProjectResult
}

/** Finishes an ACTIVE project once its build time has passed. Effects are derived ([HomeUnlocks]). */
class CompleteProjectUseCase(
    private val home: HomeRepository,
    private val catalog: HomeCatalog = AsaHomeCatalog.default,
    private val clock: EpochMillisClock = systemClock,
) {
    suspend operator fun invoke(userId: String, projectRecordId: String): CompleteProjectResult {
        val record = home.projects(userId).firstOrNull { it.id == projectRecordId } ?: return CompleteProjectResult.NotFound
        when (record.status) {
            HomeProjectStatus.COMPLETED -> return CompleteProjectResult.AlreadyCompleted(record.id)
            HomeProjectStatus.CANCELLED -> return CompleteProjectResult.Cancelled
            HomeProjectStatus.ACTIVE -> Unit
        }
        val def = catalog.project(record.projectDefId) ?: return CompleteProjectResult.NotFound
        val now = clock()
        val readyAt = record.startedAt + def.durationMillis
        if (now < readyAt) return CompleteProjectResult.NotReady(readyAt, readyAt - now)
        if (home.completeProject(userId, record.id)) return CompleteProjectResult.Completed(record.id, record.projectDefId)
        // Lost a race with another completion: report the final state.
        val after = home.projects(userId).firstOrNull { it.id == record.id }
        return if (after?.status == HomeProjectStatus.COMPLETED) CompleteProjectResult.AlreadyCompleted(record.id) else CompleteProjectResult.NotFound
    }
}

sealed interface SelectHouseResult {
    data class Selected(val state: HomeStateRecord) : SelectHouseResult
    data object HouseNotOwned : SelectHouseResult
    data object UnknownRoom : SelectHouseResult
    data object RoomLocked : SelectHouseResult

    /** Persistence refused (e.g. catalog row missing or not seeded). */
    data object Rejected : SelectHouseResult
}

class SelectActiveHouseUseCase(
    private val home: HomeRepository,
    private val catalog: HomeCatalog = AsaHomeCatalog.default,
) {
    /** [roomId] null picks the first unlocked room of the house. */
    suspend operator fun invoke(userId: String, houseId: String, roomId: String? = null): SelectHouseResult {
        if (catalog.house(houseId) == null || home.ownedHouses(userId).none { it.houseId == houseId }) {
            return SelectHouseResult.HouseNotOwned
        }
        val completed = home.projects(userId).filter { it.status == HomeProjectStatus.COMPLETED }.map { it.projectDefId }.toSet()
        val unlocks = HomeUnlocks(catalog, completed)
        val room = if (roomId == null) {
            unlocks.unlockedRooms(houseId).firstOrNull() ?: return SelectHouseResult.UnknownRoom
        } else {
            val r = catalog.room(houseId, roomId) ?: return SelectHouseResult.UnknownRoom
            if (!unlocks.isRoomUnlocked(r)) return SelectHouseResult.RoomLocked
            r
        }
        val state = home.setActive(userId, houseId, room.roomId) ?: return SelectHouseResult.Rejected
        return SelectHouseResult.Selected(state)
    }
}

class ObserveHomePurchaseHistoryUseCase(private val purchases: HomePurchaseRepository) {
    /** Newest first. */
    operator fun invoke(userId: String): Flow<List<HomePurchaseRecord>> =
        purchases.observePurchases(userId).map { rows -> rows.sortedWith(compareByDescending<HomePurchaseRecord> { it.createdAt }.thenByDescending { it.operationId }) }
}
