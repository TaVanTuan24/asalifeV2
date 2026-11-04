package io.github.tavantuan24.asalife.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import io.github.tavantuan24.asalife.data.local.entity.CompanionStateEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface CompanionDao {
    @Query("SELECT * FROM companion_states WHERE userId = :userId LIMIT 1")
    suspend fun find(userId: String): CompanionStateEntity?

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(state: CompanionStateEntity)

    @Query("SELECT COUNT(*) FROM companion_states")
    suspend fun count(): Int

    @Query(
        """
        UPDATE companion_states
        SET equippedOutfitId = :outfitId, updatedAt = :updatedAt
        WHERE userId = :userId
        """,
    )
    suspend fun updateOutfit(userId: String, outfitId: String?, updatedAt: Long): Int

    @Query(
        """
        UPDATE companion_states
        SET equippedAccessoryId = :accessoryId, updatedAt = :updatedAt
        WHERE userId = :userId
        """,
    )
    suspend fun updateAccessory(userId: String, accessoryId: String?, updatedAt: Long): Int

    @Query(
        """
        UPDATE companion_states
        SET equippedEyewearId = :eyewearId, updatedAt = :updatedAt
        WHERE userId = :userId
        """,
    )
    suspend fun updateEyewear(userId: String, eyewearId: String?, updatedAt: Long): Int

    @Query(
        """
        UPDATE companion_states
        SET equippedDecorationId = :itemId, updatedAt = :updatedAt
        WHERE userId = :userId
        """,
    )
    suspend fun updateDecoration(userId: String, itemId: String?, updatedAt: Long): Int

    @Query(
        """
        SELECT
            c.equippedOutfitId AS outfitId,
            outfit.name AS outfitName,
            outfit.assetKey AS outfitAssetKey,
            c.equippedAccessoryId AS accessoryId,
            accessory.name AS accessoryName,
            accessory.assetKey AS accessoryAssetKey,
            c.equippedEyewearId AS eyewearId,
            eyewear.name AS eyewearName,
            eyewear.assetKey AS eyewearAssetKey,
            c.equippedDecorationId AS decorationId,
            decor.name AS decorationName,
            decor.assetKey AS decorationAssetKey
        FROM companion_states AS c
        LEFT JOIN shop_items AS outfit ON outfit.id = c.equippedOutfitId
        LEFT JOIN shop_items AS accessory ON accessory.id = c.equippedAccessoryId
        LEFT JOIN shop_items AS eyewear ON eyewear.id = c.equippedEyewearId
        LEFT JOIN shop_items AS decor ON decor.id = c.equippedDecorationId
        WHERE c.userId = :userId
        LIMIT 1
        """,
    )
    fun observeEquipment(userId: String): Flow<EquipmentRow?>
}
