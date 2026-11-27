package io.github.tavantuan24.asalife.asahome.life

import io.github.tavantuan24.asalife.asahome.AsaHomeFeature
import io.github.tavantuan24.asalife.asahome.bridge.AsaHomeHostSession
import io.github.tavantuan24.asalife.asahome.bridge.AsaHomeLifeWire
import io.github.tavantuan24.asalife.data.local.FileDatabaseFixture
import io.github.tavantuan24.asalife.data.repository.RoomWalletRepository
import io.github.tavantuan24.asalife.data.repository.seededDatabase
import kotlin.random.Random
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.long
import kotlinx.serialization.json.put
import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Round G TECH (7.3) on the Kotlin side: life-only resync, undelivered life, delta fuzz with loss + reorder. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], manifest = Config.NONE)
class AsaHomeRoundGTechTest {
    private val fixture = FileDatabaseFixture()
    private val hour = 3_600_000L
    private val monday = 1_795_996_800_000L

    @After
    fun tearDown() = fixture.close()

    private fun ui(action: String, vararg f: Pair<String, String>) = buildJsonObject {
        put("action", action)
        f.forEach { (k, v) -> put(k, v) }
    }

    private suspend fun session(): AsaHomeHostSession {
        val (db, uid) = fixture.seededDatabase()
        fixture.epochMillis = monday + 10 * hour
        val feature = AsaHomeFeature.room(db, fixture.time, RoomWalletRepository(db), starterFurniture = false, lifeStore = InMemoryAsaHomeLifeStore()) { uid }
        feature.ensureReady()
        return feature.hostSession()
    }

    private val lifeOnly = buildJsonObject { put("reason", "life_rev"); put("lifeOnly", true); put("hello", true) }

    @Test
    fun lifeRevMismatch_getsSceneLifeOnly_realResyncStillReloads() = runBlocking<Unit> {
        val s = session()
        s.onEngineMessage("engine.ready", "r1", JsonObject(emptyMap()))
        val rev0 = s.lifeRev
        val out = s.onEngineMessage("request.resync", "rs1", lifeOnly)
        assertEquals(listOf("scene.life"), out.map { it.type }, "a life mismatch never reloads the room")
        assertEquals("rs1", out.single().replyTo)
        assertNotNull(out.single().payload["life"])
        assertEquals(s.lifeRev, out.single().payload["lifeRev"]!!.jsonPrimitive.long)
        assertTrue(s.lifeRev > rev0)
        assertEquals(1, s.lifeOnlyResyncs)
        // the next delta is on the new base
        val upd = s.onEngineMessage("event.ui", "c1", ui("CARE", "kind" to "tea")).first { it.type == "life.update" }.payload
        assertEquals(out.single().payload["lifeRev"]!!.jsonPrimitive.long, upd["base"]!!.jsonPrimitive.long)
        // a real resync keeps scene.load (room.rebuild)
        val real = s.onEngineMessage("request.resync", "rs2", buildJsonObject { put("reason", "revision_gap"); put("hello", true) })
        assertTrue(real.any { it.type == "scene.load" })
    }

    @Test
    fun undeliveredLife_doesNotAdvanceTheBase_nextSendIsFull() = runBlocking<Unit> {
        val s = session()
        s.onEngineMessage("engine.ready", "r1", JsonObject(emptyMap()))
        val upd = s.onEngineMessage("event.ui", "c1", ui("CARE", "kind" to "tea")).first { it.type == "life.update" }.payload
        assertNotNull(upd["delta"])
        s.onUndelivered("life.update")   // the service could not deliver it
        assertNull(s.lastLifeSent, "the host no longer assumes the engine holds that life")
        assertEquals(1, s.lifeUndelivered)
        val next = s.onEngineMessage("event.ui", "c2", ui("LOCAL_SET", "section" to "flags", "key" to "bgm", "value" to "false")).first { it.type == "life.update" }.payload
        assertNotNull(next["life"], "full life after an undelivered one")
        assertEquals(s.lifeRev, next["lifeRev"]!!.jsonPrimitive.long)
        // unrelated messages do not reset the base
        s.onUndelivered("scene.patch")
        assertNotNull(s.lastLifeSent)
    }

    /**
     * The engine side of the life protocol (mirrors home_life.gd): apply on base, else one life-only
     * resync; round H TECH 1: a resync with no answer in 3 s is retried with a doubling wait.
     */
    private class EngineModel {
        var life: JsonObject? = null
        var rev = -1L
        var inflight = false
        var resyncs = 0
        var retries = 0
        var nowMs = 0L
        private var askedAt = -1L
        private var waitMs = 3_000L
        private fun ask(): Boolean { inflight = true; askedAt = nowMs; resyncs++; return true }
        /** true = send a life-only request.resync now */
        fun onLife(p: JsonObject): Boolean {
            val r = AsaHomeLifeWire.apply(life, rev, p)
            if (r == null) return if (!inflight) ask() else false
            life = r.first; rev = r.second
            if (p["life"] != null) { inflight = false; waitMs = 3_000L }
            return false
        }
        /** true = the in-flight resync timed out: ask again */
        fun tick(ms: Long): Boolean {
            nowMs += ms
            if (!inflight || nowMs - askedAt < waitMs) return false
            retries++; waitMs = minOf(waitMs * 2, 24_000L)
            return ask()
        }
    }

    /** The engine asks; the host's scene.life answer goes on the wire, and (with [rnd]) may be dropped. */
    private suspend fun resync(s: AsaHomeHostSession, e: EngineModel, wire: ArrayDeque<JsonObject>, rnd: Random?, id: String, snapshots: MutableMap<Long, JsonObject>, lifeOnly: JsonObject) {
        val back = s.onEngineMessage("request.resync", id, lifeOnly)
        assertEquals(listOf("scene.life"), back.map { it.type }, "life-only answer")
        snapshots[s.lifeRev] = s.lastLifeSent!!
        if (rnd != null && rnd.nextInt(4) == 0) return   // round H: the answer itself is lost
        wire.addLast(back.single().payload)
    }

    @Test
    fun lifeOnlyResync_withoutLife_isAnsweredWithEngineError() = runBlocking<Unit> {
        // a feature with no life store: the host has no life to give
        val (db, uid) = fixture.seededDatabase()
        val feature = AsaHomeFeature.room(db, fixture.time, RoomWalletRepository(db), starterFurniture = false) { uid }
        feature.ensureReady()
        val s = feature.hostSession()
        s.onEngineMessage("engine.ready", "r1", JsonObject(emptyMap()))
        val out = s.onEngineMessage("request.resync", "rs1", buildJsonObject { put("reason", "life_rev"); put("lifeOnly", true); put("hello", true) })
        assertEquals(listOf("engine.error"), out.map { it.type })
        assertEquals("life_unavailable", out.single().payload["code"]!!.jsonPrimitive.content)
    }

    @Test
    fun lifeOnlyResync_throwingSnapshot_isAnsweredWithLifeIo() = runBlocking<Unit> {
        // Round I TECH 4: the snapshot throws (store / user lookup I/O): engine.error life_io, not silence
        val (db, uid) = fixture.seededDatabase()
        fixture.epochMillis = monday + 10 * hour
        var boom = false
        val feature = AsaHomeFeature.room(db, fixture.time, RoomWalletRepository(db), starterFurniture = false, lifeStore = InMemoryAsaHomeLifeStore()) {
            if (boom) error("disk gone") else uid
        }
        feature.ensureReady()
        val s = feature.hostSession()
        s.onEngineMessage("engine.ready", "r1", JsonObject(emptyMap()))
        boom = true
        val out = s.onEngineMessage("request.resync", "rs1", lifeOnly)
        assertEquals(listOf("engine.error"), out.map { it.type })
        assertEquals("life_io", out.single().payload["code"]!!.jsonPrimitive.content)
        assertEquals("rs1", out.single().replyTo)
        assertEquals(1, s.lifeErrors)
    }

    @Test
    fun sceneLife_overTheCap_isAnsweredWithLifeTooBig() = runBlocking<Unit> {
        // Round I TECH 4: scene.life alone over the wire cap cannot be split again: engine.error
        val s = session()
        s.onEngineMessage("engine.ready", "r1", JsonObject(emptyMap()))
        val huge = kotlinx.serialization.json.JsonPrimitive("x".repeat(AsaHomeHostSession.MAX_WIRE_CHARS + 10))
        val m = s.lifeMessage(huge, kotlinx.serialization.json.JsonPrimitive(3L), "q1")
        assertEquals("engine.error", m.type)
        assertEquals("life_too_big", m.payload["code"]!!.jsonPrimitive.content)
        val small = s.lifeMessage(kotlinx.serialization.json.JsonPrimitive("ok"), kotlinx.serialization.json.JsonPrimitive(4L), "q2")
        assertEquals("scene.life", small.type)
        // and a scene.load split whose life is still over the cap
        val load = io.github.tavantuan24.asalife.asahome.bridge.HostMessage("scene.load", buildJsonObject { put("life", huge); put("lifeRev", 5L) }, "r2")
        assertEquals(listOf("scene.load", "engine.error"), s.splitOverCap(load).map { it.type })
    }

    @Test
    fun lifeDeltaFuzz_lossAndReorder_engineAlwaysConvergesToTheHost() = runBlocking<Unit> {
        val steps = listOf(
            ui("CARE", "kind" to "tea"), ui("CARE", "kind" to "read"), ui("LIFE_EVENT", "event" to "notice"),
            ui("LOCAL_SET", "section" to "flags", "key" to "bgm", "value" to "false"),
            ui("LOCAL_SET", "section" to "flags", "key" to "bgm", "value" to "true"),
            ui("LIFE_EVENT", "event" to "water"), ui("CARE", "kind" to "sit"),
        )
        for (seed in 0 until 12) {
            val rnd = Random(seed)
            val s = session()
            val e = EngineModel()
            val ready = s.onEngineMessage("engine.ready", "r$seed", JsonObject(emptyMap()))
            e.onLife(ready.first { it.type == "scene.load" }.payload)
            val wire = ArrayDeque<JsonObject>()
            val snapshots = mutableMapOf<Long, JsonObject>(s.lifeRev to s.lastLifeSent!!)
            for (i in 0 until 40) {
                fixture.epochMillis += 20 * 60_000L
                val upd = s.onEngineMessage("event.ui", "s$seed-$i", steps[rnd.nextInt(steps.size)]).firstOrNull { it.type == "life.update" }?.payload ?: continue
                snapshots[s.lifeRev] = s.lastLifeSent!!
                when (rnd.nextInt(10)) {
                    0, 1 -> Unit                                          // lost on the wire
                    2 -> wire.addFirst(upd)                               // overtakes what is queued
                    else -> wire.addLast(upd)
                }
                // deliver some (possibly out of order)
                while (wire.isNotEmpty() && rnd.nextInt(3) != 0) {
                    val m = wire.removeFirst()
                    if (e.onLife(m)) resync(s, e, wire, rnd, "rs$seed-$i", snapshots, lifeOnly)
                    // whatever the engine holds is exactly the host's life at that revision
                    assertEquals(snapshots[e.rev], e.life, "seed $seed step $i: engine life == host life @${e.rev}")
                }
                // a second passes; a resync whose scene.life was dropped times out and is asked again
                if (e.tick(1_000L)) resync(s, e, wire, rnd, "rt$seed-$i", snapshots, lifeOnly)
            }
            // drain; one more action reveals any gap; then only the timeout heals (no manual reset)
            while (wire.isNotEmpty()) e.onLife(wire.removeFirst())
            val last = s.onEngineMessage("event.ui", "last$seed", steps[0]).first { it.type == "life.update" }.payload
            if (e.onLife(last)) resync(s, e, wire, null, "last$seed", snapshots, lifeOnly)
            var guard = 0
            while (e.rev != s.lifeRev && guard++ < 120) {
                while (wire.isNotEmpty()) e.onLife(wire.removeFirst())
                if (e.tick(1_000L)) resync(s, e, wire, null, "end$seed-$guard", snapshots, lifeOnly)
            }
            assertTrue(e.resyncs >= 1 || e.rev == s.lifeRev)
            assertEquals(s.lastLifeSent, e.life, "seed $seed converges")
            assertEquals(s.lifeRev, e.rev)
        }
    }
}
