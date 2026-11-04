package io.github.tavantuan24.asalife.data.local.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "companion_states",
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
            childColumns = ["equippedOutfitId"],
            onUpdate = ForeignKey.NO_ACTION,
            onDelete = ForeignKey.NO_ACTION,
        ),
        ForeignKey(
            entity = ShopItemEntity::class,
            parentColumns = ["id"],
            childColumns = ["equippedAccessoryId"],
            onUpdate = ForeignKey.NO_ACTION,
            onDelete = ForeignKey.NO_ACTION,
        ),
        ForeignKey(
            entity = ShopItemEntity::class,
            parentColumns = ["id"],
            childColumns = ["equippedDecorationId"],
            onUpdate = ForeignKey.NO_ACTION,
            onDelete = ForeignKey.NO_ACTION,
        ),
        ForeignKey(
            entity = ShopItemEntity::class,
            parentColumns = ["id"],
            childColumns = ["equippedEyewearId"],
            onUpdate = ForeignKey.NO_ACTION,
            onDelete = ForeignKey.NO_ACTION,
        ),
    ],
    indices = [
        Index(value = ["equippedOutfitId"], name = "index_companion_states_equippedOutfitId"),
        Index(value = ["equippedAccessoryId"], name = "index_companion_states_equippedAccessoryId"),
        Index(value = ["equippedDecorationId"], name = "index_companion_states_equippedDecorationId"),
        Index(value = ["equippedEyewearId"], name = "index_companion_states_equippedEyewearId"),
    ],
)
data class CompanionStateEntity(
    @PrimaryKey val userId: String,
    val mood: String,
    val currentPose: String,
    val equippedOutfitId: String?,
    val equippedAccessoryId: String?,
    @Deprecated("Use decoration_slots. Kept so existing rows still match the v3 column.")
    val equippedDecorationId: String?,
    val updatedAt: Long,
    val equippedEyewearId: String? = null,
)
