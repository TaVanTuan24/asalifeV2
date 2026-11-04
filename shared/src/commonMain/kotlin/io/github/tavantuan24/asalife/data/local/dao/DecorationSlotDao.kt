package io.github.tavantuan24.asalife.data.local.dao

import androidx.room.Dao
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

data class DecorationSlotRow(
    val userId: String,
    val slot: String,
    val itemId: String,
    val updatedAt: Long,
    val name: String?,
    val assetKey: String?,
)

@Dao
interface DecorationSlotDao {
    @Query(
        """
        SELECT
            d.userId AS userId,
            d.slot AS slot,
            d.itemId AS itemId,
            d.updatedAt AS updatedAt,
            s.name AS name,
            s.assetKey AS assetKey
        FROM decoration_slots AS d
        LEFT JOIN shop_items AS s ON s.id = d.itemId
        ORDER BY d.userId ASC, d.slot ASC
        """,
    )
    fun observeAll(): Flow<List<DecorationSlotRow>>

    @Query(
        """
        SELECT
            d.userId AS userId,
            d.slot AS slot,
            d.itemId AS itemId,
            d.updatedAt AS updatedAt,
            s.name AS name,
            s.assetKey AS assetKey
        FROM decoration_slots AS d
        LEFT JOIN shop_items AS s ON s.id = d.itemId
        WHERE d.userId = :userId
        ORDER BY d.slot ASC
        """,
    )
    fun observeFor(userId: String): Flow<List<DecorationSlotRow>>

    @Query(
        """
        SELECT
            d.userId AS userId,
            d.slot AS slot,
            d.itemId AS itemId,
            d.updatedAt AS updatedAt,
            s.name AS name,
            s.assetKey AS assetKey
        FROM decoration_slots AS d
        LEFT JOIN shop_items AS s ON s.id = d.itemId
        WHERE d.userId = :userId
        ORDER BY d.slot ASC
        """,
    )
    suspend fun slotsFor(userId: String): List<DecorationSlotRow>

    @Query(
        """
        INSERT INTO decoration_slots (userId, slot, itemId, updatedAt)
        VALUES (:userId, :slot, :itemId, :updatedAt)
        ON CONFLICT(userId, slot) DO UPDATE SET itemId = excluded.itemId, updatedAt = excluded.updatedAt
        """,
    )
    suspend fun upsert(userId: String, slot: String, itemId: String, updatedAt: Long)

    @Query("DELETE FROM decoration_slots WHERE userId = :userId AND slot = :slot")
    suspend fun clearSlot(userId: String, slot: String): Int

    @Query("DELETE FROM decoration_slots WHERE userId = :userId AND itemId = :itemId")
    suspend fun clearItem(userId: String, itemId: String): Int

    @Query("SELECT COUNT(*) FROM decoration_slots WHERE userId = :userId")
    suspend fun countFor(userId: String): Int
}
