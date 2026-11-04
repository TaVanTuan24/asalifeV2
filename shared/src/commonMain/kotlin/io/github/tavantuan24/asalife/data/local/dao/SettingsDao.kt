package io.github.tavantuan24.asalife.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import io.github.tavantuan24.asalife.data.local.entity.AppSettingsEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface SettingsDao {
    @Query("SELECT * FROM app_settings WHERE userId = :userId LIMIT 1")
    suspend fun find(userId: String): AppSettingsEntity?

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(settings: AppSettingsEntity)

    @Query("SELECT COUNT(*) FROM app_settings")
    suspend fun count(): Int

    @Query("SELECT soundEnabled FROM app_settings WHERE userId = :userId")
    fun observeSound(userId: String): Flow<Boolean?>

    @Query("UPDATE app_settings SET soundEnabled = :enabled WHERE userId = :userId")
    suspend fun setSound(userId: String, enabled: Boolean): Int
}
