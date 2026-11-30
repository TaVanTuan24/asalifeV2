package io.github.tavantuan24.asalife.feature.corner

import io.github.tavantuan24.asalife.art.AssetCatalog
import io.github.tavantuan24.asalife.domain.model.CompanionEquipment
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class OutfitModelChangeTest {
    private fun wearing(key: String?) = CompanionEquipment(outfitAssetKey = key)

    @Test
    fun onlyASwapToAnotherLive2DModelCounts() {
        // The first equipment seen (opening the shop) is not a change.
        assertFalse(outfitModelChanged(null, wearing(AssetCatalog.YUKATA_OUTFIT)))
        assertTrue(outfitModelChanged(wearing(null), wearing(AssetCatalog.YUKATA_OUTFIT)))
        assertTrue(outfitModelChanged(wearing(AssetCatalog.YUKATA_OUTFIT), wearing(AssetCatalog.HOODIE_OUTFIT)))
        assertTrue(outfitModelChanged(wearing(AssetCatalog.HOODIE_OUTFIT), wearing(null)))
        // Same model: a refresh, or the default outfit written two ways.
        assertFalse(outfitModelChanged(wearing(AssetCatalog.YUKATA_OUTFIT), wearing(AssetCatalog.YUKATA_OUTFIT)))
        assertFalse(outfitModelChanged(wearing(null), wearing(AssetCatalog.DEFAULT_OUTFIT)))
        // An accessory change keeps the model.
        assertFalse(
            outfitModelChanged(wearing(AssetCatalog.TET_OUTFIT), wearing(AssetCatalog.TET_OUTFIT).copy(accessoryAssetKey = AssetCatalog.BERET_ACCESSORY)),
        )
    }
}
