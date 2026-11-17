package io.github.tavantuan24.asalife.asahome.data.room

import androidx.room.deferredTransaction
import androidx.room.useReaderConnection
import io.github.tavantuan24.asalife.asahome.data.AsaHomeCatalogRepository
import io.github.tavantuan24.asalife.asahome.data.AsaHomeCatalogSnapshot
import io.github.tavantuan24.asalife.asahome.data.AsaHomeLayers
import io.github.tavantuan24.asalife.asahome.data.CatalogApplyResult
import io.github.tavantuan24.asalife.asahome.data.FurnitureRecord
import io.github.tavantuan24.asalife.asahome.data.HouseRecord
import io.github.tavantuan24.asalife.asahome.data.RoomRecord
import io.github.tavantuan24.asalife.data.local.AsaLifeDatabase
import io.github.tavantuan24.asalife.data.local.entity.asahome.HomeMetaEntity
import io.github.tavantuan24.asalife.data.local.inImmediate
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

internal suspend fun <T> AsaLifeDatabase.inRead(block: suspend () -> T): T =
    useReaderConnection { connection -> connection.deferredTransaction { block() } }

class RoomAsaHomeCatalogRepository(
    private val database: AsaLifeDatabase,
) : AsaHomeCatalogRepository {
    private val dao get() = database.asaHomeCatalogDao()

    override suspend fun catalogVersion(): Int = dao.meta(META_CATALOG_VERSION)?.toIntOrNull() ?: 0

    override suspend fun houses(): List<HouseRecord> = dao.houses().map { it.toRecord() }

    override fun observeHouses(): Flow<List<HouseRecord>> = dao.observeHouses().map { rows -> rows.map { it.toRecord() } }

    override suspend fun rooms(houseId: String): List<RoomRecord> = dao.roomsOf(houseId).map { it.toRecord() }

    override suspend fun furniture(): List<FurnitureRecord> = dao.furniture().map { it.toRecord() }

    override fun observeFurniture(): Flow<List<FurnitureRecord>> =
        dao.observeFurniture().map { rows -> rows.map { it.toRecord() } }

    override suspend fun applyCatalog(snapshot: AsaHomeCatalogSnapshot): CatalogApplyResult {
        val problems = validate(snapshot)
        if (problems.isNotEmpty()) return CatalogApplyResult.Invalid(problems)
        return database.inImmediate {
            val stored = dao.meta(META_CATALOG_VERSION)?.toIntOrNull() ?: 0
            if (snapshot.catalogVersion <= stored) {
                return@inImmediate CatalogApplyResult.UpToDate(stored)
            }
            dao.upsertHouses(snapshot.houses.map { it.copy(catalogVersion = snapshot.catalogVersion).toEntity() })
            dao.upsertRooms(snapshot.rooms.map { it.toEntity() })
            dao.upsertFurniture(snapshot.furniture.map { it.copy(catalogVersion = snapshot.catalogVersion).toEntity() })
            dao.disableHousesNotIn(snapshot.houses.map { it.id })
            dao.disableFurnitureNotIn(snapshot.furniture.map { it.id })
            dao.upsertMeta(HomeMetaEntity(META_CATALOG_VERSION, snapshot.catalogVersion.toString()))
            CatalogApplyResult.Applied(stored, snapshot.catalogVersion)
        }
    }

    private fun validate(snapshot: AsaHomeCatalogSnapshot): List<String> {
        val problems = mutableListOf<String>()
        if (snapshot.catalogVersion <= 0) problems += "catalogVersion must be > 0"
        if (snapshot.houses.isEmpty()) problems += "no houses"
        val houseIds = snapshot.houses.map { it.id }
        houseIds.groupingBy { it }.eachCount().filter { it.value > 1 }.keys.forEach { problems += "duplicate house $it" }
        snapshot.houses.forEach { house ->
            if (house.id.isBlank()) problems += "blank house id"
            if (house.price < 0L) problems += "house ${house.id}: negative price"
        }
        snapshot.rooms.groupingBy { it.houseId to it.roomId }.eachCount().filter { it.value > 1 }.keys
            .forEach { problems += "duplicate room ${it.first}/${it.second}" }
        snapshot.rooms.forEach { room ->
            val label = "room ${room.houseId}/${room.roomId}"
            if (room.houseId !in houseIds) problems += "$label: unknown house"
            if (room.gridWidth !in 1..MAX_GRID || room.gridHeight !in 1..MAX_GRID) problems += "$label: grid out of 1..$MAX_GRID"
            (room.blockedTiles + room.doorTiles).forEach { cell ->
                if (cell.x !in 0 until room.gridWidth || cell.y !in 0 until room.gridHeight) {
                    problems += "$label: tile (${cell.x},${cell.y}) outside grid"
                }
            }
        }
        snapshot.houses.forEach { house ->
            if (snapshot.rooms.none { it.houseId == house.id && it.unlockedByDefault }) {
                problems += "house ${house.id}: no room unlocked by default"
            }
        }
        snapshot.furniture.groupingBy { it.id }.eachCount().filter { it.value > 1 }.keys
            .forEach { problems += "duplicate furniture $it" }
        snapshot.furniture.forEach { item ->
            val label = "furniture ${item.id}"
            if (item.id.isBlank()) problems += "blank furniture id"
            if (item.price <= 0L) problems += "$label: price must be > 0"
            if (item.footprintW !in 1..MAX_GRID || item.footprintH !in 1..MAX_GRID) problems += "$label: bad footprint"
            if (item.allowedRotationsMask !in 1..0b1111) problems += "$label: bad rotation mask"
            if (item.layer !in AsaHomeLayers.ALL) problems += "$label: bad layer ${item.layer}"
        }
        return problems
    }

    companion object {
        const val META_CATALOG_VERSION = "catalogVersion"
        const val MAX_GRID = 16
    }
}
