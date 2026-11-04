package io.github.tavantuan24.asalife.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import io.github.tavantuan24.asalife.data.local.entity.InventoryEntryEntity

@Dao
interface InventoryDao {
    @Query("SELECT quantity FROM inventory_entries WHERE userId = :userId AND itemId = :itemId")
    suspend fun quantity(userId: String, itemId: String): Long?

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(entry: InventoryEntryEntity)

    @Query(
        """
        UPDATE inventory_entries
        SET quantity = :quantity
        WHERE userId = :userId AND itemId = :itemId AND quantity = :expected
        """,
    )
    suspend fun updateQuantity(userId: String, itemId: String, expected: Long, quantity: Long): Int

    @Query(
        """
        UPDATE inventory_entries SET quantity = quantity - 1
        WHERE userId = :userId AND itemId = :itemId AND quantity > 0
        """,
    )
    suspend fun decrementOne(userId: String, itemId: String): Int

    @Query("SELECT COUNT(*) FROM inventory_entries WHERE userId = :userId")
    suspend fun countForUser(userId: String): Int

    @Query("DELETE FROM inventory_entries WHERE userId = :userId AND itemId = :itemId")
    suspend fun delete(userId: String, itemId: String): Int

    @Query(
        """
        SELECT userId, itemId, quantity FROM inventory_entries
        WHERE itemId IN (:itemIds)
        """,
    )
    suspend fun holdings(itemIds: List<String>): List<InventoryHoldingRow>
}

data class InventoryHoldingRow(
    val userId: String,
    val itemId: String,
    val quantity: Long,
)
