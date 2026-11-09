package io.github.tavantuan24.asalife.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import io.github.tavantuan24.asalife.data.local.entity.ScheduleRuleEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface ScheduleDao {
    @Query("SELECT * FROM schedule_rules WHERE userId = :userId ORDER BY startMinute ASC, id ASC")
    fun observe(userId: String): Flow<List<ScheduleRuleEntity>>

    @Query("SELECT * FROM schedule_rules WHERE userId = :userId ORDER BY startMinute ASC, id ASC")
    suspend fun list(userId: String): List<ScheduleRuleEntity>

    @Query("SELECT COUNT(*) FROM schedule_rules")
    suspend fun countAll(): Int

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(entity: ScheduleRuleEntity)

    @Query("DELETE FROM schedule_rules WHERE id = :id AND userId = :userId")
    suspend fun delete(userId: String, id: String)

    @Query("DELETE FROM schedule_rules WHERE userId = :userId AND id IN (:ids)")
    suspend fun deleteIds(userId: String, ids: List<String>)

    @Query(
        """
        UPDATE schedule_rules
        SET title = :title, category = :category, weekdaysMask = :weekdaysMask,
            startMinute = :startMinute, endMinute = :endMinute, localDate = :localDate,
            exceptionDates = :exceptionDates
        WHERE id = :id AND userId = :userId
        """,
    )
    suspend fun update(
        userId: String,
        id: String,
        title: String,
        category: String,
        weekdaysMask: Int,
        startMinute: Int,
        endMinute: Int,
        localDate: String?,
        exceptionDates: String,
    )
}
