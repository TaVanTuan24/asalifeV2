package io.github.tavantuan24.asalife.asahome.life

import io.github.tavantuan24.asalife.asahome.AsaHomeFeature
import io.github.tavantuan24.asalife.asahome.bridge.AsaHomeHostSession
import io.github.tavantuan24.asalife.asahome.bridge.AsaHomeLifeWire
import io.github.tavantuan24.asalife.asahome.bridge.HostMessage
import io.github.tavantuan24.asalife.data.local.FileDatabaseFixture
import io.github.tavantuan24.asalife.data.repository.RoomWalletRepository
import io.github.tavantuan24.asalife.data.repository.seededDatabase
import java.io.File
import kotlin.random.Random
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.runBlocking
import kotlinx.datetime.LocalDate
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.long
import kotlinx.serialization.json.put
import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Review round L tech (7.8): trimmed-life edges and the life.update trace fixtures the engine replays. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], manifest = Config.NONE)
class AsaHomeRoundLTechTest {
    private val fixture = FileDatabaseFixture()
    private val hour = 3_600_000L
    private val day = 24 * hour

    @After
    fun tearDown() = fixture.close()

    private val TRACE_UID = "asahome-trace-user"

    private fun at(date: LocalDate, h: Int = 10): Long = date.toEpochDays().toLong() * day + h * hour

    private fun bigState(): LifeState {
        val d = "2026-11-30"
        val kinds = AsaHomeLifeRoundG.SIX_KINDS
        return LifeState(
            seenVisits = (0 until 14).flatMap { i -> kinds.map { "2026-11-${(30 - i).toString().padStart(2, '0')}|$it" } },
            photos = (0 until AsaHomeLife.MAX_PHOTOS).map { LifePhoto("moment_cat_${it}_0123456789abcdef", d, "moment") },
            ops = (0 until AsaHomeLife.MAX_OPS).map { LifeOp("op-$it-0123456789abcdef", "{\"accepted\":true,\"line\":\"${"x".repeat(200)}\"}") },
        )
    }

    private suspend fun session(state: LifeState?): AsaHomeHostSession {
        // round M tech P3 1: a fixed user id (the seeder's is a random UUID), so the traces are deterministic
        fixture.epochMillis = at(LocalDate(2026, 11, 30), 10)
        val db = fixture.open()
        if (db.profileDao().findProfile() == null) db.profileDao().insert(io.github.tavantuan24.asalife.data.local.entity.UserProfileEntity(TRACE_UID,
            io.github.tavantuan24.asalife.data.local.SeedData.DISPLAY_NAME, io.github.tavantuan24.asalife.data.local.SeedData.PREFERRED_MODE, fixture.epochMillis))
        val uid = fixture.repository(db).initialize().id
        assertEquals(TRACE_UID, uid)
        val store = if (state == null) InMemoryAsaHomeLifeStore()
        else InMemoryAsaHomeLifeStore(Json.encodeToString(LifeFile.serializer(), LifeFile(users = mapOf(uid to state))))
        val feature = AsaHomeFeature.room(db, fixture.time, RoomWalletRepository(db), starterFurniture = false, lifeStore = store) { uid }
        feature.ensureReady()
        return feature.hostSession()
    }

    // ---------------------------------------------------------------- P3 2: trimmed-life edges
    @Test
    fun p3_2_trimKeepClears_onceTheFullLifeFitsAgain_andSplitUsesTheSessionCap() = runBlocking<Unit> {
        val s = session(bigState())
        s.onEngineMessage("engine.ready", "r1", JsonObject(emptyMap()))
        val full = s.lastLifeSent!!
        s.wireCap = (full.toString().length * 0.7).toInt()
        val m = s.lifeMessage(full, JsonPrimitive(s.lifeRev), "rs1")
        assertNotNull(s.trimmedBase)
        assertTrue(!s.fitsFull(full), "the one size check agrees the full life is over this cap")
        var base: JsonObject = m.payload["life"]!!.jsonObject
        var rev = s.lifeRev
        // the cap is back (a smaller life / the real cap): the next update leaves the trimmed base behind
        s.wireCap = AsaHomeHostSession.MAX_WIRE_CHARS
        fixture.epochMillis += 3 * hour
        val up = s.onEngineMessage("event.ui", "c1", buildJsonObject { put("action", "CARE"); put("kind", "tea") }).first { it.type == "life.update" }
        assertNull(s.trimmedBase, "trimKeep is cleared when the life fits again")
        val applied = AsaHomeLifeWire.apply(base, rev, up.payload)
        assertNotNull(applied, "the engine applies it on its (trimmed) base")
        base = applied.first
        rev = applied.second
        assertNull(base["trimmed"], "...and the engine's life is the full one now")
        assertEquals(s.lastLifeSent!!.toString().length > 0, true)
        // splitOverCap checks the session's cap (wireCap), not the constant
        val load = HostMessage("scene.load", buildJsonObject { put("life", full); put("lifeRev", JsonPrimitive(rev)); put("room", "x") }, "l1")
        assertEquals(listOf("scene.load"), s.splitOverCap(load).map { it.type }, "under a large session cap: one message")
        s.wireCap = 2_000
        assertEquals("scene.load", s.splitOverCap(load).first().type)
        assertTrue(s.splitOverCap(load).size == 2, "over the session cap: split (scene.load + the life half)")
    }

    // ---------------------------------------------------------------- P3 5: trace fixtures (+ the fuzz item)
    private fun repoRoot(): File? {
        var d: File? = File("").absoluteFile
        while (d != null && !File(d, "asahome/engine/project.godot").exists()) d = d.parentFile
        return d
    }

    /** A seeded run of player actions; every message the engine would get for its life, with the life it must end on. */
    private suspend fun trace(name: String, state: LifeState?, seed: Int, steps: Int, capAt: Int = -1): JsonObject {
        val s = session(state)
        val rnd = Random(seed)
        val kinds = listOf("tea", "read", "sit", "teddy", "water", "stretch", "cook")
        val out = mutableListOf<JsonElement>()
        var base: JsonObject? = null
        var rev = -1L
        fun take(m: HostMessage) {
            val t = when (m.type) {
                "scene.load" -> if (m.payload["life"] != null) "scene.life" else return
                "scene.life", "life.update" -> m.type
                else -> return
            }
            val p = if (m.type == "scene.load") buildJsonObject { put("life", m.payload["life"]!!); m.payload["lifeRev"]?.let { put("lifeRev", it) } } else m.payload
            if (t == "scene.life") { base = p["life"]!!.jsonObject; rev = p["lifeRev"]?.jsonPrimitive?.long ?: rev }
            else AsaHomeLifeWire.apply(base, rev, p)?.let { base = it.first; rev = it.second }
            out += buildJsonObject {
                put("type", t)
                put("payload", p)
                put("rev", rev)
                put("keys", base?.size ?: 0)
            }
        }
        s.onEngineMessage("engine.ready", "r1", JsonObject(emptyMap())).forEach(::take)
        if (capAt >= 0) {
            // the engine got a trimmed scene.life (over a small cap), then the cap comes back at [capAt]
            s.wireCap = (s.lastLifeSent!!.toString().length * 0.7).toInt()
            take(s.lifeMessage(s.lastLifeSent!!, JsonPrimitive(s.lifeRev), "rs1"))
        }
        for (i in 0 until steps) {
            if (i == capAt) s.wireCap = AsaHomeHostSession.MAX_WIRE_CHARS
            fixture.epochMillis += (1 + rnd.nextInt(9)) * hour + rnd.nextInt(60) * 60_000L
            val k = kinds[rnd.nextInt(kinds.size)]
            s.onEngineMessage("event.ui", "c$i", buildJsonObject { put("action", "CARE"); put("kind", k) }).forEach(::take)
        }
        return buildJsonObject {
            put("name", name)
            put("seed", seed)
            put("steps", JsonArray(out))
            put("finalRev", rev)
            put("finalLife", base ?: JsonObject(emptyMap()))
        }
    }

    @Test
    fun p3_5_lifeTraceFixtures_forTheEngineReplay() = runBlocking<Unit> {
        val root = repoRoot()
        val traces = listOf(
            trace("normal", null, seed = 7, steps = 40),
            trace("trimmed", bigState(), seed = 11, steps = 16, capAt = 8),
        )
        assertNull((traces[1]["finalLife"] as JsonObject)["trimmed"], "the trimmed trace leaves the trimmed base once the cap is back")
        assertTrue(((traces[1]["steps"] as JsonArray)[1] as JsonObject)["payload"]!!.jsonObject["life"]!!.jsonObject["trimmed"] != null, "...after starting on one")
        for (t in traces) {
            val steps = (t["steps"] as JsonArray)
            assertTrue(steps.size >= 10, "${t["name"]}: a real trace (${steps.size} messages)")
            assertTrue(steps.count { (it as JsonObject)["payload"]!!.jsonObject["delta"] != null } >= 5, "${t["name"]}: mostly deltas")
            assertTrue(t["finalRev"]!!.jsonPrimitive.long > 0)
            // review round N tech P3 3: no repo root is a failure (never a silently skipped check)
            assertNotNull(root, "repo root not found: the fixture check cannot run")
            val f = File(root, "asahome/engine/tests/fixtures/life_trace_${t["name"]!!.jsonPrimitive.content}.json")
            // round M tech P3 1: never written into the source tree from a test: the generated trace goes
            // to the build dir (copy it over the committed one to regenerate) and must equal the committed one
            val gen = File(root, "shared/build/asahome-fixtures/${f.name}")
            gen.parentFile.mkdirs()
            gen.writeText(t.toString())   // for regenerating only; the check compares in memory
            assertTrue(f.exists(), "committed fixture ${f.name} missing (generated: $gen)")
            assertEquals(Json.parseToJsonElement(f.readText()), Json.parseToJsonElement(t.toString()),
                "the committed ${f.name} is the generated trace (regenerate: cp $gen $f)")
            // the committed fixture is self-consistent under the Kotlin apply (the engine replays the same)
            val c = Json.parseToJsonElement(f.readText()).jsonObject
            var b: JsonObject? = null
            var r = -1L
            for (st in c["steps"] as JsonArray) {
                val o = st.jsonObject
                val p = o["payload"]!!.jsonObject
                if (o["type"]!!.jsonPrimitive.content == "scene.life") { b = p["life"]!!.jsonObject; r = p["lifeRev"]?.jsonPrimitive?.long ?: r }
                else AsaHomeLifeWire.apply(b, r, p)?.let { b = it.first; r = it.second }
                assertEquals(o["rev"]!!.jsonPrimitive.long, r, "fixture ${f.name}: rev after each message")
            }
            assertEquals(c["finalLife"], b, "fixture ${f.name}: the final life")
        }
    }
}
