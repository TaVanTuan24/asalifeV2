package io.github.tavantuan24.asalife.data.local.dao.asahome

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import io.github.tavantuan24.asalife.data.local.entity.asahome.FurnitureInventoryEntity
import io.github.tavantuan24.asalife.data.local.entity.asahome.PlacementEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface AsaHomeFurnitureDao {
    @Query("SELECT quantity FROM asahome_furniture_inventory WHERE userId = :userId AND furnitureId = :furnitureId")
    suspend fun quantity(userId: String, furnitureId: String): Long?

    @Query("SELECT * FROM asahome_furniture_inventory WHERE userId = :userId ORDER BY furnitureId ASC")
    suspend fun inventory(userId: String): List<FurnitureInventoryEntity>

    @Query("SELECT * FROM asahome_furniture_inventory WHERE userId = :userId ORDER BY furnitureId ASC")
    fun observeInventory(userId: String): Flow<List<FurnitureInventoryEntity>>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertInventory(row: FurnitureInventoryEntity)

    @Query(
        """
        UPDATE asahome_furniture_inventory SET quantity = :quantity
        WHERE userId = :userId AND furnitureId = :furnitureId AND quantity = :expected
        """,
    )
    suspend fun updateQuantity(userId: String, furnitureId: String, expected: Long, quantity: Long): Int

    @Query("SELECT COUNT(*) FROM asahome_placements WHERE userId = :userId AND furnitureId = :furnitureId")
    suspend fun placedCount(userId: String, furnitureId: String): Long

    @Query("SELECT * FROM asahome_placements WHERE userId = :userId ORDER BY houseId, roomId, placedAt, id")
    suspend fun allPlacements(userId: String): List<PlacementEntity>

    @Query(
        """
        SELECT * FROM asahome_placements WHERE userId = :userId AND houseId = :houseId
        ORDER BY roomId, placedAt, id
        """,
    )
    suspend fun placements(userId: String, houseId: String): List<PlacementEntity>

    @Query(
        """
        SELECT * FROM asahome_placements WHERE userId = :userId AND houseId = :houseId
        ORDER BY roomId, placedAt, id
        """,
    )
    fun observePlacements(userId: String, houseId: String): Flow<List<PlacementEntity>>

    @Query(
        """
        SELECT * FROM asahome_placements WHERE userId = :userId AND houseId = :houseId AND roomId = :roomId
        ORDER BY placedAt, id
        """,
    )
    suspend fun placementsInRoom(userId: String, houseId: String, roomId: String): List<PlacementEntity>

    @Query("SELECT * FROM asahome_placements WHERE id = :placementId AND userId = :userId")
    suspend fun placement(userId: String, placementId: String): PlacementEntity?

    @Query("SELECT COUNT(*) FROM asahome_placements WHERE parentPlacementId = :placementId")
    suspend fun childCount(placementId: String): Int

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertPlacement(row: PlacementEntity)

    @Query(
        """
        UPDATE asahome_placements SET gridX = :x, gridY = :y, rotation = :rotation, updatedAt = :now
        WHERE id = :placementId AND userId = :userId
        """,
    )
    suspend fun movePlacement(userId: String, placementId: String, x: Int, y: Int, rotation: Int, now: Long): Int

    @Query("DELETE FROM asahome_placements WHERE id = :placementId AND userId = :userId")
    suspend fun deletePlacement(userId: String, placementId: String): Int
}
