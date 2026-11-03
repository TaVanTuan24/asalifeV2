package io.github.tavantuan24.asalife.art

object AssetCatalog {
    const val BASE_KEY = "asa.base.v1"
    const val DEFAULT_OUTFIT = "outfit.default.v1"

    fun expressionFor(assetKey: String): AsaExpression =
        AsaExpression.entries.firstOrNull { it.assetKey == assetKey } ?: AsaExpression.IDLE

    fun resolveOutfitKey(assetKey: String): String =
        if (assetKey == DEFAULT_OUTFIT) DEFAULT_OUTFIT else DEFAULT_OUTFIT

    fun resolveAccessoryKey(assetKey: String?): String? = null
}
