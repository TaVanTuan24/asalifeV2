package io.github.tavantuan24.asalife.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import io.github.tavantuan24.asalife.data.local.entity.AlarmEntity
import io.github.tavantuan24.asalife.data.local.entity.AlarmMissEntity
import io.github.tavantuan24.asalife.data.local.entity.AlarmRewardClaimEntity
import io.github.tavantuan24.asalife.data.local.entity.AlarmSessionEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface AlarmDao {
    @Query("SELECT * FROM alarms WHERE userId = :userId ORDER BY hour ASC, minute ASC, id ASC")
    fun observe(userId: String): Flow<List<AlarmEntity>>

    @Query("SELECT * FROM alarms WHERE userId = :userId ORDER BY hour ASC, minute ASC, id ASC")
    suspend fun list(userId: String): List<AlarmEntity>

    @Query("SELECT * FROM alarms ORDER BY hour ASC, minute ASC, id ASC")
    suspend fun listAll(): List<AlarmEntity>

    @Query("SELECT COUNT(*) FROM alarms WHERE userId = :userId")
    suspend fun count(userId: String): Int

    @Query("SELECT * FROM alarms WHERE id = :id LIMIT 1")
    suspend fun find(id: String): AlarmEntity?

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(entity: AlarmEntity)

    @Query(
        """
        UPDATE alarms
        SET label = :label, hour = :hour, minute = :minute, weekdays = :weekdays,
            enabled = :enabled, speechAssetKey = :speechAssetKey,
            createdOrEditedAt = :createdOrEditedAt, scheduledTriggerAt = :scheduledTriggerAt, dismissChallenge = :dismissChallenge
        WHERE id = :id
        """,
    )
    suspend fun update(
        id: String,
        label: String,
        hour: Int,
        minute: Int,
        weekdays: Int,
        enabled: Boolean,
        speechAssetKey: String,
        createdOrEditedAt: Long,
        scheduledTriggerAt: Long?,
        dismissChallenge: Boolean,
    ): Int

    @Query("UPDATE alarms SET asaWakeUp = :enabled, weatherCity = :weatherCity WHERE id = :id")
    suspend fun updateAsaWakeUp(id: String, enabled: Boolean, weatherCity: String)

    @Query("DELETE FROM alarms WHERE id = :id")
    suspend fun delete(id: String)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertSession(entity: AlarmSessionEntity): Long

    @Query("SELECT * FROM alarm_sessions WHERE sessionId = :sessionId LIMIT 1")
    suspend fun findSession(sessionId: String): AlarmSessionEntity?

    @Query("SELECT sessionId FROM alarm_sessions")
    suspend fun sessionIds(): List<String>

    @Query("SELECT * FROM alarm_sessions WHERE phase = 'SNOOZED'")
    suspend fun snoozed(): List<AlarmSessionEntity>

    @Query("SELECT * FROM alarm_sessions WHERE phase = 'RINGING'")
    suspend fun ringing(): List<AlarmSessionEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSession(entity: AlarmSessionEntity)

    @Query("DELETE FROM alarm_sessions WHERE alarmId = :alarmId")
    suspend fun deleteSessions(alarmId: String)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertMiss(entity: AlarmMissEntity): Long

    @Query("SELECT alarmId || ':' || scheduledAt FROM alarm_misses")
    suspend fun missKeys(): List<String>

    @Query("DELETE FROM alarm_misses WHERE alarmId = :alarmId")
    suspend fun deleteMisses(alarmId: String)

    @Query("SELECT * FROM alarm_reward_claims WHERE claimKey = :claimKey LIMIT 1")
    suspend fun findClaim(claimKey: String): AlarmRewardClaimEntity?

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertClaim(entity: AlarmRewardClaimEntity): Long
}
