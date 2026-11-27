package io.github.tavantuan24.asalife.asahome.life

import io.github.tavantuan24.asalife.asahome.AsaHomeFeature
import io.github.tavantuan24.asalife.data.local.FileDatabaseFixture
import io.github.tavantuan24.asalife.data.repository.RoomWalletRepository
import io.github.tavantuan24.asalife.data.repository.seededDatabase
import kotlin.test.assertTrue
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.intOrNull
import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Round G preview data, built by the real Kotlin life at HEAD: four December days in the Christmas
 * window (ornament chain), the starter room (window + plants, so the squirrel's lure is met) and
 * every guest met through the same LOCAL_SET guests path the engine sends when a guest walks in,
 * the squirrel included. Written to ASAHOME_DUMP_LIFE_R7 when set, for tests/capture_r7.gd.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], manifest = Config.NONE)
class AsaHomeRoundGPreviewTest {
    private val fixture = FileDatabaseFixture()
    private val hour = 3_600_000L
    private val dec16 = 1_797_379_200_000L   // 2026-12-16T00:00Z

    @After
    fun tearDown() = fixture.close()

    private fun ui(action: String, op: String, vararg f: Pair<String, String>) =
        JsonObject(mapOf("action" to JsonPrimitive(action), "op" to JsonPrimitive(op)) + f.associate { it.first to JsonPrimitive(it.second) })

    @Test
    fun previewLifeR7_realSnapshot_dump() = runBlocking<Unit> {
        fixture.epochMillis = dec16 + 9 * hour
        val (db, uid) = fixture.seededDatabase()
        val feature = AsaHomeFeature.room(db, fixture.time, RoomWalletRepository(db), starterFurniture = true, lifeStore = InMemoryAsaHomeLifeStore()) { uid }
        feature.ensureReady()
        var load: JsonObject? = null
        val kinds = listOf("cat", "rabbit", "bird", "puppy", "hamster", "squirrel")
        for (d in 0 until 4) {
            fixture.epochMillis = dec16 + d * 24 * hour + (9 + d) * hour
            val s = feature.hostSession()
            val out = s.onEngineMessage("engine.ready", "r$d", JsonObject(mapOf("engine" to JsonPrimitive("godot"))))
            load = out.first { it.type == "scene.load" || it.type == "scene.life" }.payload["life"]?.jsonObject ?: load
            // the guests that walk in today (the engine's on_seen -> LOCAL_SET guests <kind> <date>)
            val today = kinds.filterIndexed { i, _ -> (i + d) % 2 == 0 || d == 3 }
            for ((i, k) in today.withIndex()) {
                s.onEngineMessage("event.ui", "g$d$i", ui("LOCAL_SET", "op-r7-g$d-$k", "section" to "guests", "key" to k, "value" to ""))
            }
            if (d == 0) {
                for ((i, t) in listOf("cat" to "Mướp", "puppy" to "Mochi", "squirrel" to "Hạt Dẻ").withIndex()) {
                    s.onEngineMessage("event.ui", "n$i", ui("LOCAL_SET", "op-r7-n$i", "section" to "guest_names", "key" to t.first, "value" to t.second))
                }
                s.onEngineMessage("event.ui", "tea", ui("CARE", "op-r7-tea", "care" to "tea", "quality" to "perfect"))
            }
            s.onEngineMessage("event.ui", "pet$d", ui("PET", "op-r7-pet$d", "kind" to "squirrel"))
            // review round H: the player taps the tree to hang the day's ornament (days 1-3; day 4 waits for a tap)
            if (d < 3) s.onEngineMessage("event.ui", "x$d", ui("LOCAL_SET", "op-r7-x$d", "section" to "xmas", "key" to "hang", "value" to ""))
        }
        // the room opens once more on the 4th day evening: the snapshot the previews use
        fixture.epochMillis = dec16 + 3 * 24 * hour + 17 * hour
        val out = feature.hostSession().onEngineMessage("engine.ready", "rz", JsonObject(mapOf("engine" to JsonPrimitive("godot"))))
        val msg = out.first { it.type == "scene.load" }
        val life = msg.payload["life"]?.jsonObject ?: out.first { it.type == "scene.life" }.payload["life"]!!.jsonObject
        val lures = (life["lures"] as JsonArray).map { it.jsonObject }
        val sq = lures.firstOrNull { it["kind"]?.jsonPrimitive?.content == "squirrel" }
        assertTrue(sq != null && (sq["visits"]?.jsonPrimitive?.intOrNull ?: 0) >= 1, "the squirrel visited for real: $sq")
        val ks = (life["keepsakes"] as JsonArray).map { it.jsonObject }
        assertTrue(ks.any { it["id"]?.jsonPrimitive?.content == "squirrel_acorn" && (it["date"]?.jsonPrimitive?.content ?: "").isNotEmpty() }, "the squirrel's keepsake is earned")
        val xm = life["xmas"]?.jsonObject
        assertTrue(xm != null && (xm["ornaments"]?.jsonPrimitive?.intOrNull ?: 0) >= 3, "the ornament chain is running: $xm")
        assertTrue("weekly" in life && "guestTastes" in life, "round G fields: ${life.keys}")
        System.getenv("ASAHOME_DUMP_LIFE_R7")?.takeIf { it.isNotBlank() }?.let { path -> java.io.File(path).writeText(life.toString()) }
    }
}
