package io.github.tavantuan24.asalife.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import io.github.tavantuan24.asalife.data.local.entity.ShopItemEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface ShopDao {
    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertItem(item: ShopItemEntity)

    @Query("SELECT * FROM shop_items WHERE id = :id LIMIT 1")
    suspend fun findItem(id: String): ShopItemEntity?

    @Query("SELECT * FROM shop_items ORDER BY id ASC")
    suspend fun allItems(): List<ShopItemEntity>

    @Query("SELECT COUNT(*) FROM shop_items")
    suspend fun itemCount(): Int

    @Query("SELECT COUNT(*) FROM shop_items WHERE enabled = 1")
    suspend fun enabledItemCount(): Int

    @Query("UPDATE shop_items SET enabled = 1 WHERE id = :id AND enabled = 0")
    suspend fun enableItem(id: String): Int

    @Query("UPDATE shop_items SET enabled = 0 WHERE id = :id AND enabled = 1")
    suspend fun disableItem(id: String): Int

    @Query(
        """
        SELECT
            s.id AS itemId,
            s.type AS type,
            s.name AS name,
            s.price AS price,
            s.assetKey AS assetKey,
            s.isConsumable AS isConsumable,
            s.enabled AS enabled,
            COALESCE(i.quantity, 0) AS quantity,
            (
                SELECT COALESCE(SUM(w.amountSigned), 0)
                FROM wallet_transactions AS w
                WHERE w.userId = :userId
            ) AS balance,
            c.equippedOutfitId AS equippedOutfitId,
            outfit.name AS equippedOutfitName,
            outfit.assetKey AS equippedOutfitAssetKey,
            c.equippedAccessoryId AS equippedAccessoryId,
            accessory.name AS equippedAccessoryName,
            accessory.assetKey AS equippedAccessoryAssetKey,
            c.equippedEyewearId AS equippedEyewearId,
            eyewear.name AS equippedEyewearName,
            eyewear.assetKey AS equippedEyewearAssetKey,
            c.equippedDecorationId AS equippedDecorationId,
            decor.name AS equippedDecorationName,
            decor.assetKey AS equippedDecorationAssetKey
        FROM shop_items AS s
        LEFT JOIN inventory_entries AS i ON i.itemId = s.id AND i.userId = :userId
        LEFT JOIN companion_states AS c ON c.userId = :userId
        LEFT JOIN shop_items AS outfit ON outfit.id = c.equippedOutfitId
        LEFT JOIN shop_items AS accessory ON accessory.id = c.equippedAccessoryId
        LEFT JOIN shop_items AS eyewear ON eyewear.id = c.equippedEyewearId
        LEFT JOIN shop_items AS decor ON decor.id = c.equippedDecorationId
        WHERE s.enabled = 1 OR COALESCE(i.quantity, 0) > 0
        ORDER BY s.id ASC
        """,
    )
    fun observeShopRows(userId: String): Flow<List<ShopSnapshotRow>>
}
