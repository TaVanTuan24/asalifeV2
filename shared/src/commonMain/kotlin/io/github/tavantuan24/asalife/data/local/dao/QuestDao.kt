package io.github.tavantuan24.asalife.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import io.github.tavantuan24.asalife.data.local.entity.QuestDefinitionEntity
import io.github.tavantuan24.asalife.data.local.entity.QuestProgressEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface QuestDao {
    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertDefinition(definition: QuestDefinitionEntity)

    @Query("SELECT * FROM quest_definitions WHERE id = :id LIMIT 1")
    suspend fun findDefinition(id: String): QuestDefinitionEntity?

    @Query("SELECT * FROM quest_definitions ORDER BY id ASC")
    suspend fun allDefinitions(): List<QuestDefinitionEntity>

    @Query("SELECT * FROM quest_definitions WHERE enabled = 1 ORDER BY id ASC")
    suspend fun enabledDefinitions(): List<QuestDefinitionEntity>

    @Query("SELECT COUNT(*) FROM quest_definitions")
    suspend fun definitionCount(): Int

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertProgress(progress: QuestProgressEntity)

    @Query("SELECT * FROM quest_progress WHERE id = :id LIMIT 1")
    suspend fun findAttempt(id: String): QuestProgressEntity?

    @Query(
        """
        SELECT * FROM quest_progress
        WHERE userId = :userId AND questId = :questId AND localDate = :localDate AND attempt = :attempt
        LIMIT 1
        """,
    )
    suspend fun findAttemptByKey(userId: String, questId: String, localDate: String, attempt: Int): QuestProgressEntity?

    @Query(
        """
        UPDATE quest_progress
        SET status = 'CLAIMED', updatedAt = :updatedAt
        WHERE id = :id AND status = 'AVAILABLE'
        """,
    )
    suspend fun markClaimed(id: String, updatedAt: Long): Int

    @Query(
        """
        SELECT COUNT(*) FROM quest_progress
        WHERE userId = :userId AND questId = :questId AND localDate = :localDate AND status = 'CLAIMED'
        """,
    )
    suspend fun claimedCount(userId: String, questId: String, localDate: String): Int

    @Query(
        """
        SELECT
            d.id AS questId,
            d.title AS title,
            d.kind AS kind,
            d.rewardAmount AS rewardAmount,
            d.dailyLimit AS dailyLimit,
            d.enabled AS enabled,
            p.id AS attemptId,
            p.localDate AS localDate,
            p.attempt AS attempt,
            p.status AS status,
            (
                SELECT COUNT(*) FROM quest_progress AS claimed
                WHERE claimed.userId = p.userId
                    AND claimed.questId = p.questId
                    AND claimed.localDate = p.localDate
                    AND claimed.status = 'CLAIMED'
            ) AS claimedCount,
            (
                SELECT COALESCE(SUM(w.amountSigned), 0) FROM wallet_transactions AS w
                WHERE w.userId = p.userId
                    AND w.questId = p.questId
                    AND w.localDate = p.localDate
                    AND w.type = 'REWARD'
            ) AS earnedAmount
        FROM quest_progress AS p
        INNER JOIN quest_definitions AS d ON d.id = p.questId
        WHERE p.userId = :userId AND p.localDate = :localDate AND p.attempt = 1
        """,
    )
    fun observeDay(userId: String, localDate: String): Flow<List<QuestDayRow>>

    @Query(
        """
        SELECT localDate, COUNT(*) AS done FROM quest_progress
        WHERE userId = :userId AND status = 'CLAIMED' AND localDate BETWEEN :from AND :to
        GROUP BY localDate
        """,
    )
    fun observeClaimedByDay(userId: String, from: String, to: String): Flow<List<ClaimedDayRow>>

    @Query(
        """
        SELECT DISTINCT localDate FROM quest_progress
        WHERE userId = :userId AND status = 'CLAIMED' AND localDate <= :to
        ORDER BY localDate
        """,
    )
    fun observeClaimedDates(userId: String, to: String): Flow<List<String>>
}

data class ClaimedDayRow(val localDate: String, val done: Int)
