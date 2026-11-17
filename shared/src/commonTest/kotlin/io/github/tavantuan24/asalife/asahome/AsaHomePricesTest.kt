package io.github.tavantuan24.asalife.asahome

import io.github.tavantuan24.asalife.asahome.catalog.AsaHomeCatalog
import io.github.tavantuan24.asalife.asahome.economy.AsaHomePrices
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class AsaHomePricesTest {
    private val catalog = AsaHomeCatalog.default

    @Test
    fun catalogVersion_isThePriceTableVersion() {
        assertEquals(AsaHomePrices.CATALOG_VERSION, catalog.version)
        assertEquals(2, AsaHomePrices.CATALOG_VERSION)
    }

    @Test
    fun everyCatalogItem_hasAPrice_andTheTableHasNoOrphans() {
        assertEquals(AsaHomePrices.houses.keys, catalog.houses.map { it.id }.toSet())
        catalog.houses.forEach { h ->
            assertEquals(AsaHomePrices.house(h.id), h.price, h.id)
        }
        assertEquals(AsaHomePrices.furniture.keys, catalog.furniture.map { it.id }.toSet())
        catalog.furniture.forEach { f ->
            assertEquals(AsaHomePrices.furniture(f.id), f.price, f.id)
        }
        assertEquals(AsaHomePrices.projects.keys, catalog.projects.map { it.id }.toSet())
        catalog.projects.forEach { p ->
            assertEquals(AsaHomePrices.project(p.id), p.cost, p.id)
        }
    }

    @Test
    fun bands_matchTheFewDaysToFewWeeksRule() {
        assertEquals(0L, AsaHomePrices.STARTER_ROOM)
        assertEquals(4, AsaHomePrices.COZY_STUDIO / AsaHomePrices.DAILY_INCOME)
        assertEquals(8, AsaHomePrices.MODERN_APARTMENT / AsaHomePrices.DAILY_INCOME)
        assertEquals(15, AsaHomePrices.TOWNHOUSE / AsaHomePrices.DAILY_INCOME)
        assertEquals(21, AsaHomePrices.DREAM_VILLA / AsaHomePrices.DAILY_INCOME)
        assertTrue(AsaHomePrices.furniture.values.all { it > 0L })
        assertTrue(AsaHomePrices.furniture.values.max() <= 1_000L)
        assertTrue(AsaHomePrices.furniture.getValue("plant_small_a") <= 2 * AsaHomePrices.DAILY_INCOME)
        assertTrue(AsaHomePrices.furniture.getValue("sofa_pink") in 400L..700L)
        assertEquals(1_000L, AsaHomePrices.furniture.getValue("tv_modern"))
        assertEquals(500L, AsaHomePrices.DEBUG_GRANT)
        assertEquals("GRANT", AsaHomePrices.DEBUG_TYPE)
        assertEquals("ASAHOME_DEBUG", AsaHomePrices.DEBUG_SOURCE)
    }
}
