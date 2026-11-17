package io.github.tavantuan24.asalife.data.local.dao.asahome

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import io.github.tavantuan24.asalife.data.local.entity.asahome.FurnitureCatalogEntity
import io.github.tavantuan24.asalife.data.local.entity.asahome.HomeMetaEntity
import io.github.tavantuan24.asalife.data.local.entity.asahome.HouseCatalogEntity
import io.github.tavantuan24.asalife.data.local.entity.asahome.RoomCatalogEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface AsaHomeCatalogDao {
    @Query("SELECT * FROM asahome_house_catalog ORDER BY tier ASC, id ASC")
    suspend fun houses(): List<HouseCatalogEntity>

    @Query("SELECT * FROM asahome_house_catalog ORDER BY tier ASC, id ASC")
    fun observeHouses(): Flow<List<HouseCatalogEntity>>

    @Query("SELECT * FROM asahome_house_catalog WHERE id = :houseId")
    suspend fun house(houseId: String): HouseCatalogEntity?

    @Query("SELECT * FROM asahome_room_catalog ORDER BY houseId ASC, sortOrder ASC, roomId ASC")
    suspend fun rooms(): List<RoomCatalogEntity>

    @Query("SELECT * FROM asahome_room_catalog WHERE houseId = :houseId ORDER BY sortOrder ASC, roomId ASC")
    suspend fun roomsOf(houseId: String): List<RoomCatalogEntity>

    @Query("SELECT * FROM asahome_room_catalog WHERE houseId = :houseId AND roomId = :roomId")
    suspend fun room(houseId: String, roomId: String): RoomCatalogEntity?

    @Query("SELECT * FROM asahome_furniture_catalog ORDER BY id ASC")
    suspend fun furniture(): List<FurnitureCatalogEntity>

    @Query("SELECT * FROM asahome_furniture_catalog ORDER BY id ASC")
    fun observeFurniture(): Flow<List<FurnitureCatalogEntity>>

    @Query("SELECT * FROM asahome_furniture_catalog WHERE id = :furnitureId")
    suspend fun furnitureItem(furnitureId: String): FurnitureCatalogEntity?

    @Upsert
    suspend fun upsertHouses(rows: List<HouseCatalogEntity>)

    @Upsert
    suspend fun upsertRooms(rows: List<RoomCatalogEntity>)

    @Upsert
    suspend fun upsertFurniture(rows: List<FurnitureCatalogEntity>)

    @Query("UPDATE asahome_house_catalog SET enabled = 0 WHERE id NOT IN (:keepIds)")
    suspend fun disableHousesNotIn(keepIds: List<String>): Int

    @Query("UPDATE asahome_furniture_catalog SET enabled = 0 WHERE id NOT IN (:keepIds)")
    suspend fun disableFurnitureNotIn(keepIds: List<String>): Int

    @Query("SELECT value FROM asahome_meta WHERE `key` = :key")
    suspend fun meta(key: String): String?

    @Upsert
    suspend fun upsertMeta(row: HomeMetaEntity)
}
