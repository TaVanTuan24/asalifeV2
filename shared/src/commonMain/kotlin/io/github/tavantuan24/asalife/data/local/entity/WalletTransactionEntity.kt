package io.github.tavantuan24.asalife.data.local.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "wallet_transactions",
    foreignKeys = [
        ForeignKey(
            entity = UserProfileEntity::class,
            parentColumns = ["id"],
            childColumns = ["userId"],
            onUpdate = ForeignKey.NO_ACTION,
            onDelete = ForeignKey.NO_ACTION,
        ),
    ],
    indices = [
        Index(value = ["idempotencyKey"], unique = true, name = "index_wallet_transactions_idempotencyKey"),
        Index(value = ["userId", "createdAt"], name = "index_wallet_transactions_userId_createdAt"),
    ],
)
data class WalletTransactionEntity(
    @PrimaryKey val id: String,
    val userId: String,
    val type: String,
    val amountSigned: Long,
    val sourceType: String,
    val sourceId: String,
    val createdAt: Long,
    val idempotencyKey: String,
    val questId: String? = null,
    val localDate: String? = null,
    val attempt: Int? = null,
    val zoneAtAward: String? = null,
)
