package io.github.tavantuan24.asalife.art

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class AssetCatalogTest {
    @Test
    fun allFiveExpressions_haveDistinctStableKeys() {
        val keys = AsaExpression.entries.map { it.assetKey }
        assertEquals(5, keys.size)
        assertEquals(keys.toSet().size, keys.size)
        assertEquals(
            listOf(
                "asa.pose.idle.v1",
                "asa.pose.happy.v1",
                "asa.pose.sleepy.v1",
                "asa.pose.talking.v1",
                "asa.pose.celebrating.v1",
            ),
            keys,
        )
        assertEquals("asa.base.v1", AssetCatalog.BASE_KEY)
        assertEquals("outfit.default.v1", AssetCatalog.DEFAULT_OUTFIT)
    }

    @Test
    fun unknownExpressionKey_fallsBackToIdle() {
        assertEquals(AsaExpression.IDLE, AssetCatalog.expressionFor("missing"))
        assertEquals(AsaExpression.IDLE, AssetCatalog.expressionFor(""))
        assertEquals(AsaExpression.HAPPY, AssetCatalog.expressionFor(AsaExpression.HAPPY.assetKey))
    }

    @Test
    fun unknownOutfitAndAccessory_useSafeLayers() {
        assertEquals(AssetCatalog.DEFAULT_OUTFIT, AssetCatalog.resolveOutfitKey(AssetCatalog.DEFAULT_OUTFIT))
        assertEquals(AssetCatalog.DEFAULT_OUTFIT, AssetCatalog.resolveOutfitKey("outfit.unknown.v1"))
        assertNull(AssetCatalog.resolveAccessoryKey(null))
        assertNull(AssetCatalog.resolveAccessoryKey(""))
        assertNull(AssetCatalog.resolveAccessoryKey("accessory.bow"))
        assertEquals(AsaExpression.TALKING, AssetCatalog.expressionFor(AsaExpression.TALKING.assetKey))
        assertEquals(AssetCatalog.BASE_KEY, AssetCatalog.BASE_KEY)
    }

    @Test
    fun wearableKeys_resolveWithoutChangingUnknownFallbacks() {
        assertEquals(AssetCatalog.SAKURA_OUTFIT, AssetCatalog.resolveOutfitKey(AssetCatalog.SAKURA_OUTFIT))
        assertEquals(AssetCatalog.BOW_ACCESSORY, AssetCatalog.resolveAccessoryKey(AssetCatalog.BOW_ACCESSORY))
        assertEquals(AssetCatalog.DEFAULT_OUTFIT, AssetCatalog.resolveOutfitKey("outfit.unknown.v1"))
        assertEquals(null, AssetCatalog.resolveAccessoryKey("accessory.unknown.v1"))
        assertEquals(null, AssetCatalog.resolveAccessoryKey(null))
        assertEquals(AsaExpression.HAPPY, AssetCatalog.expressionFor(AsaExpression.HAPPY.assetKey))
        assertEquals(AssetCatalog.DEFAULT_OUTFIT, AssetCatalog.resolveOutfitKey(AssetCatalog.DEFAULT_OUTFIT))
    }
}
