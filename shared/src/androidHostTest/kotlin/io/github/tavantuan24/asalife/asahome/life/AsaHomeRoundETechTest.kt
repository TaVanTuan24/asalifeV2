package io.github.tavantuan24.asalife.asahome.life

import io.github.tavantuan24.asalife.asahome.AsaHomeFeature
import io.github.tavantuan24.asalife.data.local.FileDatabaseFixture
import io.github.tavantuan24.asalife.data.repository.RoomWalletRepository
import io.github.tavantuan24.asalife.data.repository.seededDatabase
import java.io.IOException
import java.util.concurrent.atomic.AtomicInteger
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Round E TECH: onInvites only after an accepted INVITES_SET; widget + worker + host on one AsaHomeLife. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], manifest = Config.NONE)
class AsaHomeRoundETechTest {
    private val fixture = FileDatabaseFixture()
    private val hour = 3_600_000L
    private val monday = 1_795_996_800_000L

    @After
    fun tearDown() = fixture.close()

    private class SwitchStore : AsaHomeLifeStore {
        @Volatile var text: String? = null
        @Volatile var blocked = false
        val writes = AtomicInteger()
        override fun read(): String? {
            if (blocked) throw IOException("busy")
            return text
        }
        override fun write(text: String) { writes.incrementAndGet(); this.text = text }
    }

    private fun ui(action: String, op: String, vararg f: Pair<String, String>) =
        JsonObject(mapOf("action" to JsonPrimitive(action), "op" to JsonPrimitive(op)) + f.associate { it.first to JsonPrimitive(it.second) })

    @Test
    fun invitesSet_onInvitesOnlyWhenKotlinSavedIt() = runBlocking<Unit> {
        fixture.epochMillis = monday + 10 * hour
        val (db, uid) = fixture.seededDatabase()
        val store = SwitchStore().apply { blocked = true }
        val feature = AsaHomeFeature.room(db, fixture.time, RoomWalletRepository(db), starterFurniture = false, lifeStore = store) { uid }
        feature.ensureReady()
        val calls = mutableListOf<Boolean>()
        val session = feature.hostSession(onInvites = { calls += it })
        session.onEngineMessage("event.ui", "e1", ui("INVITES_SET", "op-inv-1", "on" to "true"))
        assertTrue(calls.isEmpty(), "a blocked store saves nothing, so the worker is not switched")
        assertEquals(1, session.invitesSkipped)
        store.blocked = false
        fixture.epochMillis += AsaHomeLife.READ_RETRY_MS + 1
        session.onEngineMessage("event.ui", "e2", ui("INVITES_SET", "op-inv-2", "on" to "true"))
        assertEquals(listOf(true), calls)
        session.onEngineMessage("event.ui", "e3", ui("INVITES_SET", "op-inv-3", "on" to "false"))
        assertEquals(listOf(true, false), calls)
    }

    @Test
    fun widgetWorkerAndHost_onOneLife_concurrently_nothingLost() = runBlocking<Unit> {
        fixture.epochMillis = monday + 10 * hour
        val (db, uid) = fixture.seededDatabase()
        val store = SwitchStore()
        val feature = AsaHomeFeature.room(db, fixture.time, RoomWalletRepository(db), starterFurniture = false, lifeStore = store) { uid }
        feature.ensureReady()
        val session = feature.hostSession()
        val n = 40
        val glances = AtomicInteger()
        val host = async(Dispatchers.Default) {
            repeat(n) { i -> session.onEngineMessage("event.ui", "e$i", ui("LOCAL_SET", "op-c-$i", "section" to "flags", "key" to "k$i", "value" to "true")) }
        }
        val widget = async(Dispatchers.Default) {
            repeat(n) { if (feature.glance() != null) glances.incrementAndGet(); feature.coinBalance() }
        }
        val worker = async(Dispatchers.Default) {
            repeat(n) {
                val g = assertNotNull(feature.glance())
                AsaHomeInvites.copyFor(it.toLong(), sentToday = 0, catVisiting = g.catVisiting, storyReady = false, raining = g.raining, hour = 9)
                glances.incrementAndGet()
            }
        }
        listOf(host, widget, worker).awaitAll()
        assertEquals(2 * n, glances.get())
        val flags = Json.parseToJsonElement(store.text!!).jsonObject["users"]!!.jsonObject[uid]!!.jsonObject["flags"]!!.jsonObject
        assertEquals((0 until n).map { "k$it" }.toSet(), flags.keys.filter { it.startsWith("k") }.toSet(), "every host write survived the readers")
    }

    /**
     * Preview data: a real Kotlin life snapshot after two days of play (guests named and petted,
     * a purchase, a pinned saving goal, yesterday's mood). Written to ASAHOME_DUMP_LIFE when set,
     * for tests/capture_r5.gd; otherwise only checked.
     */
    @Test
    fun previewLife_realSnapshot_dump() = runBlocking<Unit> {
        fixture.epochMillis = monday + 9 * hour        // Monday
        val (db, uid) = fixture.seededDatabase()
        val feature = AsaHomeFeature.room(db, fixture.time, RoomWalletRepository(db), starterFurniture = false, lifeStore = InMemoryAsaHomeLifeStore()) { uid }
        feature.ensureReady()
        val s1 = feature.hostSession()
        s1.onEngineMessage("engine.ready", "r1", JsonObject(mapOf("engine" to JsonPrimitive("godot"))))
        val sets = listOf(
            Triple("guests", "cat", ""), Triple("guests", "rabbit", ""), Triple("guests", "bird", ""),
            Triple("guest_names", "cat", "Mướp"), Triple("guest_names", "rabbit", "Bông"),
            Triple("mood", "today", "tired"),
            Triple("saving", "sofa_pink", "sofa_pink|Ghế sofa hồng|240"),
        )
        for ((i, t) in sets.withIndex()) {
            s1.onEngineMessage("event.ui", "p$i", ui("LOCAL_SET", "op-p-$i", "section" to t.first, "key" to t.second, "value" to t.third))
        }
        for (k in listOf("cat", "rabbit", "cat")) s1.onEngineMessage("event.ui", "pet-$k", ui("PET", "op-pet-$k-${System.nanoTime()}", "kind" to k))
        s1.onEngineMessage("event.ui", "tea", ui("CARE", "op-tea", "care" to "tea"))
        // next day (Tuesday 16:00): the room opens again
        fixture.epochMillis = monday + 24 * hour + 16 * hour
        val s2 = feature.hostSession()
        val out = s2.onEngineMessage("engine.ready", "r2", JsonObject(mapOf("engine" to JsonPrimitive("godot"))))
        val load = out.first { it.type == "scene.load" }
        val life = load.payload["life"]!!.jsonObject
        assertTrue("wish" in life && "lures" in life && "talks" in life, "the preview has the round E fields: ${life.keys}")
        System.getenv("ASAHOME_DUMP_LIFE")?.takeIf { it.isNotBlank() }?.let { path ->
            java.io.File(path).writeText(life.toString())
        }
    }

    /**
     * Round F preview data: three days in a row (streak 3), the puppy and hamster met and named,
     * an iced-tea answer on the sit talk, a story half read. Written to ASAHOME_DUMP_LIFE_R6 when
     * set, for tests/capture_r6.gd; the greeting has a callback in it.
     */
    @Test
    fun previewLifeR6_realSnapshot_dump() = runBlocking<Unit> {
        fixture.epochMillis = monday + 9 * hour
        val (db, uid) = fixture.seededDatabase()
        val feature = AsaHomeFeature.room(db, fixture.time, RoomWalletRepository(db), starterFurniture = false, lifeStore = InMemoryAsaHomeLifeStore()) { uid }
        feature.ensureReady()
        var load: JsonObject? = null
        for (d in 0 until 3) {
            fixture.epochMillis = monday + d * 24 * hour + (9 + d * 3) * hour
            val s = feature.hostSession()
            val out = s.onEngineMessage("engine.ready", "r$d", JsonObject(mapOf("engine" to JsonPrimitive("godot"))))
            load = out.first { it.type == "scene.load" }.payload["life"]!!.jsonObject
            if (d == 0) {
                val sets = listOf(
                    Triple("guests", "cat", ""), Triple("guests", "rabbit", ""), Triple("guests", "puppy", ""), Triple("guests", "hamster", ""),
                    Triple("guest_names", "cat", "Mướp"), Triple("guest_names", "puppy", "Mochi"),
                    Triple("saving", "sofa_pink", "sofa_pink|Ghế sofa hồng|240"),
                )
                for ((i, t) in sets.withIndex()) {
                    s.onEngineMessage("event.ui", "p$i", ui("LOCAL_SET", "op-r6-$i", "section" to t.first, "key" to t.second, "value" to t.third))
                }
                s.onEngineMessage("event.ui", "sit", ui("CARE", "op-r6-sit", "care" to "sit", "choice" to "t_tea:1"))
                s.onEngineMessage("event.ui", "pet", ui("PET", "op-r6-pet", "kind" to "puppy"))
            }
        }
        val life = load!!
        assertEquals(3, life["streak"]!!.jsonPrimitive.content.toInt(), "three days in a row: ${life["streak"]}")
        assertTrue("callback" in life, "the third day greets with a callback: ${life.keys}")
        System.getenv("ASAHOME_DUMP_LIFE_R6")?.takeIf { it.isNotBlank() }?.let { path -> java.io.File(path).writeText(life.toString()) }
    }
}
