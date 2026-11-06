package io.github.tavantuan24.asalife.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import io.github.tavantuan24.asalife.data.local.entity.NudgeStateEntity

@Dao
interface NudgeStateDao {
    @Query("SELECT * FROM nudge_state WHERE userId = :userId LIMIT 1")
    suspend fun find(userId: String): NudgeStateEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(state: NudgeStateEntity)
}
