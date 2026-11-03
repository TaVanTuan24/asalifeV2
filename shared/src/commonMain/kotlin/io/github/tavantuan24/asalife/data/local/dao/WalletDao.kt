package io.github.tavantuan24.asalife.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import io.github.tavantuan24.asalife.data.local.entity.WalletTransactionEntity

@Dao
interface WalletDao {
    @Query("SELECT * FROM wallet_transactions WHERE idempotencyKey = :key LIMIT 1")
    suspend fun findByIdempotencyKey(key: String): WalletTransactionEntity?

    @Query("SELECT COALESCE(SUM(amountSigned), 0) FROM wallet_transactions WHERE userId = :userId")
    suspend fun balance(userId: String): Long

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(transaction: WalletTransactionEntity)

    @Query("SELECT COUNT(*) FROM wallet_transactions")
    suspend fun count(): Int

    @Query("SELECT * FROM wallet_transactions WHERE userId = :userId ORDER BY createdAt ASC, id ASC")
    suspend fun history(userId: String): List<WalletTransactionEntity>
}
