package io.github.tavantuan24.asalife.data.local

import io.github.tavantuan24.asalife.domain.model.RoomSlot

data class ShopSeed(
    val id: String,
    val type: String,
    val name: String,
    val price: Long,
    val assetKey: String,
    val isConsumable: Boolean,
    val enabled: Boolean,
    val roomSlot: RoomSlot? = null,
    val wearSlot: WearSlot? = null,
)

enum class WearSlot {
    HEADWEAR,
    EYEWEAR,
}

object ShopSeeds {
    val all: List<ShopSeed> = listOf(
        ShopSeed("outfit_pajama", "OUTFIT", "Bộ đồ ngủ", 150L, "outfit.pajama.v1", false, true),
        ShopSeed("outfit_office", "OUTFIT", "Đồ công sở", 250L, "outfit.office.v1", false, true),
        ShopSeed("outfit_xanhsm", "OUTFIT", "Đồng phục Xanh SM", 300L, "outfit.xanhsm.v1", false, true),
        ShopSeed("accessory_beret", "ACCESSORY", "Mũ beret", 80L, "accessory.beret.v1", false, true, wearSlot = WearSlot.HEADWEAR),
        ShopSeed("accessory_glasses", "ACCESSORY", "Kính tròn", 120L, "accessory.glasses.v1", false, true, wearSlot = WearSlot.EYEWEAR),
        ShopSeed("food_bento", "FOOD", "Cơm hộp", 30L, "food.bento.v1", true, true),
        ShopSeed("food_latte", "FOOD", "Latte", 45L, "food.latte.v1", true, true),
        ShopSeed("food_cake", "FOOD", "Bánh dâu", 60L, "food.cake.v1", true, true),
        ShopSeed("decor_desk_lamp", "DECORATION", "Đèn bàn", 150L, "decor.desk_lamp.v1", false, true, roomSlot = RoomSlot.LAMP),
        ShopSeed("decor_vase", "DECORATION", "Bình hoa anh đào", 100L, "decor.vase.v1", false, true, roomSlot = RoomSlot.VASE),
        ShopSeed("decor_notebook", "DECORATION", "Sổ anh đào", 80L, "decor.notebook.v1", false, true, roomSlot = RoomSlot.NOTEBOOK),
        ShopSeed("decor_pillow", "DECORATION", "Gối anh đào", 120L, "decor.pillow.v1", false, true, roomSlot = RoomSlot.PILLOW),
        ShopSeed("decor_teddy", "DECORATION", "Gấu bông", 200L, "decor.teddy.v1", false, true, roomSlot = RoomSlot.TEDDY),
    )

    /** Owned by every user without buying (no wallet transaction); the shop shows them as "Đã có". */
    val gifted: Set<String> = setOf("outfit_xanhsm")

    fun byId(id: String): ShopSeed? = all.firstOrNull { it.id == id }

    fun roomSlotFor(id: String): RoomSlot? = byId(id)?.roomSlot

    fun wearSlotFor(id: String): WearSlot? = byId(id)?.wearSlot
}
