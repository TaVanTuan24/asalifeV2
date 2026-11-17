package io.github.tavantuan24.asalife.asahome.data

import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.boolean
import kotlinx.serialization.json.contentOrNull

/**
 * Kotlin half of the HomeGrid <-> GDScript HomeGridRules parity fixture
 * (`asahome/contract/fixtures/home_grid_parity_v1.json`, Agent 04). The engine runs the same file in
 * `asahome/engine/tests/test_grid_parity.gd`. Lives in shared/src/androidHostTest (JVM: reads the repo file).
 */
class HomeGridParityTest {
    private val doc: JsonObject by lazy {
        var dir: File? = File("").absoluteFile
        var file: File? = null
        while (dir != null && file == null) {
            val f = File(dir, "asahome/contract/fixtures/home_grid_parity_v1.json")
            if (f.isFile) file = f
            dir = dir.parentFile
        }
        Json.parseToJsonElement(checkNotNull(file) { "parity fixture not found" }.readText()).jsonObject
    }

    private fun JsonElement.grid() = jsonObject.let { GridCell(it.getValue("x").jsonPrimitive.int, it.getValue("y").jsonPrimitive.int) }
    private fun JsonElement.str(key: String) = (jsonObject[key] as? JsonElement)?.takeIf { it !is JsonNull }?.jsonPrimitive?.contentOrNull

    private val catalog: Map<String, FurnitureRecord> by lazy {
        doc.getValue("catalog").jsonArray.associate { e ->
            val o = e.jsonObject
            val fp = o.getValue("footprint").jsonObject
            val mask = o.getValue("rotations").jsonArray.fold(0) { m, r -> m or (1 shl r.jsonPrimitive.int) }
            val spots = o.getValue("interactionSpots").jsonArray.map {
                val s = it.jsonObject
                InteractionSpot(s.getValue("dx").jsonPrimitive.int, s.getValue("dy").jsonPrimitive.int, s.getValue("facing").jsonPrimitive.content)
            }
            val id = o.getValue("furnitureId").jsonPrimitive.content
            val interaction = o["interaction"]?.jsonPrimitive?.contentOrNull
            id to FurnitureRecord(
                id, id, "DECOR", 10L, fp.getValue("w").jsonPrimitive.int, fp.getValue("h").jsonPrimitive.int, mask,
                o.getValue("layer").jsonPrimitive.content, o.getValue("hasSurface").jsonPrimitive.boolean,
                o.getValue("walkable").jsonPrimitive.boolean, interaction, spots, "s.$id", 0, true, 1,
            )
        }
    }

    private val rooms: Map<String, RoomRecord> by lazy {
        doc.getValue("rooms").jsonArray.associate { e ->
            val o = e.jsonObject
            val size = o.getValue("size").jsonObject
            val id = o.getValue("roomId").jsonPrimitive.content
            id to RoomRecord(
                "h", id, id, size.getValue("w").jsonPrimitive.int, size.getValue("h").jsonPrimitive.int,
                o.getValue("blocked").jsonArray.map { it.grid() }, o.getValue("doors").jsonArray.map { it.grid() }, "w", "f", true, 0,
            )
        }
    }

    private fun placement(e: JsonElement): PlacementRecord {
        val o = e.jsonObject
        val fid = o.getValue("furnitureId").jsonPrimitive.content
        val pos = o.getValue("pos").grid()
        return PlacementRecord(
            o.getValue("placementId").jsonPrimitive.content, "u", "h", o.getValue("roomId").jsonPrimitive.content, fid,
            pos.x, pos.y, o.getValue("rotation").jsonPrimitive.int, catalog.getValue(fid).layer, e.str("parentId"), 0, 0,
        )
    }

    @Test
    fun checks_matchTheSharedFixture() {
        val cases = doc.getValue("checks").jsonArray
        val failures = mutableListOf<String>()
        cases.forEach { c ->
            val o = c.jsonObject
            val name = o.getValue("name").jsonPrimitive.content
            val candidate = placement(o.getValue("candidate"))
            val context = LayoutCheckContext(
                rooms.getValue(o.getValue("roomId").jsonPrimitive.content), candidate, catalog.getValue(candidate.furnitureId),
                o.getValue("others").jsonArray.map(::placement), catalog,
            )
            val result = HomeGrid.check(context)
            val expect = o.getValue("expect")
            val accepted = expect.jsonObject.getValue("accepted").jsonPrimitive.boolean
            val ok = if (accepted) result == null else result?.reason?.wire == expect.str("reason") && result?.detail == expect.str("detail")
            if (!ok) failures += "$name -> $result"
            o["warnings"]?.let { w ->
                val want = w.jsonArray.map { it.jsonPrimitive.content }
                if (HomeGrid.warnings(context) != want) failures += "$name warnings ${HomeGrid.warnings(context)}"
            }
            o["unreachable"]?.let { u ->
                val want = u.jsonArray.map { it.jsonPrimitive.content }
                if (HomeGrid.unreachableSpots(context) != want) failures += "$name unreachable ${HomeGrid.unreachableSpots(context)}"
            }
        }
        assertTrue(cases.size >= 50, "fixture has ${cases.size} cases")
        assertEquals(emptyList(), failures)
    }

    @Test
    fun cellsRotationAndSpots_matchTheSharedFixture() {
        doc.getValue("cells").jsonArray.forEach { c ->
            val o = c.jsonObject
            val def = catalog.getValue(o.getValue("furnitureId").jsonPrimitive.content)
            val pos = o.getValue("pos").grid()
            val rot = o.getValue("rotation").jsonPrimitive.int
            val want = o.getValue("expect").jsonArray.map { GridCell(it.jsonArray[0].jsonPrimitive.int, it.jsonArray[1].jsonPrimitive.int) }
            assertEquals(want, HomeGrid.cells(pos.x, pos.y, rot, def), "cells $o")
            val size = o.getValue("size").jsonArray
            assertEquals(size[0].jsonPrimitive.int to size[1].jsonPrimitive.int, HomeGrid.rotatedSize(def, rot), "size $o")
        }
        doc.getValue("rotateOffset").jsonArray.forEach { c ->
            val o = c.jsonObject
            fun i(k: String) = o.getValue(k).jsonPrimitive.int
            val e = o.getValue("expect").jsonArray
            assertEquals(GridCell(e[0].jsonPrimitive.int, e[1].jsonPrimitive.int), HomeGrid.rotateOffset(i("dx"), i("dy"), i("w"), i("h"), i("rotation")), "rotateOffset $o")
        }
        doc.getValue("rotateFacing").jsonArray.forEach { c ->
            val o = c.jsonObject
            assertEquals(o.getValue("expect").jsonPrimitive.content, HomeGrid.rotateFacing(o.getValue("facing").jsonPrimitive.content, o.getValue("rotation").jsonPrimitive.int), "facing $o")
        }
        doc.getValue("interactionCells").jsonArray.forEach { c ->
            val o = c.jsonObject
            val fid = o.getValue("furnitureId").jsonPrimitive.content
            val pos = o.getValue("pos").grid()
            val p = PlacementRecord("p", "u", "h", "r", fid, pos.x, pos.y, o.getValue("rotation").jsonPrimitive.int, catalog.getValue(fid).layer, null, 0, 0)
            val want = o.getValue("expect").jsonArray.map { val w = it.jsonObject; w.getValue("x").let { _ -> it.grid() } to w.getValue("facing").jsonPrimitive.content }
            assertEquals(want, HomeGrid.interactionCells(p, catalog.getValue(fid)), "interactionCells $o")
        }
    }
}
