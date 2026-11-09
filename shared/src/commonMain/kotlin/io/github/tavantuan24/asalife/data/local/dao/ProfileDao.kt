package io.github.tavantuan24.asalife.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import io.github.tavantuan24.asalife.data.local.entity.UserProfileEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface ProfileDao {
    @Query("SELECT * FROM user_profiles LIMIT 1")
    suspend fun findProfile(): UserProfileEntity?

    @Query("SELECT COUNT(*) FROM user_profiles")
    suspend fun profileCount(): Int

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(profile: UserProfileEntity)

    @Query("SELECT * FROM user_profiles LIMIT 1")
    fun observeProfile(): Flow<UserProfileEntity?>

    @Query(
        """
        UPDATE user_profiles
        SET displayName = :displayName,
            gender = :gender,
            ageYears = :ageYears,
            occupation = :occupation,
            workSchedule = :workSchedule,
            nameProvided = :nameProvided
        WHERE id = :id
        """,
    )
    suspend fun updateDetails(
        id: String,
        displayName: String,
        gender: String?,
        ageYears: Int?,
        occupation: String?,
        workSchedule: String?,
        nameProvided: Boolean,
    )

    @Query(
        """
        SELECT
            p.id AS id,
            p.displayName AS displayName,
            p.preferredMode AS preferredMode,
            p.createdAt AS createdAt,
            p.gender AS gender,
            p.ageYears AS ageYears,
            p.occupation AS occupation,
            p.workSchedule AS workSchedule,
            p.nameProvided AS nameProvided,
            (
                SELECT COALESCE(SUM(w.amountSigned), 0)
                FROM wallet_transactions AS w
                WHERE w.userId = p.id
            ) AS coinBalance,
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
        FROM user_profiles AS p
        LEFT JOIN companion_states AS c ON c.userId = p.id
        LEFT JOIN shop_items AS outfit ON outfit.id = c.equippedOutfitId
        LEFT JOIN shop_items AS accessory ON accessory.id = c.equippedAccessoryId
        LEFT JOIN shop_items AS eyewear ON eyewear.id = c.equippedEyewearId
        LEFT JOIN shop_items AS decor ON decor.id = c.equippedDecorationId
        LIMIT 1
        """,
    )
    fun observeHome(): Flow<HomeSnapshotRow?>
}
