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

    /** The engine side of the life protocol (mirrors home_life.gd): apply on base, else one life-only resync. */
    private class EngineModel {
        var life: JsonObject? = null
        var rev = -1L
        var inflight = false
        var resyncs = 0
        fun onLife(p: JsonObject): Boolean {
            val r = AsaHomeLifeWire.apply(life, rev, p)
            if (r == null) {
                if (!inflight) { inflight = true; resyncs++; return true }
                return false
            }
            life = r.first; rev = r.second
            if (p["life"] != null) inflight = false
            return false
        }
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
            val snapshots = mutableMapOf<Long, JsonObject>()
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
                    if (e.onLife(m)) {
                        val back = s.onEngineMessage("request.resync", "rs$seed-$i", lifeOnly)
                        assertEquals(listOf("scene.life"), back.map { it.type }, "seed $seed: life-only answer")
                        snapshots[s.lifeRev] = s.lastLifeSent!!
                        e.onLife(back.single().payload)
                    }
                    // whatever the engine holds is exactly the host's life at that revision
                    assertEquals(snapshots[e.rev], e.life, "seed $seed step $i: engine life == host life @${e.rev}")
                }
            }
            // drain, then a final life-only resync if the engine is behind
            while (wire.isNotEmpty()) e.onLife(wire.removeFirst())
            if (e.rev != s.lifeRev) {
                e.inflight = false
                e.onLife(s.onEngineMessage("request.resync", "end$seed", lifeOnly).single().payload)
            }
            assertEquals(s.lastLifeSent, e.life, "seed $seed converges")
            assertEquals(s.lifeRev, e.rev)
        }
    }
}
