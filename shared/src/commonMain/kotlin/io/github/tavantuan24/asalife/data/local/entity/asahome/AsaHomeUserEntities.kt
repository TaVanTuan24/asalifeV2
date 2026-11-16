package io.github.tavantuan24.asalife.data.local.entity.asahome

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import io.github.tavantuan24.asalife.data.local.entity.UserProfileEntity
import io.github.tavantuan24.asalife.data.local.entity.WalletTransactionEntity

/** AsaHome per-user state (ASAHOME_DATA_SCHEMA §2.2). Money lives only in `wallet_transactions`. */
@Entity(
    tableName = "asahome_owned_houses",
    primaryKeys = ["userId", "houseId"],
    foreignKeys = [
        ForeignKey(
            entity = UserProfileEntity::class,
            parentColumns = ["id"],
            childColumns = ["userId"],
            onUpdate = ForeignKey.NO_ACTION,
            onDelete = ForeignKey.NO_ACTION,
        ),
        ForeignKey(
            entity = HouseCatalogEntity::class,
            parentColumns = ["id"],
            childColumns = ["houseId"],
            onUpdate = ForeignKey.NO_ACTION,
            onDelete = ForeignKey.NO_ACTION,
        ),
    ],
    indices = [Index(value = ["houseId"])],
)
data class OwnedHouseEntity(
    val userId: String,
    val houseId: String,
    val acquiredAt: Long,
    val purchaseTransactionId: String?,
)

@Entity(
    tableName = "asahome_state",
    foreignKeys = [
        ForeignKey(
            entity = UserProfileEntity::class,
            parentColumns = ["id"],
            childColumns = ["userId"],
            onUpdate = ForeignKey.NO_ACTION,
            onDelete = ForeignKey.NO_ACTION,
        ),
    ],
)
data class HomeStateEntity(
    @PrimaryKey val userId: String,
    val activeHouseId: String,
    val activeRoomId: String,
    val layoutRevision: Long,
    val asaRoomId: String?,
    val asaX: Int?,
    val asaY: Int?,
    val asaFacing: String?,
    val updatedAt: Long,
)

@Entity(
    tableName = "asahome_furniture_inventory",
    primaryKeys = ["userId", "furnitureId"],
    foreignKeys = [
        ForeignKey(
            entity = UserProfileEntity::class,
            parentColumns = ["id"],
            childColumns = ["userId"],
            onUpdate = ForeignKey.NO_ACTION,
            onDelete = ForeignKey.NO_ACTION,
        ),
        ForeignKey(
            entity = FurnitureCatalogEntity::class,
            parentColumns = ["id"],
            childColumns = ["furnitureId"],
            onUpdate = ForeignKey.NO_ACTION,
            onDelete = ForeignKey.NO_ACTION,
        ),
    ],
    indices = [Index(value = ["furnitureId"])],
)
data class FurnitureInventoryEntity(
    val userId: String,
    val furnitureId: String,
    val quantity: Long,
)

@Entity(
    tableName = "asahome_placements",
    foreignKeys = [
        ForeignKey(
            entity = UserProfileEntity::class,
            parentColumns = ["id"],
            childColumns = ["userId"],
            onUpdate = ForeignKey.NO_ACTION,
            onDelete = ForeignKey.NO_ACTION,
        ),
        ForeignKey(
            entity = FurnitureCatalogEntity::class,
            parentColumns = ["id"],
            childColumns = ["furnitureId"],
            onUpdate = ForeignKey.NO_ACTION,
            onDelete = ForeignKey.NO_ACTION,
        ),
    ],
    indices = [
        Index(value = ["userId", "houseId", "roomId"]),
        Index(value = ["furnitureId"]),
        Index(value = ["parentPlacementId"]),
    ],
)
data class PlacementEntity(
    @PrimaryKey val id: String,
    val userId: String,
    val houseId: String,
    val roomId: String,
    val furnitureId: String,
    val gridX: Int,
    val gridY: Int,
    val rotation: Int,
    val layer: String,
    val parentPlacementId: String?,
    val placedAt: Long,
    val updatedAt: Long,
)

@Entity(
    tableName = "asahome_room_appearance",
    primaryKeys = ["userId", "houseId", "roomId"],
    foreignKeys = [
        ForeignKey(
            entity = UserProfileEntity::class,
            parentColumns = ["id"],
            childColumns = ["userId"],
            onUpdate = ForeignKey.NO_ACTION,
            onDelete = ForeignKey.NO_ACTION,
        ),
    ],
)
data class RoomAppearanceEntity(
    val userId: String,
    val houseId: String,
    val roomId: String,
    val wallStyleId: String,
    val floorStyleId: String,
    val updatedAt: Long,
)

@Entity(
    tableName = "asahome_projects",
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
        Index(value = ["userId", "houseId"]),
        Index(value = ["userId", "projectDefId"], unique = true),
    ],
)
data class HomeProjectEntity(
    @PrimaryKey val id: String,
    val userId: String,
    val houseId: String,
    val projectDefId: String,
    val status: String,
    val startedAt: Long,
    val completedAt: Long?,
    val purchaseTransactionId: String?,
)

@Entity(
    tableName = "asahome_purchases",
    foreignKeys = [
        ForeignKey(
            entity = UserProfileEntity::class,
            parentColumns = ["id"],
            childColumns = ["userId"],
            onUpdate = ForeignKey.NO_ACTION,
            onDelete = ForeignKey.NO_ACTION,
        ),
        ForeignKey(
            entity = WalletTransactionEntity::class,
            parentColumns = ["id"],
            childColumns = ["transactionId"],
            onUpdate = ForeignKey.NO_ACTION,
            onDelete = ForeignKey.NO_ACTION,
        ),
    ],
    indices = [
        Index(value = ["transactionId"], unique = true),
        Index(value = ["userId", "createdAt"]),
    ],
)
data class HomePurchaseEntity(
    @PrimaryKey val operationId: String,
    val userId: String,
    val kind: String,
    val itemId: String,
    val quantity: Long,
    val unitPrice: Long,
    val transactionId: String,
    val createdAt: Long,
)
