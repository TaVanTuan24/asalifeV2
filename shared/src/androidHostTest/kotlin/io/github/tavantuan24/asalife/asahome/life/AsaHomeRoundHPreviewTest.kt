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
 * Round H preview data (r8), built by the real Kotlin life at HEAD: the round G days (Dec 16-19,
 * Christmas chain hung by a tap, six guests met) plus the round H paths the engine sends: a treat
 * picked from the guest bar (LOCAL_SET treat), "Ngồi cạnh bé" (guestSit), a 3 s play (guestPlay).
 * Dec 19 is a Saturday, so the week's recap card is in the life. Written to ASAHOME_DUMP_LIFE_R8
 * when set, for tests/capture_r8.gd.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], manifest = Config.NONE)
class AsaHomeRoundHPreviewTest {
    private val fixture = FileDatabaseFixture()
    private val hour = 3_600_000L
    private val dec16 = 1_797_379_200_000L   // 2026-12-16T00:00Z

    @After
    fun tearDown() = fixture.close()

    private fun ui(action: String, op: String, vararg f: Pair<String, String>) =
        JsonObject(mapOf("action" to JsonPrimitive(action), "op" to JsonPrimitive(op)) + f.associate { it.first to JsonPrimitive(it.second) })

    @Test
    fun previewLifeR8_realSnapshot_dump() = runBlocking<Unit> {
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
            // round H: treats from the bar (the cat's favourite on day 1, a different one later), sit, play
            val wk = "2026-W51"   // Dec 16-19 2026 (ISO week 51)
            val fav = AsaHomeLifeRoundH.favorite("cat", wk) ?: AsaHomeLifeRoundH.MENU.getValue("cat").first()
            val pick = if (d == 0) fav else AsaHomeLifeRoundH.MENU.getValue("cat").first { it != fav }
            s.onEngineMessage("event.ui", "tr$d", ui("LOCAL_SET", "op-r8-tr$d", "section" to "treat", "key" to "cat", "value" to pick))
            // a care a day and the weekly story read mid-week (3 of 7 by the snapshot)
            s.onEngineMessage("event.ui", "c$d", ui("CARE", "op-r8-c$d", "kind" to listOf("tea", "read", "cook", "teddy")[d], "quality" to "great"))
            if (d < 2) repeat(2 - d) { i -> s.onEngineMessage("event.ui", "st$d$i", ui("STORY_READ", "op-r8-st$d$i")) }
            if (d == 1) s.onEngineMessage("event.ui", "sit$d", ui("LOCAL_SET", "op-r8-sit$d", "section" to "guestSit", "key" to "cat", "value" to ""))
            if (d == 2) s.onEngineMessage("event.ui", "pl$d", ui("LOCAL_SET", "op-r8-pl$d", "section" to "guestPlay", "key" to "puppy", "value" to "great"))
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
        val q = life["quest"]!!.jsonObject
        assertTrue((q["read"]?.jsonPrimitive?.intOrNull ?: 0) in 1..6, "the story chain is mid-week: $q")
        assertTrue("weekly" in life && "treats" in life && "recap" in life && "quest" in life, "round H fields: ${life.keys}")
        System.getenv("ASAHOME_DUMP_LIFE_R8")?.takeIf { it.isNotBlank() }?.let { path -> java.io.File(path).writeText(life.toString()) }
    }
}
