package io.github.tavantuan24.asalife.data.local.entity.asahome

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

/** AsaHome catalog rows (ASAHOME_DATA_SCHEMA §2.1). Content, not user data; written only by the seeder. */
@Entity(tableName = "asahome_house_catalog")
data class HouseCatalogEntity(
    @PrimaryKey val id: String,
    val name: String,
    val price: Long,
    val tier: Int,
    val enabled: Boolean,
    val assetKey: String,
    val catalogVersion: Int,
)

@Entity(
    tableName = "asahome_room_catalog",
    primaryKeys = ["houseId", "roomId"],
    foreignKeys = [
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
data class RoomCatalogEntity(
    val houseId: String,
    val roomId: String,
    val name: String,
    val gridWidth: Int,
    val gridHeight: Int,
    val blockedTilesJson: String,
    val doorTilesJson: String,
    val defaultWallStyleId: String,
    val defaultFloorStyleId: String,
    val unlockedByDefault: Boolean,
    val sortOrder: Int,
)

@Entity(tableName = "asahome_furniture_catalog")
data class FurnitureCatalogEntity(
    @PrimaryKey val id: String,
    val name: String,
    val category: String,
    val price: Long,
    val footprintW: Int,
    val footprintH: Int,
    val allowedRotationsMask: Int,
    val layer: String,
    val hasSurface: Boolean,
    val walkable: Boolean,
    val interaction: String?,
    val interactionSpotsJson: String,
    val spriteKey: String,
    val minHouseTier: Int,
    val enabled: Boolean,
    val catalogVersion: Int,
)

@Entity(tableName = "asahome_meta")
data class HomeMetaEntity(
    @PrimaryKey val key: String,
    val value: String,
)
