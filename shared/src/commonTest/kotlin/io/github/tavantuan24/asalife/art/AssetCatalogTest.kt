package io.github.tavantuan24.asalife.art

import kotlin.test.Test
import kotlin.test.assertEquals
import io.github.tavantuan24.asalife.data.local.ShopSeeds
import io.github.tavantuan24.asalife.domain.model.ItemType
import kotlin.test.assertNull
import kotlin.test.assertTrue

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

    @Test
    fun tenCatalogKeys_matchFixedPricesAndEveryArtworkIsRegistered() {
        val items = ShopSeeds.all
        assertEquals(10, items.size)
        assertEquals(items.map { it.id }.toSet().size, 10)
        assertEquals(items.map { it.assetKey }.toSet().size, 10)
        assertTrue(items.all { it.enabled })
        assertEquals(4, items.count { it.type == ItemType.OUTFIT || it.type == ItemType.ACCESSORY })
        assertEquals(3, items.count { it.type == ItemType.FOOD })
        assertEquals(3, items.count { it.type == ItemType.DECORATION })
        val expected = mapOf(
            "outfit_sakura" to 150L,
            "outfit_evening" to 250L,
            "accessory_bow" to 80L,
            "accessory_star" to 120L,
            "food_cookie" to 30L,
            "food_onigiri" to 45L,
            "food_tea" to 60L,
            "decor_plant" to 100L,
            "decor_lamp" to 150L,
            "decor_wallpaper" to 200L,
        )
        items.forEach { item ->
            assertEquals(expected.getValue(item.id), item.price)
            assertTrue(AssetCatalog.itemArtworkFor(item.assetKey) != ItemArtwork.UNKNOWN)
        }
    }

    @Test
    fun allNewLayers_resolveAndUnknownKeysKeepSafeFallbacks() {
        assertEquals(AssetCatalog.EVENING_OUTFIT, AssetCatalog.resolveOutfitKey(AssetCatalog.EVENING_OUTFIT))
        assertEquals(AssetCatalog.STAR_ACCESSORY, AssetCatalog.resolveAccessoryKey(AssetCatalog.STAR_ACCESSORY))
        assertEquals(AssetCatalog.PLANT_DECOR, AssetCatalog.resolveDecorationKey(AssetCatalog.PLANT_DECOR))
        assertEquals(AssetCatalog.LAMP_DECOR, AssetCatalog.resolveDecorationKey(AssetCatalog.LAMP_DECOR))
        assertEquals(AssetCatalog.WALLPAPER_DECOR, AssetCatalog.resolveDecorationKey(AssetCatalog.WALLPAPER_DECOR))
        assertEquals(AssetCatalog.DEFAULT_OUTFIT, AssetCatalog.resolveOutfitKey("missing"))
        assertEquals(null, AssetCatalog.resolveAccessoryKey("missing"))
        assertEquals(null, AssetCatalog.resolveDecorationKey(null))
        assertEquals(ItemArtwork.UNKNOWN, AssetCatalog.itemArtworkFor("missing"))
        assertEquals(5, AsaExpression.entries.size)
        assertEquals("room.default.v1", AssetCatalog.DEFAULT_ROOM)
    }
}
