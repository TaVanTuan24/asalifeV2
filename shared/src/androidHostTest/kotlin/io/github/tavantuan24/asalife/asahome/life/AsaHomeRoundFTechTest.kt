package io.github.tavantuan24.asalife.asahome.life

import io.github.tavantuan24.asalife.asahome.AsaHomeFeature
import io.github.tavantuan24.asalife.asahome.bridge.AsaHomeHostSession
import io.github.tavantuan24.asalife.asahome.bridge.AsaHomeLifeWire
import io.github.tavantuan24.asalife.asahome.bridge.HostMessage
import io.github.tavantuan24.asalife.data.local.FileDatabaseFixture
import io.github.tavantuan24.asalife.data.repository.RoomWalletRepository
import io.github.tavantuan24.asalife.data.repository.seededDatabase
import java.io.File
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.long
import kotlinx.serialization.json.put
import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Round F TECH (6.5) on the Kotlin side: payloads (no life in hello, deltas, split, caps, fresh hello), EXIT, dir fsync. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], manifest = Config.NONE)
class AsaHomeRoundFTechTest {
    private val fixture = FileDatabaseFixture()
    private val hour = 3_600_000L
    private val monday = 1_795_996_800_000L

    @After
    fun tearDown() = fixture.close()

    private fun ui(action: String, vararg f: Pair<String, String>) = buildJsonObject {
        put("action", action)
        f.forEach { (k, v) -> put(k, v) }
    }

    private suspend fun session(life: ((String) -> LifeState)? = null): Pair<AsaHomeFeature, AsaHomeHostSession> {
        val (db, uid) = fixture.seededDatabase()
        fixture.epochMillis = monday + 10 * hour
        // Round G TECH 5: a preloaded life (max keepsakes / stories) for the max-size scene.load.
        val store = InMemoryAsaHomeLifeStore(life?.let { kotlinx.serialization.json.Json.encodeToString(LifeFile.serializer(), LifeFile(users = mapOf(uid to it(uid)))) })
        val feature = AsaHomeFeature.room(db, fixture.time, RoomWalletRepository(db), starterFurniture = false, lifeStore = store) { uid }
        feature.ensureReady()
        return feature to feature.hostSession()
    }

    @Test
    fun lifeUpdate_isARevisionedDelta_thatRebuildsTheSnapshot() = runBlocking<Unit> {
        val (_, s) = session()
        val ready = s.onEngineMessage("engine.ready", "r1", JsonObject(emptyMap()))
        assertNull(ready.first { it.type == "host.hello" }.payload["life"], "no life in host.hello")
        val load = ready.first { it.type == "scene.load" }.payload
        var engineLife = load["life"]!!.jsonObject
        var rev = load["lifeRev"]!!.jsonPrimitive.long
        for ((i, step) in listOf(ui("CARE", "kind" to "tea"), ui("LOCAL_SET", "section" to "flags", "key" to "dock_hint", "value" to "true"), ui("LIFE_EVENT", "event" to "notice")).withIndex()) {
            val upd = s.onEngineMessage("event.ui", "e$i", step).first { it.type == "life.update" }.payload
            assertNull(upd["life"])
            assertEquals(rev, upd["base"]!!.jsonPrimitive.long)
            assertTrue(upd["delta"]!!.jsonObject.size < engineLife.size, "only what changed travels")
            val (next, r) = AsaHomeLifeWire.apply(engineLife, rev, upd)!!
            engineLife = next
            rev = r
            assertEquals(s.lastLifeSent, engineLife, "the engine's merge equals the host's snapshot (step $i)")
        }
        // an engine on another base cannot apply it (it asks for a resync)
        val upd = s.onEngineMessage("event.ui", "e9", ui("LOCAL_SET", "section" to "flags", "key" to "bgm", "value" to "false")).first { it.type == "life.update" }.payload
        assertNull(AsaHomeLifeWire.apply(engineLife, rev - 1, upd))
        // a resync gets a full life with a new revision
        val re = s.onEngineMessage("request.resync", "rs", buildJsonObject { put("reason", "life_rev"); put("hello", true) })
        val full = re.first { it.type == "scene.load" }.payload
        assertNotNull(full["life"])
        assertEquals(s.lifeRev, full["lifeRev"]!!.jsonPrimitive.long)
    }

    @Test
    fun repeatedEngineReady_getsAFreshHello_notTheCachedOne() = runBlocking<Unit> {
        val (_, s) = session()
        val a = s.onEngineMessage("engine.ready", "r1", JsonObject(emptyMap())).first { it.type == "host.hello" }
        fixture.epochMillis += 3 * hour   // the hour moved (ambient / clock in hello)
        val b = s.onEngineMessage("engine.ready", "r2", JsonObject(emptyMap())).first { it.type == "host.hello" }
        assertEquals("r2", b.replyTo)
        assertEquals(1, s.readyRuns)
        assertEquals(1, s.readyCoalesced)
        assertTrue(a.payload != b.payload, "built again (not the stale cached hello)")
    }

    @Test
    fun sceneLoad_maxSizeFitsTheCap_overTheCapSplitsIntoSceneLife() = runBlocking<Unit> {
        // Round G TECH 5: a full life: every keepsake (with variants), every story finished with both
        // choices, every page and souvenir, plus max photos below. (No filler asserts.)
        val (_, s) = session { _ ->
            val d = "2026-11-2"
            LifeState(
                keepsakes = AsaHomeLifeContent.KEEPSAKES.associate { it.id to "2026-11-20" },
                shelf = AsaHomeLifeContent.KEEPSAKES.take(AsaHomeLifeContent.SHELF_SLOTS).map { it.id },
                stories = AsaHomeLifeContent.STORIES.associate { it.id to LifeStory(read = AsaHomeLifeContent.QUEST_CHAPTERS, rewarded = true, doneDate = "${d}0", cycle = 2) },
                storyChoice = AsaHomeLifeContent.STORIES.associate { it.id to 1 } + AsaHomeLifeRoundG.CHOICES2.keys.associate { AsaHomeLifeRoundG.choice2Key(it) to 1 },
                storyFinished = AsaHomeLifeContent.STORIES.associate { it.id to "${d}0" },
                pages = (AsaHomeLifeExtras.SECRET_PAGES.map { it.id } + AsaHomeLifeRoundG.EVENT_PAGES.values.map { it.id }).associateWith { "${d}1" },
                souvenirs = AsaHomeLifeExtras.GUESTS.flatMap { g -> g.souvenirs.map { LifeSouvenir(g.kind, it.id, "${d}2") } },
                goals = AsaHomeLifeContent.GOALS.associate { it.id to "${d}3" },
                guests = AsaHomeLifeRoundG.SIX_KINDS.associateWith { "${d}4" },
                guestVisits = AsaHomeLifeRoundG.SIX_KINDS.associateWith { 30 },
            )
        }
        s.onEngineMessage("engine.ready", "r1", JsonObject(emptyMap()))
        val held = s.lastLifeSent!!
        assertEquals(AsaHomeLifeContent.KEEPSAKES.size, held["keepsakes"]!!.jsonArray.count { it.jsonObject["date"] != null }, "every keepsake owned")
        assertEquals(AsaHomeLifeContent.STORIES.size, held["quest"]!!.jsonObject["finished"]!!.jsonArray.size, "every story finished")
        for (i in 0 until AsaHomeLife.MAX_PHOTOS) {
            s.onEngineMessage("event.ui", "p$i", ui("LOCAL_SET", "section" to "photos", "key" to "ph$i", "value" to "2026-11-30|window_${"x".repeat(40)}"))
        }
        val load = s.sceneLoad()!!
        val chars = AsaHomeLifeWire.wireChars(load)
        assertTrue(chars <= AsaHomeHostSession.MAX_WIRE_CHARS, "a max-size scene.load fits the one cap ($chars chars)")
        assertEquals(listOf(load), s.splitOverCap(load))
        // over the cap: split, never dropped
        val big = load.copy(payload = JsonObject(load.payload + ("pad" to JsonPrimitive("y".repeat(AsaHomeHostSession.MAX_WIRE_CHARS)))))
        val parts = s.splitOverCap(big)
        assertEquals(listOf("scene.load", "scene.life"), parts.map { it.type })
        assertNull(parts[0].payload["life"])
        assertEquals(load.payload["life"], parts[1].payload["life"])
        assertNotNull(parts[1].payload["lifeRev"])
        assertEquals(1, s.splits)
    }

    @Test
    fun exit_answersExitOkInOrder() = runBlocking<Unit> {
        val (_, s) = session()
        s.onEngineMessage("engine.ready", "r1", JsonObject(emptyMap()))
        val care = s.onEngineMessage("event.ui", "op", ui("CARE", "kind" to "tea"))
        assertTrue(care.any { it.type == "life.update" })
        val out = s.onEngineMessage("event.ui", "x1", ui("EXIT"))
        assertEquals(listOf("host.exit_ok"), out.map { it.type })
        assertEquals("x1", out.single().replyTo)
        assertTrue(AsaHomeHostSession.LIFE_EVENTS.containsAll(listOf("water", "notice", "treat")))
    }

    @Test
    fun lifeStore_fsyncsTheDirectoryAfterRename() {
        val dir = File(fixture.directory, "life_f").apply { mkdirs() }
        val store = FileAsaHomeLifeStore(File(dir, "life.json"))
        store.write("{}")
        store.write("{\"a\":1}")
        assertEquals(2, store.syncs)
        assertEquals(2, store.dirSyncs, "one directory fsync per save")
        assertEquals("{\"a\":1}", store.read())
    }

    @Suppress("unused")
    private fun HostMessage.t() = type
}
