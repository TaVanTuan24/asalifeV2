package io.github.tavantuan24.asalife.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import io.github.tavantuan24.asalife.data.local.entity.ItemConsumptionEntity

@Dao
interface ItemConsumptionDao {
    @Query("SELECT * FROM item_consumptions WHERE userId = :userId AND operationId = :operationId LIMIT 1")
    suspend fun find(userId: String, operationId: String): ItemConsumptionEntity?

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(receipt: ItemConsumptionEntity)

    @Query("SELECT COUNT(*) FROM item_consumptions")
    suspend fun count(): Int

    @Query("SELECT * FROM item_consumptions ORDER BY createdAt ASC, operationId ASC")
    suspend fun all(): List<ItemConsumptionEntity>

    @Query(
        """
        SELECT * FROM item_consumptions
        WHERE itemId IN (:itemIds)
        ORDER BY createdAt ASC, operationId ASC
        """,
    )
    suspend fun forItems(itemIds: List<String>): List<ItemConsumptionEntity>
}
