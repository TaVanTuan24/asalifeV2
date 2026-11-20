package io.github.tavantuan24.asalife.art

import io.github.tavantuan24.asalife.data.local.ShopSeeds
import io.github.tavantuan24.asalife.domain.model.RoomSlot

object AssetCatalog {
    const val BASE_KEY = "asa.base.v1"
    const val DEFAULT_OUTFIT = "outfit.default.v1"
    const val PAJAMA_OUTFIT = "outfit.pajama.v1"
    const val OFFICE_OUTFIT = "outfit.office.v1"

    /** Live2D only: it swaps the model, so the 2D sprite keeps the default outfit. */
    const val XANHSM_OUTFIT = "outfit.xanhsm.v1"
    const val BERET_ACCESSORY = "accessory.beret.v1"
    const val GLASSES_ACCESSORY = "accessory.glasses.v1"
    const val BENTO_FOOD = "food.bento.v1"
    const val LATTE_FOOD = "food.latte.v1"
    const val CAKE_FOOD = "food.cake.v1"
    const val LAMP_DECOR = "decor.desk_lamp.v1"
    const val VASE_DECOR = "decor.vase.v1"
    const val NOTEBOOK_DECOR = "decor.notebook.v1"
    const val PILLOW_DECOR = "decor.pillow.v1"
    const val TEDDY_DECOR = "decor.teddy.v1"
    const val DEFAULT_ROOM = "room.bedroom.empty.v1"

    private val outfits = setOf(DEFAULT_OUTFIT, PAJAMA_OUTFIT, OFFICE_OUTFIT)

    fun expressionFor(assetKey: String): AsaExpression =
        AsaExpression.entries.firstOrNull { it.assetKey == assetKey } ?: AsaExpression.IDLE

    fun resolveOutfitKey(assetKey: String): String = if (assetKey in outfits) assetKey else DEFAULT_OUTFIT

    fun resolveHeadwearKey(assetKey: String?): String? =
        if (assetKey == BERET_ACCESSORY) assetKey else null

    fun resolveEyewearKey(assetKey: String?): String? =
        if (assetKey == GLASSES_ACCESSORY) assetKey else null

    fun resolveAccessoryKey(assetKey: String?): String? = resolveHeadwearKey(assetKey) ?: resolveEyewearKey(assetKey)

    fun resolveDecorationKey(assetKey: String?): String? = when (assetKey) {
        LAMP_DECOR, VASE_DECOR, NOTEBOOK_DECOR, PILLOW_DECOR, TEDDY_DECOR -> assetKey
        else -> null
    }

    fun roomSlotForAsset(assetKey: String?): RoomSlot? = when (assetKey) {
        LAMP_DECOR -> RoomSlot.LAMP
        VASE_DECOR -> RoomSlot.VASE
        NOTEBOOK_DECOR -> RoomSlot.NOTEBOOK
        PILLOW_DECOR -> RoomSlot.PILLOW
        TEDDY_DECOR -> RoomSlot.TEDDY
        else -> null
    }

    fun outfitId(assetKey: String): AsaOutfitId = when (resolveOutfitKey(assetKey)) {
        PAJAMA_OUTFIT -> AsaOutfitId.PAJAMA
        OFFICE_OUTFIT -> AsaOutfitId.OFFICE
        else -> AsaOutfitId.DEFAULT
    }

    fun itemArtworkFor(assetKey: String): ItemArtwork = when (assetKey) {
        PAJAMA_OUTFIT -> ItemArtwork.PAJAMA
        OFFICE_OUTFIT -> ItemArtwork.OFFICE
        XANHSM_OUTFIT -> ItemArtwork.XANHSM
        BERET_ACCESSORY -> ItemArtwork.BERET
        GLASSES_ACCESSORY -> ItemArtwork.GLASSES
        BENTO_FOOD -> ItemArtwork.BENTO
        LATTE_FOOD -> ItemArtwork.LATTE
        CAKE_FOOD -> ItemArtwork.CAKE
        LAMP_DECOR -> ItemArtwork.LAMP
        VASE_DECOR -> ItemArtwork.VASE
        NOTEBOOK_DECOR -> ItemArtwork.NOTEBOOK
        PILLOW_DECOR -> ItemArtwork.PILLOW
        TEDDY_DECOR -> ItemArtwork.TEDDY
        else -> ItemArtwork.UNKNOWN
    }

    fun resourceName(artwork: ItemArtwork): String? = when (artwork) {
        ItemArtwork.PAJAMA -> null
        ItemArtwork.OFFICE -> null
        ItemArtwork.XANHSM -> "item_xanhsm_uniform_256"
        ItemArtwork.BERET -> "icon_beret_256"
        ItemArtwork.GLASSES -> "icon_glasses_256"
        ItemArtwork.BENTO -> "item_bento_256"
        ItemArtwork.LATTE -> "item_latte_256"
        ItemArtwork.CAKE -> "item_strawberry_cake_256"
        ItemArtwork.LAMP -> "item_desk_lamp_256"
        ItemArtwork.VASE -> "item_sakura_vase_256"
        ItemArtwork.NOTEBOOK -> "item_sakura_notebook_256"
        ItemArtwork.PILLOW -> "item_sakura_pillow_256"
        ItemArtwork.TEDDY -> "item_teddy_bear_256"
        ItemArtwork.UNKNOWN -> null
    }

    fun enabledArtworkCoversSeeds(): Boolean =
        ShopSeeds.all.filter { it.enabled }.all { itemArtworkFor(it.assetKey) != ItemArtwork.UNKNOWN }
}

enum class ItemArtwork {
    PAJAMA,
    OFFICE,
    XANHSM,
    BERET,
    GLASSES,
    BENTO,
    LATTE,
    CAKE,
    LAMP,
    VASE,
    NOTEBOOK,
    PILLOW,
    TEDDY,
    UNKNOWN,
}
