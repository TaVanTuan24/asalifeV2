package io.github.tavantuan24.asalife.asahome

import io.github.tavantuan24.asalife.asahome.catalog.AsaHomeCatalog
import io.github.tavantuan24.asalife.asahome.economy.AsaHomePrices
import io.github.tavantuan24.asalife.asahome.catalog.CatalogValidator
import io.github.tavantuan24.asalife.asahome.catalog.Footprint
import io.github.tavantuan24.asalife.asahome.catalog.FurnitureCategory
import io.github.tavantuan24.asalife.asahome.catalog.GridPos
import io.github.tavantuan24.asalife.asahome.catalog.HomeCatalog
import io.github.tavantuan24.asalife.asahome.catalog.InteractionKind
import io.github.tavantuan24.asalife.asahome.catalog.PlacementLayer
import io.github.tavantuan24.asalife.asahome.projects.ProjectKind
import io.github.tavantuan24.asalife.domain.usecase.DailyQuestPolicy
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class AsaHomeCatalogTest {
    private val catalog = AsaHomeCatalog.default
    private val questIds = DailyQuestPolicy.seededQuests.map { it.id }.toSet()

    @Test
    fun bundledCatalog_passesStructuralValidation() {
        assertEquals(emptyList(), CatalogValidator.validate(catalog, questIds))
    }

    @Test
    fun houses_matchPriceTableAndTiers() {
        assertEquals(
            listOf(
                "starter_room" to AsaHomePrices.STARTER_ROOM,
                "cozy_studio" to AsaHomePrices.COZY_STUDIO,
                "modern_apartment" to AsaHomePrices.MODERN_APARTMENT,
                "townhouse" to AsaHomePrices.TOWNHOUSE,
                "dream_villa" to AsaHomePrices.DREAM_VILLA,
            ),
            catalog.houses.map { it.id to it.price },
        )
        assertEquals(listOf(0, 1, 2, 3, 4), catalog.houses.map { it.tier })
        assertTrue(catalog.house("starter_room")!!.isFree)
    }

    @Test
    fun atLeastThreePurchasableHouses_withDistinctFloorAreas() {
        val purchasable = catalog.houses.filter { !it.isFree }
        assertTrue(purchasable.size >= 3)
        val areas = catalog.houses.map { h -> catalog.rooms(h.id).filter { it.unlockedByDefault }.sumOf { it.gridWidth * it.gridHeight } }
        assertEquals(areas.size, areas.toSet().size, "every house has a distinct default floor area: $areas")
        assertEquals(areas.sorted(), areas, "bigger tiers are bigger homes")
    }

    @Test
    fun furniture_countAndCoverage() {
        assertTrue(catalog.furniture.size in 30..50, "30–50 items, got ${catalog.furniture.size}")
        assertEquals(FurnitureCategory.entries.toSet(), catalog.furniture.map { it.category }.toSet())
        assertEquals(InteractionKind.entries.toSet(), catalog.furniture.mapNotNull { it.interaction }.toSet())
        assertEquals(PlacementLayer.entries.toSet(), catalog.furniture.map { it.layer }.toSet())
        assertTrue(catalog.furniture.count { it.walkable } >= 2)
        assertTrue(catalog.furniture.count { it.hasSurface } >= 3)
        // Starter tier must offer a SLEEP, SIT and READ item so Asa has 3 interactions from day one.
        val starterInteractions = catalog.furniture.filter { it.minHouseTier == 0 && it.requiresProjectId == null }.mapNotNull { it.interaction }.toSet()
        assertEquals(InteractionKind.entries.toSet(), starterInteractions)
        // Placeholder sprite keys equal the id until Agent 02's manifest lands.
        assertTrue(catalog.furniture.all { it.spriteKey == it.id })
    }

    @Test
    fun everyFurnitureFitsInTheStarterRoom_orItsTierHasSpace() {
        catalog.furniture.forEach { f ->
            val minSide = catalog.houses.filter { it.tier >= f.minHouseTier }
                .flatMap { catalog.rooms(it.id) }.maxOf { minOf(it.gridWidth, it.gridHeight) }
            assertTrue(maxOf(f.footprint.w, f.footprint.h) <= minSide, "${f.id} fits somewhere")
        }
    }

    @Test
    fun projects_coverAllSixKinds_andUseRealProgression() {
        assertEquals(ProjectKind.entries.toSet(), catalog.projects.map { it.kind }.toSet())
        assertTrue(catalog.houses.all { h -> catalog.projects(h.id).isNotEmpty() })
        assertTrue(catalog.projects.count { it.requirements.isNotEmpty() } >= catalog.projects.size - 1)
    }

    @Test
    fun validator_reportsBrokenCatalogs() {
        val bed = catalog.furniture.first { it.id == "bed_single_pink" }
        val broken = HomeCatalog(
            version = 1,
            houses = catalog.houses,
            rooms = catalog.rooms + catalog.rooms.first().copy(doorTiles = setOf(GridPos(3, 3))),
            furniture = listOf(
                bed,
                bed.copy(price = 0),
                bed.copy(id = "x", spriteKey = "x", allowedRotationsMask = 0b0010),
                bed.copy(id = "y", spriteKey = "y", layer = PlacementLayer.WALL, footprint = Footprint(1, 1)),
            ),
            styles = catalog.styles,
            projects = catalog.projects,
        )
        val errors = CatalogValidator.validate(broken, questIds)
        assertTrue(errors.any { it.startsWith("duplicate room") }, errors.toString())
        assertTrue(errors.any { it.contains("duplicate furniture id bed_single_pink") })
        assertTrue(errors.any { it.contains("price must be > 0") })
        assertTrue(errors.any { it.contains("x rotation mask") })
        assertTrue(errors.any { it.contains("y interactions need a FLOOR item") })
        assertTrue(errors.any { it.contains("not on a back wall") })
        assertTrue(errors.any { it.contains("unlocks bed_bunk_sky which does not require it") || it.contains("bed_bunk_sky") })
        assertTrue(CatalogValidator.validate(catalog, emptySet()).any { it.contains("unknown quest") })
    }
}
