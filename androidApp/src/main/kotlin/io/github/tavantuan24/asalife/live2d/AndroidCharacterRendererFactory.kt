package io.github.tavantuan24.asalife.live2d

import android.content.Context
import android.content.res.AssetManager
import io.github.tavantuan24.asalife.BuildConfig
import io.github.tavantuan24.asalife.platform.CharacterRendererFactory
import io.github.tavantuan24.asalife.platform.Live2DModelInfo
import io.github.tavantuan24.asalife.platform.Live2DModelRegistry
import java.io.IOException

class AndroidCharacterRendererFactory(
    context: Context,
) : CharacterRendererFactory {
    private val assets = context.applicationContext.assets
    private val preferred: Live2DModelInfo? = Live2DModelRegistry.select(
        assetPaths = listOfNotNull(
            Live2DModelRegistry.ASA_MODEL_JSON.takeIf { assets.exists(it) },
            Live2DModelRegistry.HIYORI_MODEL_JSON.takeIf { assets.exists(it) },
        ),
        preferAsa = BuildConfig.LIVE2D_PREFER_ASA,
    )

    override fun preferredModel(): Live2DModelInfo? = preferred

    override fun isAvailable(): Boolean {
        if (!BuildConfig.LIVE2D_ENABLED || preferred == null) return false
        return Live2DCore.tryStart(assets)
    }

    override fun modelInfo(): Live2DModelInfo? = if (isAvailable()) preferred else null

    override fun modelFor(outfitAssetKey: String?): Live2DModelInfo? =
        Live2DModelRegistry.forOutfit(modelInfo(), outfitAssetKey) { assets.exists(it) }
}

private fun AssetManager.exists(path: String): Boolean = try {
    open(path).close()
    true
} catch (_: IOException) {
    false
}
