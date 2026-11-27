package io.github.tavantuan24.asalife.asahome.life

import io.github.tavantuan24.asalife.asahome.AsaHomeFeature
import io.github.tavantuan24.asalife.asahome.bridge.AsaHomeHostSession
import io.github.tavantuan24.asalife.asahome.bridge.HostMessage
import io.github.tavantuan24.asalife.data.local.AsaLifeDatabase
import io.github.tavantuan24.asalife.data.local.FileDatabaseFixture
import io.github.tavantuan24.asalife.data.repository.RoomWalletRepository
import io.github.tavantuan24.asalife.data.repository.seededDatabase
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.boolean
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Review round 4 TECH: handshake (engine.ready failure, resync hello) and op ids that survive a host kill. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], manifest = Config.NONE)
class AsaHomeReviewR4TechTest {
    private val fixture = FileDatabaseFixture()
    private val hour = 3_600_000L
    private val monday = 1_795_996_800_000L

    @After
    fun tearDown() = fixture.close()

    private class Host(val db: AsaLifeDatabase, val userId: String, val store: AsaHomeLifeStore) {
        lateinit var feature: AsaHomeFeature
        lateinit var session: AsaHomeHostSession
        val invites = mutableListOf<Boolean>()
    }

    private suspend fun start(h: Host? = null): Host {
        val host = h ?: run {
            val (db, uid) = fixture.seededDatabase()
            Host(db, uid, InMemoryAsaHomeLifeStore())
        }
        // a fresh feature + session over the same database and life file = the host process was killed and restarted
        host.feature = AsaHomeFeature.room(host.db, fixture.time, RoomWalletRepository(host.db), starterFurniture = false, lifeStore = host.store) { host.userId }
        host.feature.ensureReady()
        host.session = host.feature.hostSession(onInvites = { host.invites += it })
        return host
    }

    private suspend fun Host.send(action: String, op: String, fields: Map<String, kotlinx.serialization.json.JsonElement>): HostMessage {
        val payload = JsonObject(mapOf("action" to kotlinx.serialization.json.JsonPrimitive(action), "op" to kotlinx.serialization.json.JsonPrimitive(op)) + fields)
        return session.onEngineMessage("event.ui", "e-$op", payload).first { it.type == "life.update" }
    }

    private fun HostMessage.replayed(): Boolean = payload["result"]!!.jsonObject["replayed"]?.jsonPrimitive?.boolean == true
    private fun Host.life(): JsonObject = session.lastLifeSent!!   // round F: life.update carries deltas

    // ---------------------------------------------------------------- TECH 1

    @Test
    fun engineReady_failsTwice_repliesEngineError_failsOnce_retries() = runBlocking<Unit> {
        val (db, uid) = fixture.seededDatabase()
        val feature = AsaHomeFeature.room(db, fixture.time, RoomWalletRepository(db), starterFurniture = false) { uid }
        val broken = feature.hostSession(reducedMotion = { throw IllegalStateException("boom") })
        val out = broken.onEngineMessage("engine.ready", "r1", buildJsonObject { put("engine", "godot") })
        assertEquals(listOf("engine.error"), out.map { it.type }, "never silence: the engine gets engine.error")
        assertEquals("host_ready_failed", out.single().payload["code"]!!.jsonPrimitive.content)
        assertEquals("r1", out.single().replyTo)
        var calls = 0
        val flaky = feature.hostSession(reducedMotion = { if (calls++ == 0) throw IllegalStateException("once") else false })
        val ok = flaky.onEngineMessage("engine.ready", "r2", buildJsonObject { put("engine", "godot") })
        assertEquals("host.hello", ok.first().type, "a one-off failure is retried")
        assertTrue(ok.any { it.type == "scene.load" })
    }

    @Test
    fun resync_returnsHello_whenTheEngineHasNone() = runBlocking<Unit> {
        val h = start()
        val first = h.session.onEngineMessage("request.resync", "s1", buildJsonObject { put("reason", "reconnected") })
        assertEquals(listOf("host.hello", "scene.load"), first.map { it.type }, "no hello sent yet in this session")
        val flagged = h.session.onEngineMessage("request.resync", "s2", buildJsonObject { put("reason", "reconnected"); put("hello", false) })
        assertEquals("host.hello", flagged.first().type, "the engine says it has none")
        val has = h.session.onEngineMessage("request.resync", "s3", buildJsonObject { put("reason", "revision_gap"); put("hello", true) })
        assertEquals(listOf("scene.load"), has.map { it.type })
        val plain = h.session.onEngineMessage("request.resync", "s4", buildJsonObject { put("reason", "revision_gap") })
        assertEquals(listOf("scene.load"), plain.map { it.type }, "after a hello went out, a plain resync is just the scene")
    }

    // ---------------------------------------------------------------- TECH 2: op ids survive a host kill

    @Test
    fun opIds_lifeEvent_shelf_memory_photoIndex_invites_resendAfterHostKill_appliesOnce() = runBlocking<Unit> {
        fixture.epochMillis = monday + 10 * hour
        val h = start()
        fun s(v: String) = kotlinx.serialization.json.JsonPrimitive(v)
        fun b(v: Boolean) = kotlinx.serialization.json.JsonPrimitive(v)

        // LIFE_EVENT water: counted once
        val w1 = h.send("LIFE_EVENT", "op-water", mapOf("event" to s("water")))
        assertEquals("op-water", w1.payload["op"]!!.jsonPrimitive.content)
        // SHELF_SET
        h.send("SHELF_SET", "op-shelf", mapOf("ids" to buildJsonArray { add(s("cat_bell")) }))
        // MEMORY_OPEN
        h.send("MEMORY_OPEN", "op-mem", mapOf("month" to s("2026-10")))
        // photo index
        val ph1 = h.send("LOCAL_SET", "op-photo", mapOf("section" to s("photos"), "key" to s("ph1"), "value" to s("2026-11-30|window")))
        val photos1 = h.life()["photos"]!!.jsonArray.size
        // INVITES_SET
        h.send("INVITES_SET", "op-inv", mapOf("on" to b(true)))
        val months1 = h.feature.dailyRewards!!.life!!.snapshot(h.userId)["memory"]!!.jsonArray.toString()

        start(h)   // host killed: new process, same files
        val w2 = h.send("LIFE_EVENT", "op-water", mapOf("event" to s("water")))
        assertTrue(w2.replayed(), "LIFE_EVENT resend is replayed")
        val sh2 = h.send("SHELF_SET", "op-shelf", mapOf("ids" to buildJsonArray { add(s("cat_bell")) }))
        assertTrue(sh2.replayed(), "SHELF_SET resend is replayed")
        val m2 = h.send("MEMORY_OPEN", "op-mem", mapOf("month" to s("2026-10")))
        assertTrue(m2.replayed(), "MEMORY_OPEN resend is replayed")
        val ph2 = h.send("LOCAL_SET", "op-photo", mapOf("section" to s("photos"), "key" to s("ph1"), "value" to s("2026-11-30|window")))
        assertTrue(ph2.replayed(), "photo index resend is replayed")
        assertEquals(photos1, h.life()["photos"]!!.jsonArray.size, "the photo is indexed once")
        val i2 = h.send("INVITES_SET", "op-inv", mapOf("on" to b(true)))
        assertTrue(i2.replayed(), "INVITES_SET resend is replayed")
        assertTrue(h.life()["flags"]!!.jsonObject["invites"]!!.jsonPrimitive.boolean)
        assertEquals(months1, h.feature.dailyRewards!!.life!!.snapshot(h.userId)["memory"]!!.jsonArray.toString(), "month counters unchanged by the resends")
    }
    // ---------------------------------------------------------------- TECH 5

    @Test
    fun invites_nextAttempt_aimsAtTheNextAllowedWindow() {
        val bkk = kotlinx.datetime.TimeZone.of("Asia/Bangkok")
        val ten = at2(27, 10)
        assertEquals(ten + AsaHomeInvites.MIN_RETRY_MS, AsaHomeInvites.nextAttemptMs(ten, bkk, 0, 0, false), "free now: soon, never a tight loop")
        assertEquals(ten + AsaHomeInvites.MIN_GAP_MS, AsaHomeInvites.nextAttemptMs(ten, bkk, 1, ten, false), "5 h after the last one")
        assertEquals(at2(28, 8), AsaHomeInvites.nextAttemptMs(at2(27, 19), bkk, 1, at2(27, 19), false), "gap ends in quiet hours: next morning 08:00")
        assertEquals(at2(28, 8), AsaHomeInvites.nextAttemptMs(ten, bkk, 2, at2(27, 9), false), "2 sent today: tomorrow morning")
        assertEquals(at2(28, 8), AsaHomeInvites.nextAttemptMs(ten, bkk, 0, 0, true), "already visited: tomorrow morning")
        assertEquals(at2(28, 8), AsaHomeInvites.nextAttemptMs(at2(27, 23), bkk, 0, 0, false), "22:00+ : tomorrow 08:00")
        assertEquals(at2(28, 8), AsaHomeInvites.nextAttemptMs(at2(28, 2), bkk, 0, 0, false), "before 08:00: this morning 08:00")
    }

    private fun at2(d: Int, h: Int): Long =
        java.time.ZonedDateTime.of(2026, 11, d, h, 0, 0, 0, java.time.ZoneId.of("Asia/Bangkok")).toInstant().toEpochMilli()

    @Test
    fun photoIndex_followsTheFilesOnDisk_countersStay() = runBlocking<Unit> {
        fixture.epochMillis = monday + 10 * hour
        val h = start()
        val life = h.feature.dailyRewards!!.life!!
        for (i in 1..4) life.localSet(h.userId, "photos", "p$i.png", "2026-11-30|")
        val month = life.snapshot(h.userId)["memory"]!!.jsonArray.toString()
        val r = life.localSet(h.userId, "photos_keep", "", "p3.png,p4.png")
        assertTrue(r.accepted)
        val ids = life.snapshot(h.userId)["photos"]!!.jsonArray.map { it.jsonObject["id"]!!.jsonPrimitive.content }
        assertEquals(listOf("p3.png", "p4.png"), ids, "deleted files leave the index")
        assertEquals(month, life.snapshot(h.userId)["memory"]!!.jsonArray.toString(), "month photo counts are history, not trimmed")
    }
}

