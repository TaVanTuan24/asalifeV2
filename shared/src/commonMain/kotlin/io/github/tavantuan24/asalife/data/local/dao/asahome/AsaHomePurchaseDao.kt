package io.github.tavantuan24.asalife.data.local.dao.asahome

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import io.github.tavantuan24.asalife.data.local.entity.asahome.HomeProjectEntity
import io.github.tavantuan24.asalife.data.local.entity.asahome.HomePurchaseEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface AsaHomePurchaseDao {
    @Query("SELECT * FROM asahome_purchases WHERE operationId = :operationId")
    suspend fun purchase(operationId: String): HomePurchaseEntity?

    @Query("SELECT * FROM asahome_purchases WHERE userId = :userId ORDER BY createdAt ASC, operationId ASC")
    suspend fun purchases(userId: String): List<HomePurchaseEntity>

    @Query("SELECT * FROM asahome_purchases WHERE userId = :userId ORDER BY createdAt ASC, operationId ASC")
    fun observePurchases(userId: String): Flow<List<HomePurchaseEntity>>

    @Query("SELECT COUNT(*) FROM asahome_purchases WHERE userId = :userId AND kind = :kind AND itemId = :itemId")
    suspend fun countFor(userId: String, kind: String, itemId: String): Int

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertPurchase(row: HomePurchaseEntity)

    @Query("SELECT * FROM asahome_projects WHERE userId = :userId ORDER BY startedAt ASC, id ASC")
    suspend fun projects(userId: String): List<HomeProjectEntity>

    @Query("SELECT * FROM asahome_projects WHERE userId = :userId ORDER BY startedAt ASC, id ASC")
    fun observeProjects(userId: String): Flow<List<HomeProjectEntity>>

    @Query("SELECT * FROM asahome_projects WHERE userId = :userId AND projectDefId = :projectDefId")
    suspend fun projectByDef(userId: String, projectDefId: String): HomeProjectEntity?

    @Query("SELECT * FROM asahome_projects WHERE userId = :userId AND id = :projectId")
    suspend fun project(userId: String, projectId: String): HomeProjectEntity?

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertProject(row: HomeProjectEntity)

    @Query(
        """
        UPDATE asahome_projects SET status = :status, completedAt = :completedAt
        WHERE userId = :userId AND id = :projectId AND status = :expectedStatus
        """,
    )
    suspend fun transitionProject(
        userId: String,
        projectId: String,
        expectedStatus: String,
        status: String,
        completedAt: Long?,
    ): Int
}
