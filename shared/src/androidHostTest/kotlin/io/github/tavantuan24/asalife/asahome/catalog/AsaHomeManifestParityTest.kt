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
 * Catalog (economy: source of truth for prices, tiers, gates, rooms) must agree with Agent 02's
 * asset manifest (source of truth for sprites and geometry): furniture ids, footprints, rotation
 * masks, layers, surface/walkable flags, interactions, spots, names and sprite keys; style ids; house
 * ids, asset keys and default styles. Reads the real repo manifest `asahome/assets/manifest.json`
 * (feature/asahome integration; the pinned fixture copy was removed so drift cannot hide).
 * Manifest `price`/`minHouseTier` for furniture are ignored on purpose (economy-owned, ADR-013).
 */
class AsaHomeManifestParityTest {
    private val manifestFile: File = listOf(
        File("../asahome/assets/manifest.json"),
        File("asahome/assets/manifest.json"),
    ).firstOrNull { it.isFile } ?: error("asahome/assets/manifest.json not found (run from repo root or :shared)")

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

    /**
     * vc19 sit art: every SIT item carries `seatHeightPx` (seat surface above the seat-cell centre,
     * measured from the painted art; the sprite assumes 30 px and the engine shifts by the difference)
     * and nothing else does. `seatNudgePx` (narrow seats) is 4 x [dx, dy], one per rotation. Engine-only
     * geometry: the Kotlin catalog does not model it, so this pins the manifest shape the engine reads.
     */
    @Test
    fun sitItems_carrySeatHeight_andNarrowSeatNudges() {
        val sitIds = catalog.furniture.filter { it.interaction == InteractionKind.SIT }.map { it.id }.toSet()
        assertEquals(10, sitIds.size)
        assertEquals(sitIds, catalog.furniture.filter { it.category.name == "SEATING" }.map { it.id }.toSet())
        val problems = mutableListOf<String>()
        manifestFurniture.forEach { (id, m) ->
            val h = m["seatHeightPx"]?.jsonPrimitive?.int
            if (id in sitIds && (h == null || h !in 1..120)) problems += "$id: seatHeightPx $h"
            if (id !in sitIds && m.containsKey("seatHeightPx")) problems += "$id: seatHeightPx on a non-SIT item"
            m["seatNudgePx"]?.let { n ->
                val rows = n.jsonArray.map { r -> r.jsonArray.map { it.jsonPrimitive.int } }
                if (id !in sitIds || rows.size != 4 || rows.any { it.size != 2 || it.any { v -> kotlin.math.abs(v) > 80 } }) {
                    problems += "$id: seatNudgePx $rows"
                }
            }
            m["sitBias"]?.let { raw ->
                val rows = raw.jsonArray.map { it.jsonPrimitive.int }
                if (id !in sitIds || rows.size != 4 || rows.any { it !in -1..1 }) problems += "$id: sitBias $rows"
            }
        }
        assertEquals(emptyList(), problems, "source: $manifestFile")
        val nudged = manifestFurniture.filterValues { it.containsKey("seatNudgePx") }.keys
        assertEquals(setOf("armchair_peach", "bench_cushion_butter", "chair_cushion_pink", "chair_desk_lavender", "sofa_corner_peach", "sofa_long_lavender"), nudged)
        assertEquals(setOf("sofa_long_lavender", "sofa_corner_peach", "stool_bar_mint"), manifestFurniture.filterValues { it.containsKey("sitBias") }.keys)
    }

    /**
     * vc19 sleep art: every SLEEP item carries `sleepFacing` (the sleep clip facing per rotation; the
     * painted beds keep the pillow at the back in all four rotations) and only the bunk bed has a
     * `frontOverlay` sprite (its own front rails, drawn over Asa). Engine-only, pinned here.
     */
    @Test
    fun sleepItems_carrySleepFacing_andOnlyTheBunkHasAFrontOverlay() {
        val sleepIds = catalog.furniture.filter { it.interaction == InteractionKind.SLEEP }.map { it.id }.toSet()
        assertEquals(4, sleepIds.size)
        val sprites = manifest.getValue("sprites").jsonObject
        val problems = mutableListOf<String>()
        manifestFurniture.forEach { (id, m) ->
            val sf = m["sleepFacing"]?.jsonArray?.map { it.jsonPrimitive.content }
            if (id in sleepIds && sf != listOf("S", "W", "S", "W")) problems += "$id: sleepFacing $sf"
            if (id !in sleepIds && sf != null) problems += "$id: sleepFacing on a non-SLEEP item"
            m["frontOverlay"]?.jsonPrimitive?.content?.let { key -> if (key !in sprites) problems += "$id: frontOverlay $key has no sprite" }
            m["sleepNudgePx"]?.let { n ->
                val rows = n.jsonArray.map { r -> r.jsonArray.map { it.jsonPrimitive.int } }
                if (id !in sleepIds || rows.size != 4 || rows.any { it.size != 2 || it.any { v -> kotlin.math.abs(v) > 24 } }) {
                    problems += "$id: sleepNudgePx $rows"
                }
            }
        }
        assertEquals(emptyList(), problems, "source: $manifestFile")
        assertEquals(setOf("bed_bunk_sky", "bed_single_pink", "bed_double_lavender"), manifestFurniture.filterValues { it.containsKey("frontOverlay") }.keys)
        assertEquals(setOf("bed_bunk_sky"), manifestFurniture.filterValues { it.containsKey("sleepNudgePx") }.keys)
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
            // House prices are economy-owned (AsaHomePrices, ADR-013), like furniture.
            assertEquals(m.getValue("tier").jsonPrimitive.int, h.tier, h.id)
            catalog.rooms(h.id).forEach { r ->
                assertEquals(m.str("defaultFloorStyleId"), r.defaultFloorStyleId, r.roomId)
                assertEquals(m.str("defaultWallStyleId"), r.defaultWallStyleId, r.roomId)
            }
        }
    }
}
