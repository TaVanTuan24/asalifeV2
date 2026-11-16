package io.github.tavantuan24.asalife.asahome.data.room

import io.github.tavantuan24.asalife.asahome.data.AsaHomeLayers
import io.github.tavantuan24.asalife.asahome.data.FurnitureInventoryRecord
import io.github.tavantuan24.asalife.asahome.data.FurnitureRecord
import io.github.tavantuan24.asalife.asahome.data.FurnitureRepository
import io.github.tavantuan24.asalife.asahome.data.LayoutChange
import io.github.tavantuan24.asalife.asahome.data.LayoutCheckContext
import io.github.tavantuan24.asalife.asahome.data.LayoutRejectReason
import io.github.tavantuan24.asalife.asahome.data.LayoutRejection
import io.github.tavantuan24.asalife.asahome.data.LayoutResult
import io.github.tavantuan24.asalife.asahome.data.LayoutRuleChecker
import io.github.tavantuan24.asalife.asahome.data.PlacementRecord
import io.github.tavantuan24.asalife.asahome.data.RoomGeometryProvider
import io.github.tavantuan24.asalife.asahome.data.RoomRecord
import io.github.tavantuan24.asalife.data.local.AsaLifeDatabase
import io.github.tavantuan24.asalife.data.local.entity.asahome.FurnitureInventoryEntity
import io.github.tavantuan24.asalife.data.local.entity.asahome.HomeMetaEntity
import io.github.tavantuan24.asalife.data.local.entity.asahome.HomeStateEntity
import io.github.tavantuan24.asalife.data.local.inImmediate
import io.github.tavantuan24.asalife.data.local.isCanonicalUuid
import io.github.tavantuan24.asalife.domain.time.TimeEnvironment
import kotlin.coroutines.CoroutineContext
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

class RoomFurnitureRepository(
    private val database: AsaLifeDatabase,
    private val time: TimeEnvironment,
) : FurnitureRepository {
    private val catalog get() = database.asaHomeCatalogDao()
    private val stateDao get() = database.asaHomeStateDao()
    private val furnitureDao get() = database.asaHomeFurnitureDao()

    /**
     * Layout replays (contract §6.1). The v1 schema has no layout-operation table, so replays are
     * remembered for the process lifetime only (bounded). After a restart a replay of an accepted
     * operation gets `stale_revision` instead, which makes the engine resync — never a double write.
     */
    private val replayLock = Mutex()
    private val replays = LinkedHashMap<String, Pair<LayoutChange, LayoutResult>>()

    private fun now(): Long = time.snapshot().instant.toEpochMilliseconds()

    override suspend fun inventory(userId: String): List<FurnitureInventoryRecord> =
        database.inRead {
            toInventory(furnitureDao.inventory(userId), furnitureDao.allPlacements(userId).map { it.furnitureId })
        }

    override fun observeInventory(userId: String): Flow<List<FurnitureInventoryRecord>> =
        combine(furnitureDao.observeInventory(userId), stateDao.observeState(userId)) { rows, _ ->
            toInventory(rows, furnitureDao.allPlacements(userId).map { it.furnitureId })
        }

    override suspend fun placements(userId: String, houseId: String): List<PlacementRecord> =
        furnitureDao.placements(userId, houseId).map { it.toRecord() }

    override fun observePlacements(userId: String, houseId: String): Flow<List<PlacementRecord>> =
        combine(furnitureDao.observePlacements(userId, houseId), stateDao.observeState(userId)) { rows, _ ->
            rows.map { it.toRecord() }
        }

    override suspend fun applyLayout(
        userId: String,
        change: LayoutChange,
        checker: LayoutRuleChecker,
        geometry: RoomGeometryProvider,
    ): LayoutResult {
        if (!change.operationId.isCanonicalUuid()) {
            val revision = stateDao.state(userId)?.layoutRevision ?: 0L
            return reject(change, revision, LayoutRejectReason.INVALID_OPERATION, "operation_id")
        }
        replayLock.withLock {
            replays[replayKey(userId, change.operationId)]?.let { (original, result) ->
                return if (original == change) result else reject(change, result.revision, LayoutRejectReason.INVALID_OPERATION, "operation_reused")
            }
        }
        val caller = currentCoroutineContext()
        val result = database.inImmediate {
            caller.ensureActive()
            applyLocked(userId, change, checker, geometry, caller)
        }
        if (result.accepted) {
            replayLock.withLock {
                replays[replayKey(userId, change.operationId)] = change to result
                while (replays.size > MAX_REPLAYS) replays.remove(replays.keys.first())
            }
        }
        return result
    }

    private suspend fun applyLocked(
        userId: String,
        change: LayoutChange,
        checker: LayoutRuleChecker,
        geometry: RoomGeometryProvider,
        caller: CoroutineContext,
    ): LayoutResult {
        val state = stateDao.state(userId)
            ?: return reject(change, 0L, LayoutRejectReason.INVALID_OPERATION, "no_home")
        val revision = state.layoutRevision
        if (change.baseRevision != revision) return reject(change, revision, LayoutRejectReason.STALE_REVISION)
        val houseId = state.activeHouseId
        if (stateDao.ownedHouse(userId, houseId) == null) {
            return reject(change, revision, LayoutRejectReason.NOT_OWNED, "house")
        }
        val now = now()
        return when (change) {
            is LayoutChange.Place -> place(userId, state, change, checker, geometry, now, caller)
            is LayoutChange.Move -> move(userId, state, change, checker, geometry, now, caller)
            is LayoutChange.Remove -> remove(userId, state, change, now)
        }
    }

    private suspend fun place(
        userId: String,
        state: HomeStateEntity,
        change: LayoutChange.Place,
        checker: LayoutRuleChecker,
        geometry: RoomGeometryProvider,
        now: Long,
        caller: CoroutineContext,
    ): LayoutResult {
        val revision = state.layoutRevision
        val houseId = state.activeHouseId
        val item = catalog.furnitureItem(change.furnitureId)?.toRecord()
            ?: return reject(change, revision, LayoutRejectReason.UNKNOWN_FURNITURE)
        val room = roomOrReject(userId, houseId, change.roomId, geometry) ?: return reject(change, revision, LayoutRejectReason.UNKNOWN_ROOM)
        if (!room.second) return reject(change, revision, LayoutRejectReason.NOT_OWNED, "room_locked")
        val owned = furnitureDao.quantity(userId, item.id) ?: 0L
        if (owned <= 0L) return reject(change, revision, LayoutRejectReason.NOT_OWNED, "furniture")
        if (furnitureDao.placedCount(userId, item.id) >= owned) {
            return reject(change, revision, LayoutRejectReason.QUANTITY_EXCEEDED)
        }
        if (!item.allowsRotation(change.rotation)) return reject(change, revision, LayoutRejectReason.ROTATION_UNSUPPORTED)
        parentProblem(userId, houseId, change.roomId, item, change.parentPlacementId)?.let { return reject(change, revision, it) }
        val candidate = PlacementRecord(
            id = change.operationId,
            userId = userId,
            houseId = houseId,
            roomId = change.roomId,
            furnitureId = item.id,
            gridX = change.x,
            gridY = change.y,
            rotation = change.rotation,
            layer = item.layer,
            parentPlacementId = change.parentPlacementId,
            placedAt = now,
            updatedAt = now,
        )
        val (rejection, warnings) = runChecker(userId, room.first, candidate, item, checker)
        rejection?.let { return reject(change, revision, it) }
        caller.ensureActive()
        furnitureDao.insertPlacement(candidate.toEntity())
        check(stateDao.bumpRevision(userId, revision, now) == 1) { "Layout revision changed inside the transaction" }
        caller.ensureActive()
        return LayoutResult(change.operationId, accepted = true, revision = revision + 1, upserts = listOf(candidate), warnings = warnings)
    }

    private suspend fun move(
        userId: String,
        state: HomeStateEntity,
        change: LayoutChange.Move,
        checker: LayoutRuleChecker,
        geometry: RoomGeometryProvider,
        now: Long,
        caller: CoroutineContext,
    ): LayoutResult {
        val revision = state.layoutRevision
        val existing = furnitureDao.placement(userId, change.placementId)?.toRecord()
            ?: return reject(change, revision, LayoutRejectReason.INVALID_OPERATION, "unknown_placement")
        if (existing.houseId != state.activeHouseId) {
            return reject(change, revision, LayoutRejectReason.INVALID_OPERATION, "other_house")
        }
        if (furnitureDao.childCount(existing.id) > 0) {
            return reject(change, revision, LayoutRejectReason.INVALID_OPERATION, "has_surface_items")
        }
        val item = catalog.furnitureItem(existing.furnitureId)?.toRecord()
            ?: return reject(change, revision, LayoutRejectReason.UNKNOWN_FURNITURE)
        val room = roomOrReject(userId, existing.houseId, existing.roomId, geometry)
            ?: return reject(change, revision, LayoutRejectReason.UNKNOWN_ROOM)
        if (!item.allowsRotation(change.rotation)) return reject(change, revision, LayoutRejectReason.ROTATION_UNSUPPORTED)
        val candidate = existing.copy(gridX = change.x, gridY = change.y, rotation = change.rotation, updatedAt = now)
        val (rejection, warnings) = runChecker(userId, room.first, candidate, item, checker)
        rejection?.let { return reject(change, revision, it) }
        caller.ensureActive()
        check(furnitureDao.movePlacement(userId, existing.id, change.x, change.y, change.rotation, now) == 1)
        check(stateDao.bumpRevision(userId, revision, now) == 1) { "Layout revision changed inside the transaction" }
        caller.ensureActive()
        return LayoutResult(change.operationId, accepted = true, revision = revision + 1, upserts = listOf(candidate), warnings = warnings)
    }

    private suspend fun remove(
        userId: String,
        state: HomeStateEntity,
        change: LayoutChange.Remove,
        now: Long,
    ): LayoutResult {
        val revision = state.layoutRevision
        val existing = furnitureDao.placement(userId, change.placementId)
            ?: return reject(change, revision, LayoutRejectReason.INVALID_OPERATION, "unknown_placement")
        if (existing.houseId != state.activeHouseId) {
            return reject(change, revision, LayoutRejectReason.INVALID_OPERATION, "other_house")
        }
        val removed = removeTree(userId, existing.id)
        check(stateDao.bumpRevision(userId, revision, now) == 1) { "Layout revision changed inside the transaction" }
        return LayoutResult(change.operationId, accepted = true, revision = revision + 1, removals = removed)
    }

    /** Removes a placement and everything standing on it (children first). */
    private suspend fun removeTree(userId: String, placementId: String): List<String> {
        val all = furnitureDao.allPlacements(userId)
        val order = mutableListOf<String>()
        fun collect(id: String) {
            all.filter { it.parentPlacementId == id }.forEach { collect(it.id) }
            order += id
        }
        collect(placementId)
        order.forEach { furnitureDao.deletePlacement(userId, it) }
        return order
    }

    override suspend fun returnToInventory(userId: String, placementIds: List<String>): List<String> {
        if (placementIds.isEmpty()) return emptyList()
        return database.inImmediate {
            val removed = LinkedHashSet<String>()
            placementIds.distinct().forEach { id ->
                if (id !in removed && furnitureDao.placement(userId, id) != null) removed += removeTree(userId, id)
            }
            if (removed.isNotEmpty()) {
                val state = stateDao.state(userId)
                if (state != null) check(stateDao.bumpRevision(userId, state.layoutRevision, now()) == 1)
            }
            removed.toList()
        }
    }

    override suspend fun grantFree(userId: String, grantId: String, items: Map<String, Long>, maxStack: Long): Boolean {
        require(grantId.isNotBlank()) { "grantId must not be blank" }
        return database.inImmediate {
            val profile = database.profileDao().findProfile()
            if (profile == null || profile.id != userId) return@inImmediate false
            val key = "grant:$userId:$grantId"
            if (catalog.meta(key) != null) return@inImmediate false
            items.forEach { (furnitureId, quantity) ->
                require(quantity > 0L) { "Grant quantity must be > 0" }
                checkNotNull(catalog.furnitureItem(furnitureId)) { "Unknown furniture in grant" }
                val current = furnitureDao.quantity(userId, furnitureId)
                val target = ((current ?: 0L) + quantity).coerceAtMost(maxStack.coerceAtLeast(current ?: 0L))
                if (current == null) {
                    furnitureDao.insertInventory(FurnitureInventoryEntity(userId, furnitureId, target))
                } else if (target != current) {
                    check(furnitureDao.updateQuantity(userId, furnitureId, current, target) == 1)
                }
            }
            catalog.upsertMeta(HomeMetaEntity(key, now().toString()))
            true
        }
    }

    /** Returns the room and whether it is unlocked, or null when it does not exist in the house. */
    private suspend fun roomOrReject(
        userId: String,
        houseId: String,
        roomId: String,
        geometry: RoomGeometryProvider,
    ): Pair<RoomRecord, Boolean>? {
        val base = catalog.room(houseId, roomId)?.toRecord() ?: return null
        val room = RoomGeometryProvider.resolve(geometry, base, RoomHomeRepository.completedProjectDefIds(database, userId, houseId))
        val unlocked = room.unlockedByDefault || RoomHomeRepository.isUnlockedByProject(database, userId, houseId, roomId)
        return room to unlocked
    }

    private suspend fun parentProblem(
        userId: String,
        houseId: String,
        roomId: String,
        item: FurnitureRecord,
        parentId: String?,
    ): LayoutRejection? {
        if (item.layer != AsaHomeLayers.SURFACE) {
            return if (parentId == null) null else LayoutRejection(LayoutRejectReason.INVALID_OPERATION, "parent_not_allowed")
        }
        if (parentId == null) return LayoutRejection(LayoutRejectReason.COLLISION, "needs_surface")
        val parent = furnitureDao.placement(userId, parentId)
            ?: return LayoutRejection(LayoutRejectReason.COLLISION, "needs_surface")
        if (parent.houseId != houseId || parent.roomId != roomId) {
            return LayoutRejection(LayoutRejectReason.COLLISION, "needs_surface")
        }
        val parentItem = catalog.furnitureItem(parent.furnitureId)
        if (parentItem == null || !parentItem.hasSurface) return LayoutRejection(LayoutRejectReason.COLLISION, "needs_surface")
        return null
    }

    private suspend fun runChecker(
        userId: String,
        room: RoomRecord,
        candidate: PlacementRecord,
        item: FurnitureRecord,
        checker: LayoutRuleChecker,
    ): Pair<LayoutRejection?, List<String>> {
        val others = furnitureDao.placementsInRoom(userId, room.houseId, room.roomId)
            .map { it.toRecord() }
            .filter { it.id != candidate.id }
        val ids = (others.map { it.furnitureId } + item.id).toSet()
        val defs = catalog.furniture().filter { it.id in ids }.associate { it.id to it.toRecord() }
        val context = LayoutCheckContext(room, candidate, item, others, defs)
        val rejection = checker.check(context)
        return rejection to (if (rejection == null) checker.warnings(context) else emptyList())
    }

    private fun toInventory(rows: List<FurnitureInventoryEntity>, placedIds: List<String>): List<FurnitureInventoryRecord> {
        val placed = placedIds.groupingBy { it }.eachCount()
        return rows.map { FurnitureInventoryRecord(it.userId, it.furnitureId, it.quantity, (placed[it.furnitureId] ?: 0).toLong()) }
    }

    private fun reject(change: LayoutChange, revision: Long, reason: LayoutRejectReason, detail: String? = null) =
        LayoutResult(change.operationId, accepted = false, revision = revision, rejection = LayoutRejection(reason, detail))

    private fun reject(change: LayoutChange, revision: Long, rejection: LayoutRejection) =
        LayoutResult(change.operationId, accepted = false, revision = revision, rejection = rejection)

    private fun replayKey(userId: String, operationId: String) = "$userId:$operationId"

    private companion object {
        const val MAX_REPLAYS = 256
    }
}
