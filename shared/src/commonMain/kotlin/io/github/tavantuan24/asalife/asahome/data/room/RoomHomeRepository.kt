package io.github.tavantuan24.asalife.asahome.data.room

import io.github.tavantuan24.asalife.asahome.data.FurnitureInventoryRecord
import io.github.tavantuan24.asalife.asahome.data.HomeProjectRecord
import io.github.tavantuan24.asalife.asahome.data.HomeProjectStatus
import io.github.tavantuan24.asalife.asahome.data.HomeRepository
import io.github.tavantuan24.asalife.asahome.data.HomeSceneRecord
import io.github.tavantuan24.asalife.asahome.data.HomeStateRecord
import io.github.tavantuan24.asalife.asahome.data.OwnedHouseRecord
import io.github.tavantuan24.asalife.asahome.data.RoomAppearanceRecord
import io.github.tavantuan24.asalife.asahome.data.RoomGeometryProvider
import io.github.tavantuan24.asalife.data.local.AsaLifeDatabase
import io.github.tavantuan24.asalife.data.local.entity.asahome.HomeStateEntity
import io.github.tavantuan24.asalife.data.local.entity.asahome.OwnedHouseEntity
import io.github.tavantuan24.asalife.data.local.entity.asahome.RoomAppearanceEntity
import io.github.tavantuan24.asalife.data.local.inImmediate
import io.github.tavantuan24.asalife.domain.time.TimeEnvironment
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class RoomHomeRepository(
    private val database: AsaLifeDatabase,
    private val time: TimeEnvironment,
) : HomeRepository {
    private val catalog get() = database.asaHomeCatalogDao()
    private val stateDao get() = database.asaHomeStateDao()
    private val furnitureDao get() = database.asaHomeFurnitureDao()
    private val purchaseDao get() = database.asaHomePurchaseDao()

    private fun now(): Long = time.snapshot().instant.toEpochMilliseconds()

    override suspend fun ensureStarterHome(userId: String, starterHouseId: String): HomeStateRecord? =
        database.inImmediate {
            val profile = database.profileDao().findProfile()
            if (profile == null || profile.id != userId) return@inImmediate null
            catalog.house(starterHouseId) ?: return@inImmediate null
            val firstRoom = catalog.roomsOf(starterHouseId).firstOrNull { it.unlockedByDefault }
                ?: return@inImmediate null
            val now = now()
            stateDao.insertOwnedHouseIgnore(
                OwnedHouseEntity(userId = userId, houseId = starterHouseId, acquiredAt = now, purchaseTransactionId = null),
            )
            stateDao.insertStateIgnore(
                HomeStateEntity(
                    userId = userId,
                    activeHouseId = starterHouseId,
                    activeRoomId = firstRoom.roomId,
                    layoutRevision = 0L,
                    asaRoomId = null,
                    asaX = null,
                    asaY = null,
                    asaFacing = null,
                    updatedAt = now,
                ),
            )
            stateDao.state(userId)?.toRecord()
        }

    override suspend fun state(userId: String): HomeStateRecord? = stateDao.state(userId)?.toRecord()

    override fun observeState(userId: String): Flow<HomeStateRecord?> = stateDao.observeState(userId).map { it?.toRecord() }

    override suspend fun ownedHouses(userId: String): List<OwnedHouseRecord> = stateDao.ownedHouses(userId).map { it.toRecord() }

    override fun observeOwnedHouses(userId: String): Flow<List<OwnedHouseRecord>> =
        stateDao.observeOwnedHouses(userId).map { rows -> rows.map { it.toRecord() } }

    override suspend fun loadScene(userId: String, geometry: RoomGeometryProvider): HomeSceneRecord? =
        database.inRead {
            val state = stateDao.state(userId) ?: return@inRead null
            val placements = furnitureDao.placements(userId, state.activeHouseId).map { it.toRecord() }
            val all = furnitureDao.allPlacements(userId)
            val placedCounts = all.groupingBy { it.furnitureId }.eachCount()
            HomeSceneRecord(
                state = state.toRecord(),
                rooms = run {
                    val done = completedProjectDefIds(database, userId, state.activeHouseId)
                    catalog.roomsOf(state.activeHouseId).map { RoomGeometryProvider.resolve(geometry, it.toRecord(), done) }
                },
                appearances = stateDao.appearances(userId, state.activeHouseId).map { it.toRecord() },
                placements = placements,
                furniture = catalog.furniture().map { it.toRecord() },
                inventory = furnitureDao.inventory(userId).map { row ->
                    FurnitureInventoryRecord(row.userId, row.furnitureId, row.quantity, (placedCounts[row.furnitureId] ?: 0).toLong())
                },
            )
        }

    override suspend fun setActive(userId: String, houseId: String, roomId: String?): HomeStateRecord? =
        database.inImmediate {
            val state = stateDao.state(userId) ?: return@inImmediate null
            stateDao.ownedHouse(userId, houseId) ?: return@inImmediate null
            val rooms = catalog.roomsOf(houseId)
            val target = if (roomId == null) {
                rooms.firstOrNull { it.unlockedByDefault }
            } else {
                rooms.firstOrNull { it.roomId == roomId }
            } ?: return@inImmediate null
            if (!unlockedLocked(userId, houseId, target.roomId, target.unlockedByDefault)) return@inImmediate null
            if (state.activeHouseId == houseId && state.activeRoomId == target.roomId) {
                return@inImmediate state.toRecord()
            }
            val now = now()
            check(stateDao.setActive(userId, houseId, target.roomId, now) == 1)
            check(stateDao.bumpRevision(userId, state.layoutRevision, now) == 1)
            stateDao.state(userId)?.toRecord()
        }

    override suspend fun saveAsaPosition(userId: String, roomId: String?, x: Int?, y: Int?, facing: String?): Boolean =
        stateDao.setAsaPosition(userId, roomId, x, y, facing, now()) == 1

    override suspend fun appearances(userId: String, houseId: String): List<RoomAppearanceRecord> =
        stateDao.appearances(userId, houseId).map { it.toRecord() }

    override suspend fun setRoomAppearance(
        userId: String,
        houseId: String,
        roomId: String,
        wallStyleId: String,
        floorStyleId: String,
    ): Boolean = database.inImmediate {
        if (wallStyleId.isBlank() || floorStyleId.isBlank()) return@inImmediate false
        stateDao.ownedHouse(userId, houseId) ?: return@inImmediate false
        catalog.room(houseId, roomId) ?: return@inImmediate false
        val now = now()
        stateDao.upsertAppearance(RoomAppearanceEntity(userId, houseId, roomId, wallStyleId, floorStyleId, now))
        // Bump the layout revision so an open room can resync / scene.load the new wall and floor.
        val state = stateDao.state(userId)
        if (state != null) {
            check(stateDao.bumpRevision(userId, state.layoutRevision, now) == 1)
        }
        true
    }

    override suspend fun projects(userId: String): List<HomeProjectRecord> = purchaseDao.projects(userId).map { it.toRecord() }

    override fun observeProjects(userId: String): Flow<List<HomeProjectRecord>> =
        purchaseDao.observeProjects(userId).map { rows -> rows.map { it.toRecord() } }

    override suspend fun completeProject(userId: String, projectId: String): Boolean =
        purchaseDao.transitionProject(
            userId = userId,
            projectId = projectId,
            expectedStatus = HomeProjectStatus.ACTIVE.name,
            status = HomeProjectStatus.COMPLETED.name,
            completedAt = now(),
        ) == 1

    override suspend fun isRoomUnlocked(userId: String, houseId: String, roomId: String): Boolean {
        val room = catalog.room(houseId, roomId) ?: return false
        return unlockedLocked(userId, houseId, roomId, room.unlockedByDefault)
    }

    private suspend fun unlockedLocked(userId: String, houseId: String, roomId: String, byDefault: Boolean): Boolean =
        byDefault || isUnlockedByProject(database, userId, houseId, roomId)

    companion object {
        fun unlockRoomProjectDefId(roomId: String): String = "unlock_room:$roomId"

        /** COMPLETED `projectDefId`s of [userId] in [houseId] (input for [RoomGeometryProvider]). */
        internal suspend fun completedProjectDefIds(database: AsaLifeDatabase, userId: String, houseId: String): Set<String> =
            database.asaHomePurchaseDao().projects(userId)
                .filter { it.houseId == houseId && it.status == HomeProjectStatus.COMPLETED.name }
                .map { it.projectDefId }
                .toSet()

        internal suspend fun isUnlockedByProject(database: AsaLifeDatabase, userId: String, houseId: String, roomId: String): Boolean {
            val project = database.asaHomePurchaseDao().projectByDef(userId, unlockRoomProjectDefId(roomId)) ?: return false
            return project.houseId == houseId && project.status == HomeProjectStatus.COMPLETED.name
        }
    }
}
