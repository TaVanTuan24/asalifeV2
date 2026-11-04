package io.github.tavantuan24.asalife.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "shop_items")
data class ShopItemEntity(
    @PrimaryKey val id: String,
    val type: String,
    val name: String,
    val price: Long,
    val assetKey: String,
    val isConsumable: Boolean,
    val enabled: Boolean,
    val roomSlot: String? = null,
)
