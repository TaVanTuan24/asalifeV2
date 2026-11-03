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

    @Query(
        """
        SELECT
            p.id AS id,
            p.displayName AS displayName,
            p.preferredMode AS preferredMode,
            p.createdAt AS createdAt,
            COALESCE(SUM(w.amountSigned), 0) AS coinBalance
        FROM user_profiles AS p
        LEFT JOIN wallet_transactions AS w ON w.userId = p.id
        GROUP BY p.id, p.displayName, p.preferredMode, p.createdAt
        LIMIT 1
        """,
    )
    fun observeHome(): Flow<HomeSnapshotRow?>
}
