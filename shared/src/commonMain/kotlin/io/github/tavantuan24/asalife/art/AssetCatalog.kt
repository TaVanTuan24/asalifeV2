package io.github.tavantuan24.asalife.art

object AssetCatalog {
    const val BASE_KEY = "asa.base.v1"
    const val DEFAULT_OUTFIT = "outfit.default.v1"
    const val SAKURA_OUTFIT = "outfit.sakura.v1"
    const val EVENING_OUTFIT = "outfit.evening.v1"
    const val BOW_ACCESSORY = "accessory.bow.v1"
    const val STAR_ACCESSORY = "accessory.star.v1"
    const val COOKIE_FOOD = "food.cookie.v1"
    const val ONIGIRI_FOOD = "food.onigiri.v1"
    const val TEA_FOOD = "food.tea.v1"
    const val PLANT_DECOR = "decor.plant.v1"
    const val LAMP_DECOR = "decor.lamp.v1"
    const val WALLPAPER_DECOR = "decor.wallpaper.v1"
    const val DEFAULT_ROOM = "room.default.v1"

    fun expressionFor(assetKey: String): AsaExpression =
        AsaExpression.entries.firstOrNull { it.assetKey == assetKey } ?: AsaExpression.IDLE

    fun resolveOutfitKey(assetKey: String): String =
        if (assetKey == SAKURA_OUTFIT || assetKey == EVENING_OUTFIT || assetKey == DEFAULT_OUTFIT) {
            assetKey
        } else {
            DEFAULT_OUTFIT
        }

    fun resolveAccessoryKey(assetKey: String?): String? =
        if (assetKey == BOW_ACCESSORY || assetKey == STAR_ACCESSORY) assetKey else null

    fun resolveDecorationKey(assetKey: String?): String? = when (assetKey) {
        PLANT_DECOR, LAMP_DECOR, WALLPAPER_DECOR -> assetKey
        else -> null
    }

    fun itemArtworkFor(assetKey: String): ItemArtwork = when (assetKey) {
        SAKURA_OUTFIT -> ItemArtwork.SAKURA
        EVENING_OUTFIT -> ItemArtwork.EVENING
        BOW_ACCESSORY -> ItemArtwork.BOW
        STAR_ACCESSORY -> ItemArtwork.STAR
        COOKIE_FOOD -> ItemArtwork.COOKIE
        ONIGIRI_FOOD -> ItemArtwork.ONIGIRI
        TEA_FOOD -> ItemArtwork.TEA
        PLANT_DECOR -> ItemArtwork.PLANT
        LAMP_DECOR -> ItemArtwork.LAMP
        WALLPAPER_DECOR -> ItemArtwork.WALLPAPER
        else -> ItemArtwork.UNKNOWN
    }
}

enum class ItemArtwork {
    SAKURA,
    EVENING,
    BOW,
    STAR,
    COOKIE,
    ONIGIRI,
    TEA,
    PLANT,
    LAMP,
    WALLPAPER,
    UNKNOWN,
}
