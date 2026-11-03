package io.github.tavantuan24.asalife.data.local.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index

@Entity(
    tableName = "item_consumptions",
    primaryKeys = ["userId", "operationId"],
    foreignKeys = [
        ForeignKey(
            entity = UserProfileEntity::class,
            parentColumns = ["id"],
            childColumns = ["userId"],
            onUpdate = ForeignKey.NO_ACTION,
            onDelete = ForeignKey.NO_ACTION,
        ),
        ForeignKey(
            entity = ShopItemEntity::class,
            parentColumns = ["id"],
            childColumns = ["itemId"],
            onUpdate = ForeignKey.NO_ACTION,
            onDelete = ForeignKey.NO_ACTION,
        ),
    ],
    indices = [
        Index(value = ["itemId"], name = "index_item_consumptions_itemId"),
    ],
)
data class ItemConsumptionEntity(
    val userId: String,
    val operationId: String,
    val itemId: String,
    val createdAt: Long,
)
