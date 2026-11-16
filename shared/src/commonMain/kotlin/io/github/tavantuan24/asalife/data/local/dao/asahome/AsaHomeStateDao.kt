package io.github.tavantuan24.asalife.data.local.dao.asahome

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Upsert
import io.github.tavantuan24.asalife.data.local.entity.asahome.HomeStateEntity
import io.github.tavantuan24.asalife.data.local.entity.asahome.OwnedHouseEntity
import io.github.tavantuan24.asalife.data.local.entity.asahome.RoomAppearanceEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface AsaHomeStateDao {
    @Query("SELECT * FROM asahome_state WHERE userId = :userId")
    suspend fun state(userId: String): HomeStateEntity?

    @Query("SELECT * FROM asahome_state WHERE userId = :userId")
    fun observeState(userId: String): Flow<HomeStateEntity?>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertStateIgnore(row: HomeStateEntity): Long

    @Query(
        """
        UPDATE asahome_state SET layoutRevision = layoutRevision + 1, updatedAt = :now
        WHERE userId = :userId AND layoutRevision = :expected
        """,
    )
    suspend fun bumpRevision(userId: String, expected: Long, now: Long): Int

    @Query(
        """
        UPDATE asahome_state SET activeHouseId = :houseId, activeRoomId = :roomId, updatedAt = :now
        WHERE userId = :userId
        """,
    )
    suspend fun setActive(userId: String, houseId: String, roomId: String, now: Long): Int

    @Query(
        """
        UPDATE asahome_state SET asaRoomId = :roomId, asaX = :x, asaY = :y, asaFacing = :facing, updatedAt = :now
        WHERE userId = :userId
        """,
    )
    suspend fun setAsaPosition(userId: String, roomId: String?, x: Int?, y: Int?, facing: String?, now: Long): Int

    @Query("SELECT * FROM asahome_owned_houses WHERE userId = :userId ORDER BY acquiredAt ASC, houseId ASC")
    suspend fun ownedHouses(userId: String): List<OwnedHouseEntity>

    @Query("SELECT * FROM asahome_owned_houses WHERE userId = :userId ORDER BY acquiredAt ASC, houseId ASC")
    fun observeOwnedHouses(userId: String): Flow<List<OwnedHouseEntity>>

    @Query("SELECT * FROM asahome_owned_houses WHERE userId = :userId AND houseId = :houseId")
    suspend fun ownedHouse(userId: String, houseId: String): OwnedHouseEntity?

    @Query(
        """
        SELECT MAX(c.tier) FROM asahome_owned_houses o
        JOIN asahome_house_catalog c ON c.id = o.houseId
        WHERE o.userId = :userId
        """,
    )
    suspend fun maxOwnedTier(userId: String): Int?

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertOwnedHouse(row: OwnedHouseEntity)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertOwnedHouseIgnore(row: OwnedHouseEntity): Long

    @Query("SELECT * FROM asahome_room_appearance WHERE userId = :userId AND houseId = :houseId")
    suspend fun appearances(userId: String, houseId: String): List<RoomAppearanceEntity>

    @Query("SELECT * FROM asahome_room_appearance WHERE userId = :userId AND houseId = :houseId")
    fun observeAppearances(userId: String, houseId: String): Flow<List<RoomAppearanceEntity>>

    @Upsert
    suspend fun upsertAppearance(row: RoomAppearanceEntity)
}
