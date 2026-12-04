package io.github.tavantuan24.asalife.art

import io.github.tavantuan24.asalife.domain.model.ShopSeeds
import io.github.tavantuan24.asalife.domain.model.ItemType
import kotlin.test.Test
import kotlin.test.assertEquals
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
        assertEquals(AssetCatalog.PAJAMA_OUTFIT, AssetCatalog.resolveOutfitKey(AssetCatalog.PAJAMA_OUTFIT))
        assertEquals(AssetCatalog.BERET_ACCESSORY, AssetCatalog.resolveAccessoryKey(AssetCatalog.BERET_ACCESSORY))
        assertEquals(AssetCatalog.DEFAULT_OUTFIT, AssetCatalog.resolveOutfitKey("outfit.unknown.v1"))
        assertEquals(null, AssetCatalog.resolveAccessoryKey("accessory.unknown.v1"))
        assertEquals(null, AssetCatalog.resolveAccessoryKey(null))
        assertEquals(AsaExpression.HAPPY, AssetCatalog.expressionFor(AsaExpression.HAPPY.assetKey))
        assertEquals(AssetCatalog.DEFAULT_OUTFIT, AssetCatalog.resolveOutfitKey(AssetCatalog.DEFAULT_OUTFIT))
    }

    @Test
    fun tenCatalogKeys_matchFixedPricesAndEveryArtworkIsRegistered() {
        val items = ShopSeeds.all
        assertEquals(20, items.size)
        assertEquals(items.map { it.id }.toSet().size, 20)
        assertEquals(items.map { it.assetKey }.toSet().size, 20)
        assertEquals(setOf("outfit_xanhsm"), items.filter { !it.enabled }.map { it.id }.toSet())
        assertEquals(12, items.count { it.type == ItemType.OUTFIT || it.type == ItemType.ACCESSORY })
        assertEquals(3, items.count { it.type == ItemType.FOOD })
        assertEquals(5, items.count { it.type == ItemType.DECORATION })
        val expected = mapOf(
            "outfit_pajama" to 150L,
            "outfit_office" to 250L,
            "outfit_xanhsm" to 300L,
            "outfit_beret_glasses" to 200L,
            "outfit_hoodie" to 250L,
            "outfit_school" to 250L,
            "outfit_sport" to 250L,
            "outfit_tet" to 300L,
            "outfit_christmas" to 300L,
            "outfit_yukata" to 400L,
            "accessory_beret" to 80L,
            "accessory_glasses" to 120L,
            "food_bento" to 30L,
            "food_latte" to 45L,
            "food_cake" to 60L,
            "decor_desk_lamp" to 150L,
            "decor_vase" to 100L,
            "decor_notebook" to 80L,
            "decor_pillow" to 120L,
            "decor_teddy" to 200L,
        )
        items.forEach { item ->
            assertEquals(expected.getValue(item.id), item.price)
            assertTrue(AssetCatalog.itemArtworkFor(item.assetKey) != ItemArtwork.UNKNOWN)
            assertTrue(item.price in 30L..400L)
        }
        assertTrue(AssetCatalog.enabledArtworkCoversSeeds())
    }

    @Test
    fun allNewLayers_resolveAndUnknownKeysKeepSafeFallbacks() {
        assertEquals(AssetCatalog.OFFICE_OUTFIT, AssetCatalog.resolveOutfitKey(AssetCatalog.OFFICE_OUTFIT))
        assertEquals(AssetCatalog.GLASSES_ACCESSORY, AssetCatalog.resolveEyewearKey(AssetCatalog.GLASSES_ACCESSORY))
        assertEquals(AssetCatalog.VASE_DECOR, AssetCatalog.resolveDecorationKey(AssetCatalog.VASE_DECOR))
        assertEquals(AssetCatalog.LAMP_DECOR, AssetCatalog.resolveDecorationKey(AssetCatalog.LAMP_DECOR))
        assertEquals(AssetCatalog.TEDDY_DECOR, AssetCatalog.resolveDecorationKey(AssetCatalog.TEDDY_DECOR))
        assertEquals(AssetCatalog.DEFAULT_OUTFIT, AssetCatalog.resolveOutfitKey("missing"))
        assertEquals(null, AssetCatalog.resolveAccessoryKey("missing"))
        assertEquals(null, AssetCatalog.resolveDecorationKey(null))
        assertEquals(ItemArtwork.UNKNOWN, AssetCatalog.itemArtworkFor("missing"))
        assertEquals(5, AsaExpression.entries.size)
        assertEquals("room.bedroom.empty.v1", AssetCatalog.DEFAULT_ROOM)
    }
}
