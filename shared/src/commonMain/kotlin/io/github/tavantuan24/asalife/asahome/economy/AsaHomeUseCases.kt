package io.github.tavantuan24.asalife.asahome.economy

import io.github.tavantuan24.asalife.asahome.catalog.AsaHomeCatalog
import io.github.tavantuan24.asalife.asahome.catalog.HomeCatalog
import io.github.tavantuan24.asalife.asahome.projects.HomeUnlocks
import kotlin.time.Clock
import kotlinx.coroutines.flow.Flow

typealias EpochMillisClock = () -> Long

private val systemClock: EpochMillisClock = { Clock.System.now().toEpochMilliseconds() }

/** Shared purchase flow: operationId check → atomic commit → replay matching. */
private suspend fun purchase(
    repository: AsaHomeEconomyRepository,
    userId: String,
    operationId: String,
    now: Long,
    kind: HomePurchaseKind,
    itemId: String,
    quantity: Long,
    decide: (HomeEconomyState) -> PurchaseDecision,
): HomePurchaseResult {
    if (!OperationIds.isValid(operationId)) return HomePurchaseResult.InvalidOperation
    return when (val outcome = repository.commitPurchase(userId, operationId, now, decide)) {
        is CommitOutcome.Committed -> HomePurchaseResult.Purchased(outcome.record)
        is CommitOutcome.Rejected -> outcome.result
        is CommitOutcome.Replayed -> {
            val r = outcome.record
            if (r.userId == userId && r.kind == kind && r.itemId == itemId && r.quantity == quantity) {
                HomePurchaseResult.AlreadyPurchased(r)
            } else {
                HomePurchaseResult.InvalidOperation
            }
        }
    }
}

/** Grants the free Starter Room on first AsaHome open (invariant I5); safe to call every time. */
class EnsureStarterHomeUseCase(
    private val repository: AsaHomeEconomyRepository,
    private val catalog: HomeCatalog = AsaHomeCatalog.default,
    private val clock: EpochMillisClock = systemClock,
) {
    suspend operator fun invoke(userId: String) {
        val starter = catalog.houses.first { it.isFree }
        val room = catalog.rooms(starter.id).first { it.unlockedByDefault }
        repository.ensureStarterHome(userId, starter.id, room.roomId, clock())
    }
}

class BuyHouseUseCase(
    private val repository: AsaHomeEconomyRepository,
    private val rules: HomeEconomyRules = HomeEconomyRules(AsaHomeCatalog.default),
    private val clock: EpochMillisClock = systemClock,
) {
    suspend operator fun invoke(userId: String, houseId: String, operationId: String): HomePurchaseResult =
        purchase(repository, userId, operationId, clock(), HomePurchaseKind.HOUSE, houseId, 1) { state ->
            rules.decideHouse(state, houseId)
        }
}

class BuyFurnitureUseCase(
    private val repository: AsaHomeEconomyRepository,
    private val rules: HomeEconomyRules = HomeEconomyRules(AsaHomeCatalog.default),
    private val clock: EpochMillisClock = systemClock,
) {
    suspend operator fun invoke(userId: String, furnitureId: String, quantity: Long, operationId: String): HomePurchaseResult {
        if (quantity <= 0L) return HomePurchaseResult.InvalidOperation
        return purchase(repository, userId, operationId, clock(), HomePurchaseKind.FURNITURE, furnitureId, quantity) { state ->
            rules.decideFurniture(state, furnitureId, quantity)
        }
    }
}

/** Pays the project cost and creates an ACTIVE project whose record id is the operationId. */
class StartProjectUseCase(
    private val repository: AsaHomeEconomyRepository,
    private val rules: HomeEconomyRules = HomeEconomyRules(AsaHomeCatalog.default),
    private val clock: EpochMillisClock = systemClock,
) {
    suspend operator fun invoke(userId: String, projectId: String, operationId: String): HomePurchaseResult =
        purchase(repository, userId, operationId, clock(), HomePurchaseKind.PROJECT, projectId, 1) { state ->
            rules.decideProjectStart(state, projectId, projectRecordId = operationId)
        }
}

sealed interface CompleteProjectResult {
    data class Completed(val projectRecordId: String, val projectDefId: String, val completedAt: Long) : CompleteProjectResult
    data class AlreadyCompleted(val projectRecordId: String) : CompleteProjectResult
    data class NotReady(val readyAt: Long, val remainingMillis: Long) : CompleteProjectResult
    data object NotFound : CompleteProjectResult
    data object Cancelled : CompleteProjectResult
}

/** Finishes an ACTIVE project once its build time has passed. Effects are derived ([HomeUnlocks]). */
class CompleteProjectUseCase(
    private val repository: AsaHomeEconomyRepository,
    private val catalog: HomeCatalog = AsaHomeCatalog.default,
    private val clock: EpochMillisClock = systemClock,
) {
    suspend operator fun invoke(userId: String, projectRecordId: String): CompleteProjectResult {
        val state = repository.loadState(userId)
        val record = state.projects.firstOrNull { it.id == projectRecordId } ?: return CompleteProjectResult.NotFound
        when (record.status) {
            ProjectStatus.COMPLETED -> return CompleteProjectResult.AlreadyCompleted(record.id)
            ProjectStatus.CANCELLED -> return CompleteProjectResult.Cancelled
            ProjectStatus.ACTIVE -> Unit
        }
        val def = catalog.project(record.projectDefId) ?: return CompleteProjectResult.NotFound
        val now = clock()
        val readyAt = record.startedAt + def.durationMillis
        if (now < readyAt) return CompleteProjectResult.NotReady(readyAt, readyAt - now)
        return if (repository.completeProject(userId, record.id, now)) {
            CompleteProjectResult.Completed(record.id, record.projectDefId, now)
        } else {
            // Lost a race with another completion: report the final state.
            val after = repository.loadState(userId).projects.firstOrNull { it.id == record.id }
            if (after?.status == ProjectStatus.COMPLETED) CompleteProjectResult.AlreadyCompleted(record.id) else CompleteProjectResult.NotFound
        }
    }
}

sealed interface SelectHouseResult {
    data class Selected(val houseId: String, val roomId: String) : SelectHouseResult
    data object HouseNotOwned : SelectHouseResult
    data object UnknownRoom : SelectHouseResult
    data object RoomLocked : SelectHouseResult
}

class SelectActiveHouseUseCase(
    private val repository: AsaHomeEconomyRepository,
    private val catalog: HomeCatalog = AsaHomeCatalog.default,
    private val clock: EpochMillisClock = systemClock,
) {
    /** [roomId] null picks the first unlocked room of the house. */
    suspend operator fun invoke(userId: String, houseId: String, roomId: String? = null): SelectHouseResult {
        val state = repository.loadState(userId)
        if (houseId !in state.ownedHouses || catalog.house(houseId) == null) return SelectHouseResult.HouseNotOwned
        val unlocks = HomeUnlocks(catalog, state.completedProjectIds)
        val room = if (roomId == null) {
            unlocks.unlockedRooms(houseId).firstOrNull() ?: return SelectHouseResult.UnknownRoom
        } else {
            val r = catalog.room(houseId, roomId) ?: return SelectHouseResult.UnknownRoom
            if (!unlocks.isRoomUnlocked(r)) return SelectHouseResult.RoomLocked
            r
        }
        repository.setActiveHouse(userId, houseId, room.roomId, clock())
        return SelectHouseResult.Selected(houseId, room.roomId)
    }
}

class ObserveHomePurchaseHistoryUseCase(private val repository: AsaHomeEconomyRepository) {
    operator fun invoke(userId: String): Flow<List<HomePurchaseRecord>> = repository.observePurchaseHistory(userId)
}
