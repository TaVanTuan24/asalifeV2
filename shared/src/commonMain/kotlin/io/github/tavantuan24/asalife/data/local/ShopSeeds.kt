package io.github.tavantuan24.asalife.data.local

data class ShopSeed(
    val id: String,
    val type: String,
    val name: String,
    val price: Long,
    val assetKey: String,
    val isConsumable: Boolean,
    val enabled: Boolean,
)

object ShopSeeds {
    val all: List<ShopSeed> = listOf(
        ShopSeed("outfit_sakura", "OUTFIT", "Váy hoa anh đào", 150L, "outfit.sakura.v1", false, true),
        ShopSeed("outfit_evening", "OUTFIT", "Váy buổi tối", 250L, "outfit.evening.v1", false, false),
        ShopSeed("accessory_bow", "ACCESSORY", "Nơ hồng", 80L, "accessory.bow.v1", false, true),
        ShopSeed("accessory_star", "ACCESSORY", "Kẹp sao", 120L, "accessory.star.v1", false, false),
        ShopSeed("food_cookie", "FOOD", "Bánh quy", 30L, "food.cookie.v1", true, false),
        ShopSeed("food_onigiri", "FOOD", "Cơm nắm", 45L, "food.onigiri.v1", true, false),
        ShopSeed("food_tea", "FOOD", "Trà ấm", 60L, "food.tea.v1", true, false),
        ShopSeed("decor_plant", "DECORATION", "Chậu cây nhỏ", 100L, "decor.plant.v1", false, false),
        ShopSeed("decor_lamp", "DECORATION", "Đèn bàn", 150L, "decor.lamp.v1", false, false),
        ShopSeed("decor_wallpaper", "DECORATION", "Giấy dán tường", 200L, "decor.wallpaper.v1", false, false),
    )
}
