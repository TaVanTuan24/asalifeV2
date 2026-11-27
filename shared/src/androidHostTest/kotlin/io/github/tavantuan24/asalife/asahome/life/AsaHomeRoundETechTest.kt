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
}
