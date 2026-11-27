package io.github.tavantuan24.asalife.asahome.life

import io.github.tavantuan24.asalife.asahome.AsaHomeFeature
import io.github.tavantuan24.asalife.asahome.bridge.AsaHomeHostSession
import io.github.tavantuan24.asalife.data.local.FileDatabaseFixture
import io.github.tavantuan24.asalife.data.repository.RoomWalletRepository
import io.github.tavantuan24.asalife.data.repository.seededDatabase
import java.io.File
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.runBlocking
import kotlinx.datetime.LocalDate
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.boolean
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.int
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

/** Wave 2 (home review t282): Kotlin-owned life state on a real Room v16 database + wallet ledger. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], manifest = Config.NONE)
class AsaHomeLifeTest {
    private val fixture = FileDatabaseFixture()
    private val day = 86_400_000L
    private val hour = 3_600_000L

    @After
    fun tearDown() = fixture.close()

    private class Env(val feature: AsaHomeFeature, val life: AsaHomeLife, val userId: String, val balance: suspend () -> Long, val store: AsaHomeLifeStore)

    private suspend fun env(store: AsaHomeLifeStore = InMemoryAsaHomeLifeStore()): Env {
        val (db, userId) = fixture.seededDatabase()
        val feature = AsaHomeFeature.room(db, fixture.time, RoomWalletRepository(db), starterFurniture = false, lifeStore = store) { userId }
        feature.ensureReady()
        return Env(feature, feature.dailyRewards!!.life!!, userId, { db.walletDao().balance(userId) }, store)
    }

    @Test
    fun dailyTasks_visitPlusTwoRotating_stablePerDay() = runBlocking<Unit> {
        val e = env()
        val sets = (0 until 10).map { i ->
            val d = LocalDate(2026, 11, 1 + i)
            val a = e.life.tasksFor(e.userId, d).map { it.id }
            assertEquals(a, e.life.tasksFor(e.userId, d).map { it.id }, "stable for the day")
            assertEquals(3, a.size)
            assertEquals("notice", a.first(), "round F: notice a trace / read Asa's note replaces Ghé nhà")
            assertEquals(3, a.toSet().size)
            assertTrue(a.all { id -> AsaHomeLifeContent.TASKS.any { it.id == id } })
            a.toSet()
        }
        assertTrue(sets.toSet().size >= 4, "tasks rotate across days (${sets.toSet().size} sets)")
        assertEquals(13, AsaHomeLifeContent.TASKS.size)   // round F: + "notice"
    }

    @Test
    fun care_cooldown_bondCap_noPenalty() = runBlocking<Unit> {
        val e = env()
        fixture.epochMillis = 1_795_996_800_000L + 8 * hour
        val first = e.life.care(e.userId, "tea")
        assertTrue(first.accepted)
        val again = e.life.care(e.userId, "tea")
        assertFalse(again.accepted)
        assertEquals("cooldown", again.reason)
        assertEquals(1, e.life.carePoints(e.userId), "a refused care never removes points")
        fixture.epochMillis += 2 * hour + 1000
        assertTrue(e.life.care(e.userId, "tea").accepted)
        for (k in listOf("cook", "teddy", "read", "sit")) assertTrue(e.life.care(e.userId, k).accepted)
        assertEquals(AsaHomeLifeContent.CARE_BOND_PER_DAY, e.life.carePoints(e.userId), "bond points capped per day")
        assertFalse(e.life.care(e.userId, "nope").accepted)
    }

    @Test
    fun rotatingTask_paysOnceThroughTheLedger() = runBlocking<Unit> {
        val e = env()
        fixture.epochMillis = 1_795_996_800_000L + 8 * hour
        // find a day whose rotating set has "tea"
        var guard = 0
        while (e.life.tasksFor(e.userId, fixture.time.snapshot().localDate).none { it.id == "tea" } && guard++ < 60) fixture.epochMillis += day
        val before = e.balance()
        val r = e.life.care(e.userId, "tea")
        assertEquals(setOf("tea"), r.justTasks)
        // Review round G (tech 5): the profile id is random, so the day's wish may also be the tea
        // wish and pay on top; the task part is always exactly 10 (was flaky: got 20).
        val wishCoins = r.wish?.let { id -> (AsaHomeLifeExtras.WISHES + AsaHomeLifeRoundF.ALL_EVENTS.map { it.wish }).first { it.id == id }.reward } ?: 0L
        assertEquals(10L, r.coins - wishCoins)
        assertEquals(before + 10L + wishCoins, e.balance())
        fixture.epochMillis += 3 * hour
        val r2 = e.life.care(e.userId, "tea")
        assertTrue(r2.accepted)
        assertTrue(r2.justTasks.isEmpty())
        assertEquals(before + 10L + wishCoins, e.balance(), "the same task never pays twice")
        val p = e.feature.dailyRewards!!.snapshot(e.userId)
        assertEquals(3, p.tasks.size)
        assertTrue(p.tasks.single { it.id == "tea" }.done)
    }

    @Test
    fun weeklyStory_sevenChapters_paysSixtyOncePerIsoWeek() = runBlocking<Unit> {
        val e = env()
        fixture.epochMillis = 1_795_996_800_000L // Monday 2026-11-30 00:00 UTC
        val week = e.life.isoWeek(fixture.time.snapshot().localDate)
        assertEquals("2026-W49", week)
        assertFalse(e.life.readChapter(e.userId).accepted, "locked until a care moment or task today")
        val before = e.balance()
        var read = 0
        var coins = 0L
        var keepsakes = setOf<String>()
        for (d in 0 until 7) {
            for (k in listOf("tea", "read", "sit")) e.life.care(e.userId, k)
            repeat(3) {
                val r = e.life.readChapter(e.userId)
                if (r.accepted) {
                    read++
                    coins += r.coins
                    keepsakes = keepsakes + r.justKeepsakes
                }
            }
            fixture.epochMillis += day
        }
        // Review round F: 2 chapters every day and the next story starts right away: 14 reads = 2 stories.
        assertEquals(14, read, "2 chapters every day, no wait for Monday")
        assertTrue(coins >= AsaHomeLifeContent.QUEST_REWARD)
        assertTrue(keepsakes.any { it.startsWith("quest_") })
        assertTrue(e.feature.dailyRewards!!.isGranted(AsaHomeLife.questKey(e.userId, week)))
        assertTrue(e.balance() >= before + AsaHomeLifeContent.QUEST_REWARD)
    }

    @Test
    fun localData_movedToKotlin_survivesARestart_atomicFile() = runBlocking<Unit> {
        val dir = File(fixture.directory, "life")
        val file = File(dir, "life.json")
        val e = env(FileAsaHomeLifeStore(file))
        val today = fixture.time.snapshot().localDate.toString()
        e.life.localSet(e.userId, "mood", today, "happy")
        val g = e.life.localSet(e.userId, "guests", "cat", today)
        assertTrue("cat_bell" in g.justKeepsakes)
        e.life.localSet(e.userId, "flags", "camera_hint", "true")
        e.life.localSet(e.userId, "photos", "p1.png", "$today|cat")
        assertFalse(File(dir, "life.json.tmp").exists(), "no temp file left behind")
        val again = AsaHomeLife(FileAsaHomeLifeStore(file), fixture.time)
        val snap = again.snapshot(e.userId)
        assertEquals("happy", snap["mood"]!!.jsonObject[today]!!.jsonPrimitive.content)
        assertEquals(today, snap["guests"]!!.jsonObject["cat"]!!.jsonPrimitive.content)
        assertTrue(snap["flags"]!!.jsonObject["camera_hint"]!!.jsonPrimitive.boolean)
        assertEquals("p1.png", snap["photos"]!!.jsonArray.single().jsonObject["id"]!!.jsonPrimitive.content)
        assertTrue(snap["shelf"]!!.jsonArray.any { it.jsonPrimitive.content == "cat_bell" }, "new keepsakes go on the shelf")
        assertEquals(AsaHomeLifeContent.KEEPSAKES.size, snap["keepsakes"]!!.jsonArray.size)
        assertEquals(AsaHomeLifeContent.GOALS.size, snap["goals"]!!.jsonArray.size)
        assertTrue(snap["memory"]!!.jsonArray.isNotEmpty())
    }

    @Test
    fun hostSession_careAction_repliesLifeUpdate_andHelloCarriesLife() = runBlocking<Unit> {
        val e = env()
        val session: AsaHomeHostSession = e.feature.hostSession()
        val ready = session.onEngineMessage("engine.ready", "e1", JsonObject(emptyMap()))
        // round F TECH 3: no life in host.hello; scene.load carries it (with its revision)
        val hello = ready.single { it.type == "host.hello" }.payload
        assertNull(hello["life"])
        val load = ready.single { it.type == "scene.load" }.payload
        assertEquals(5, load["life"]!!.jsonObject["care"]!!.jsonArray.size)
        assertNotNull(load["lifeRev"])
        val out = session.onEngineMessage("event.ui", "e2", buildJsonObject { put("action", "CARE"); put("kind", "teddy") })
        val upd = out.first { it.type == "life.update" }.payload
        assertTrue(upd["result"]!!.jsonObject["accepted"]!!.jsonPrimitive.boolean)
        assertTrue(upd["delta"] != null && upd["life"] == null, "life.update is a revisioned delta")
        val teddy = session.lastLifeSent!!["care"]!!.jsonArray.map { it.jsonObject }.single { it["id"]!!.jsonPrimitive.content == "teddy" }
        assertTrue(teddy["cooldownLeftS"]!!.jsonPrimitive.long > 0L)
        assertEquals(1, teddy["count"]!!.jsonPrimitive.int)
        val set = session.onEngineMessage("event.ui", "e3", buildJsonObject { put("action", "LOCAL_SET"); put("section", "flags"); put("key", "dock_hint"); put("value", "true") })
        assertTrue(set.any { it.type == "life.update" } && session.lastLifeSent!!["flags"]!!.jsonObject["dock_hint"]!!.jsonPrimitive.boolean)
    }
}
