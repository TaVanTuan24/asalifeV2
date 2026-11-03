package io.github.tavantuan24.asalife.art

object AssetCatalog {
    const val BASE_KEY = "asa.base.v1"
    const val DEFAULT_OUTFIT = "outfit.default.v1"
    const val SAKURA_OUTFIT = "outfit.sakura.v1"
    const val BOW_ACCESSORY = "accessory.bow.v1"

    fun expressionFor(assetKey: String): AsaExpression =
        AsaExpression.entries.firstOrNull { it.assetKey == assetKey } ?: AsaExpression.IDLE

    fun resolveOutfitKey(assetKey: String): String =
        if (assetKey == SAKURA_OUTFIT || assetKey == DEFAULT_OUTFIT) assetKey else DEFAULT_OUTFIT

    fun resolveAccessoryKey(assetKey: String?): String? =
        if (assetKey == BOW_ACCESSORY) assetKey else null
}
