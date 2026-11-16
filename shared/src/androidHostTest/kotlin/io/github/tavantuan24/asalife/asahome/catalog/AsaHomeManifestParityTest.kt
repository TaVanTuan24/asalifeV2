package io.github.tavantuan24.asalife.asahome.catalog

import java.io.File
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.boolean
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.long
import org.junit.Test

/**
 * Catalog v1 (economy: source of truth for prices, tiers, gates, rooms) must agree with Agent 02's
 * asset manifest (source of truth for sprites and geometry): furniture ids, footprints, rotation
 * masks, layers, surface/walkable flags, interactions, spots, names and sprite keys; style ids; house
 * ids, asset keys and default styles. Reads the repo manifest once Agent 02's branch is merged
 * (`asahome/assets/manifest.json`), else the pinned copy under `src/androidHostTest/fixtures/asahome`.
 * Manifest `price`/`minHouseTier` for furniture are ignored on purpose (economy-owned, ADR-013).
 */
class AsaHomeManifestParityTest {
    private val manifestFile: File = listOf(
        File("../asahome/assets/manifest.json"),
        File("asahome/assets/manifest.json"),
        File("src/androidHostTest/fixtures/asahome/manifest.json"),
        File("shared/src/androidHostTest/fixtures/asahome/manifest.json"),
    ).first { it.isFile }

    private val manifest: JsonObject = Json.parseToJsonElement(manifestFile.readText()).jsonObject
    private val catalog = AsaHomeCatalog.default

    /**
     * Known manifest defects the catalog deliberately does not copy. Each entry must still differ in
     * the manifest; once Agent 02 fixes it, [pendingAgent02Fixes_areStillPending] fails until removed.
     */
    private val pendingAgent02Fixes: Map<String, String> = emptyMap() // window_curtain_pink fixed in 02 @ fb3a62c

    private val manifestFurniture: Map<String, JsonObject> =
        manifest.getValue("furniture").jsonArray.associate { it.jsonObject.str("id") to it.jsonObject }

    private fun JsonObject.str(key: String) = getValue(key).jsonPrimitive.content
    private fun JsonObject.footprint() = getValue("footprint").jsonArray.map { it.jsonPrimitive.int }.let { Footprint(it[0], it[1]) }

    @Test
    fun furnitureIds_matchTheManifestOneToOne() {
        assertEquals(50, manifestFurniture.size)
        assertEquals(manifestFurniture.keys, catalog.furniture.map { it.id }.toSet(), "source: $manifestFile")
    }

    @Test
    fun everyCatalogSpriteKey_existsInTheManifest_withMatchingGeometryAndInteraction() {
        val sprites = manifest.getValue("sprites").jsonObject
        val mismatches = mutableListOf<String>()
        catalog.furniture.forEach { def ->
            if (def.spriteKey !in sprites) mismatches += "${def.id}: sprite '${def.spriteKey}' missing from sprites"
            val m = manifestFurniture[def.id]
            if (m == null) {
                mismatches += "${def.id}: not in manifest furniture"
                return@forEach
            }
            if (m.str("sprite") != def.spriteKey) mismatches += "${def.id}: sprite ${m.str("sprite")} vs ${def.spriteKey}"
            if (m.footprint() != def.footprint && def.id !in pendingAgent02Fixes) {
                mismatches += "${def.id}: footprint ${m.footprint()} vs ${def.footprint}"
            }
            if (m.getValue("rotations").jsonPrimitive.int != def.allowedRotationsMask) mismatches += "${def.id}: rotations"
            if (m.str("layer") != def.layer.name) mismatches += "${def.id}: layer ${m.str("layer")} vs ${def.layer}"
            if (m.str("category") != def.category.name) mismatches += "${def.id}: category ${m.str("category")} vs ${def.category}"
            if (m.getValue("hasSurface").jsonPrimitive.boolean != def.hasSurface) mismatches += "${def.id}: hasSurface"
            if (m.getValue("walkable").jsonPrimitive.boolean != def.walkable) mismatches += "${def.id}: walkable"
            if (m.getValue("interaction").jsonPrimitive.contentOrNull != def.interaction?.name) mismatches += "${def.id}: interaction"
            val spots = m.getValue("spots").jsonArray.map {
                val o = it.jsonObject
                InteractionSpot(o.getValue("dx").jsonPrimitive.int, o.getValue("dy").jsonPrimitive.int, Facing.valueOf(o.str("facing")))
            }
            if (spots != def.interactionSpots) mismatches += "${def.id}: spots $spots vs ${def.interactionSpots}"
            if (m.str("nameVi") != def.name) mismatches += "${def.id}: name ${m.str("nameVi")} vs ${def.name}"
        }
        assertEquals(emptyList(), mismatches, "source: $manifestFile")
    }

    @Test
    fun pendingAgent02Fixes_areStillPending() {
        pendingAgent02Fixes.forEach { (id, why) ->
            assertTrue(
                manifestFurniture.getValue(id).footprint() != catalog.furniture(id)!!.footprint,
                "$id is fixed in the manifest ($why); remove it from pendingAgent02Fixes",
            )
        }
    }

    @Test
    fun approachSpots_followTheRot0Convention() {
        // SLEEP {dx:0, dy:h, facing:N}; SIT/READ {dx:w, dy:(h-1)/2, facing:W} (Agent 02 @ fb3a62c, ADR-011).
        catalog.furniture.filter { it.interaction != null }.forEach { def ->
            val (w, h) = def.footprint.w to def.footprint.h
            val expected = when (def.interaction) {
                InteractionKind.SLEEP -> InteractionSpot(0, h, Facing.N)
                else -> InteractionSpot(w, (h - 1) / 2, Facing.W)
            }
            assertEquals(listOf(expected), def.interactionSpots, def.id)
        }
    }

    @Test
    fun doorFixture_isAFreeWallFixture_notACatalogItem() {
        val door = manifest.getValue("fixtures").jsonArray.map { it.jsonObject }.single { it.str("id") == "door_pastel_wood" }
        assertEquals("WALL", door.str("layer"))
        assertEquals(0L, door.getValue("price").jsonPrimitive.long)
        assertTrue(catalog.furniture(door.str("id")) == null)
    }

    @Test
    fun styles_andHouses_matchTheManifest() {
        val sprites = manifest.getValue("sprites").jsonObject
        val styles = manifest.getValue("styles").jsonArray.map { it.jsonObject }.associateBy { it.str("id") }
        assertEquals(styles.keys, catalog.styles.map { it.id }.toSet())
        catalog.styles.forEach { s ->
            val m = styles.getValue(s.id)
            assertEquals(m.str("kind"), s.surface.name, s.id)
            assertEquals(m.str("sprite"), s.spriteKey, s.id)
            assertEquals(m.str("nameVi"), s.name, s.id)
            assertTrue(s.spriteKey in sprites, "${s.id}: sprite missing")
        }
        val houses = manifest.getValue("houses").jsonArray.map { it.jsonObject }.associateBy { it.str("id") }
        assertEquals(houses.keys, catalog.houses.map { it.id }.toSet())
        catalog.houses.forEach { h ->
            val m = houses.getValue(h.id)
            assertEquals(m.str("assetKey"), h.assetKey, h.id)
            assertEquals(m.getValue("price").jsonPrimitive.long, h.price, h.id)
            assertEquals(m.getValue("tier").jsonPrimitive.int, h.tier, h.id)
            catalog.rooms(h.id).forEach { r ->
                assertEquals(m.str("defaultFloorStyleId"), r.defaultFloorStyleId, r.roomId)
                assertEquals(m.str("defaultWallStyleId"), r.defaultWallStyleId, r.roomId)
            }
        }
    }
}
