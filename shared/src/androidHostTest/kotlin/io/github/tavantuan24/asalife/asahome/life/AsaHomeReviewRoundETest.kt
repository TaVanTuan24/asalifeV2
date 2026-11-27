package io.github.tavantuan24.asalife.asahome.life

import io.github.tavantuan24.asalife.asahome.AsaHomeFeature
import io.github.tavantuan24.asalife.asahome.economy.AsaHomeCompanion
import io.github.tavantuan24.asalife.data.local.FileDatabaseFixture
import io.github.tavantuan24.asalife.data.repository.RoomWalletRepository
import io.github.tavantuan24.asalife.data.repository.seededDatabase
import java.io.IOException
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.runBlocking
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

/** Review round E: pacing, memory, sit exchanges, one wish list, guests, honest invites, saving goal, blocked store, ready coalescing. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], manifest = Config.NONE)
class AsaHomeReviewRoundETest {
    private val fixture = FileDatabaseFixture()
    private val hour = 3_600_000L
    private val day = 86_400_000L
    private val monday = 1_795_996_800_000L // Monday 2026-11-30 00:00 UTC

    @After
    fun tearDown() = fixture.close()

    private class FlakyStore : AsaHomeLifeStore {
        var text: String? = null
        var writes = 0
        var readFails = 0
        override fun read(): String? {
            if (readFails > 0) { readFails--; throw IOException("busy") }
            return text
        }
        override fun write(text: String) { writes++; this.text = text }
    }

    private val paid = mutableMapOf<String, Long>()
    private fun life(store: AsaHomeLifeStore = InMemoryAsaHomeLifeStore()) =
        AsaHomeLife(store, fixture.time, grant = { _, key, amount, _ -> if (key in paid) false else { paid[key] = amount; true } }, granted = { it in paid })

    // ---------------------------------------------------------------- TECH 1: blocked store

    @Test
    fun blockedStore_rejectsBeforeTheAction_thenAppliesExactlyOnce_noStateLost() = runBlocking<Unit> {
        fixture.epochMillis = monday + 10 * hour
        val store = FlakyStore().apply { text = """{"version":1,"users":{"u":{"flags":{"old":true}}}}"""; readFails = 100 }
        val l = life(store)
        var ran = 0
        val blocked = l.applyOnce("u", "op-care-1") { ran++; l.care("u", "tea") }
        assertFalse(blocked.accepted)
        assertEquals("storage", blocked.reason)
        assertEquals(0, ran, "the action never runs while the store is blocked")
        assertEquals(0, store.writes)
        store.readFails = 0
        fixture.epochMillis += AsaHomeLife.READ_RETRY_MS + 1
        val ok = l.applyOnce("u", "op-care-1") { ran++; l.care("u", "tea") }
        assertTrue(ok.accepted, "the same op is applied after unblock")
        val again = l.applyOnce("u", "op-care-1") { ran++; l.care("u", "tea") }
        assertTrue(again.replayed, "and exactly once")
        assertEquals(1, ran)
        val users = kotlinx.serialization.json.Json.parseToJsonElement(store.text!!).jsonObject["users"]!!.jsonObject["u"]!!.jsonObject
        assertTrue("old" in users["flags"]!!.jsonObject, "the disk state was kept")
        assertTrue(users.toString().contains("tea"), "the care was saved")
    }

    // ---------------------------------------------------------------- TECH 2: engine.ready coalescing

    @Test
    fun twoEngineReady_oneOnEnter_secondFromCache() = runBlocking<Unit> {
        fixture.epochMillis = monday + 10 * hour
        val (db, uid) = fixture.seededDatabase()
        val feature = AsaHomeFeature.room(db, fixture.time, RoomWalletRepository(db), starterFurniture = false, lifeStore = InMemoryAsaHomeLifeStore()) { uid }
        feature.ensureReady()
        var pendingTaken = 0
        val session = feature.hostSession(takePendingFurnitureId = { pendingTaken++; null })
        val (a, b) = listOf("r1", "r2").map { id -> async { session.onEngineMessage("engine.ready", id, buildJsonObject { put("engine", "godot") }) } }.awaitAll()
        assertEquals("host.hello", a.first().type)
        assertEquals("host.hello", b.first().type)
        assertEquals(setOf("r1", "r2"), setOf(a.first().replyTo, b.first().replyTo), "each ready gets its own reply")
        assertTrue(b.any { it.type == "scene.load" } && a.any { it.type == "scene.load" })
        assertEquals(1, session.readyRuns, "one onEnter")
        assertEquals(1, session.readyCoalesced)
        assertEquals(1, pendingTaken, "the pending furniture is taken once")
        session.onEngineMessage("engine.ready", "r3", buildJsonObject { put("engine", "godot") })
        assertEquals(1, session.readyRuns)
    }

    // ---------------------------------------------------------------- GAME 1: pacing

    @Test
    fun pacing_constants() {
        assertFalse(AsaHomeLifeRoundE.STORY_WAITS_FOR_MONDAY)   // round F (t286u)
        assertEquals(2, AsaHomeLifeRoundF.CHAPTERS_PER_DAY)
        assertEquals(1, AsaHomeLifeExtras.CHAPTERS_WEEKDAY)
        assertEquals(2, AsaHomeLifeExtras.CHAPTERS_WEEKEND)
    }

    // ---------------------------------------------------------------- GAME 2: memory + sit

    @Test
    fun memory_callbackFromYesterday_lastPurchase_daysAway() = runBlocking<Unit> {
        assertTrue(AsaHomeLifeRoundE.CALLBACKS.size >= 20)
        fixture.epochMillis = monday + 10 * hour
        val l = life()
        l.arrive("u", emptySet())
        l.localSet("u", "mood", "2026-11-30", "sad")
        l.notePurchase("u", "plant_monstera", "Chậu trầu bà")
        fixture.epochMillis += day
        l.arrive("u", emptySet())
        val s = l.snapshot("u")
        assertEquals(1, s["daysAway"]!!.jsonPrimitive.int)
        assertEquals("sad", s["moodYesterday"]!!.jsonPrimitive.content)
        val cb = s["callback"]!!.jsonObject
        val def = AsaHomeLifeRoundE.CALLBACKS.first { it.id == cb["id"]!!.jsonPrimitive.content }
        assertTrue("mood_low" in def.needs || "mood_stressed" in def.needs, "a low day yesterday comes first: ${def.id}")
        assertFalse(cb["text"]!!.jsonPrimitive.content.contains("{"), "placeholders filled")
        assertEquals("Chậu trầu bà", s["lastPurchase"]!!.jsonObject["name"]!!.jsonPrimitive.content)
        // a week away
        fixture.epochMillis += 8 * day
        l.arrive("u", emptySet())
        val s2 = l.snapshot("u")
        assertEquals(8, s2["daysAway"]!!.jsonPrimitive.int)
        val id2 = s2["callback"]!!.jsonObject["id"]!!.jsonPrimitive.content
        assertTrue(AsaHomeLifeRoundE.CALLBACKS.first { it.id == id2 }.needs.any { it == "days_7" || it == "days_3" }, "a long absence is noticed: $id2")
        // every callback renders cleanly with all facts
        AsaHomeLifeRoundE.CALLBACKS.forEach { c -> assertFalse("—" in c.text || "–" in c.text, c.id) }
    }

    @Test
    fun sit_thirtyTwoStepExchanges_threeADay_answerReturned_noRepeat() = runBlocking<Unit> {
        assertTrue(AsaHomeLifeRoundE.TALKS.size >= 30)
        AsaHomeLifeRoundE.TALKS.forEach { assertTrue(it.replies.size in 2..3, it.id) }
        assertEquals(AsaHomeLifeRoundE.TALKS.size, AsaHomeLifeRoundE.TALKS.map { it.id }.toSet().size)
        fixture.epochMillis = monday + 10 * hour
        val l = life()
        val talks = l.snapshot("u")["talks"]!!.jsonArray
        assertEquals(3, talks.size)
        val t = talks[0].jsonObject
        val id = t["id"]!!.jsonPrimitive.content
        val answer = t["replies"]!!.jsonArray[1].jsonObject["answer"]!!.jsonPrimitive.content
        val r = l.care("u", "sit", choice = "$id:1")
        assertTrue(r.accepted)
        assertEquals(answer, r.talk)
        assertTrue(AsaHomeLife.resultFromJson(AsaHomeLife.resultJson(r).toString())!!.talk == answer, "the answer survives the op cache")
        fixture.epochMillis += day
        val next = l.snapshot("u")["talks"]!!.jsonArray.map { it.jsonObject["id"]!!.jsonPrimitive.content }
        assertFalse(id in next, "a heard exchange does not come back soon")
    }

    // ---------------------------------------------------------------- GAME 3: one wish list

    @Test
    fun wishes_oneMergedList_paidModestly_c1Retired() = runBlocking<Unit> {
        assertTrue(AsaHomeLifeExtras.WISHES.size in 18..22)
        assertEquals(AsaHomeLifeExtras.WISHES.size, AsaHomeLifeExtras.WISHES.map { it.id }.toSet().size)
        assertTrue(AsaHomeLifeExtras.WISHES.count { it.reward == AsaHomeLifeRoundE.WISH_INTERACT_REWARD } > AsaHomeLifeExtras.WISHES.size / 2, "mostly interactions")
        assertTrue(AsaHomeLifeExtras.WISHES.all { it.reward in 1L..10L }, "modest")
        fixture.epochMillis = monday + 10 * hour
        val (db, uid) = fixture.seededDatabase()
        val feature = AsaHomeFeature.room(db, fixture.time, RoomWalletRepository(db), starterFurniture = false, lifeStore = InMemoryAsaHomeLifeStore()) { uid }
        feature.ensureReady()
        val rewards = feature.dailyRewards!!
        val life = rewards.life!!
        val presence = rewards.onEnter(uid)
        assertTrue(presence.toJson()["wishes"]?.jsonArray.isNullOrEmpty(), "the C1 wish card is retired when the life layer exists")
        val wish = life.snapshot(uid)["wish"]!!.jsonObject
        assertEquals(AsaHomeLifeRoundE.WISH_TITLE, wish["title"]!!.jsonPrimitive.content)
        val def = AsaHomeLifeExtras.wishById(wish["id"]!!.jsonPrimitive.content)!!
        assertEquals(def.reward, wish["reward"]!!.jsonPrimitive.long)
        val r = life.event(uid, def.event)
        assertEquals(def.id, r.wish)
        assertTrue(rewards.isGranted(AsaHomeLife.wishKey(uid, "2026-11-30", def.id)), "paid under the C1 key so the bond still counts it")
        assertNull(life.event(uid, def.event).wish, "once a day")
        // the diary still tells it
        val lines = AsaHomeCompanion.diaryLines(AsaHomeCompanion.DayFacts(date = kotlinx.datetime.LocalDate(2026, 11, 30), visited = true, talked = false, placed = false, giftAmount = 0, wishIds = listOf(def.id), lifeDone = 0, boughtFurniture = 0, bondLevel = null, welcomeBack = false))
        assertTrue(lines.any { def.name in it.vi })
    }

    // ---------------------------------------------------------------- GAME 4: guests

    @Test
    fun guests_napGuaranteeOncePerDay_names_milestoneStories() = runBlocking<Unit> {
        fixture.epochMillis = monday + 10 * hour
        val l = life()
        l.arrive("u", setOf("cat"))
        val nap = l.snapshot("u")["napping"]!!.jsonObject
        assertEquals("cat", nap["kind"]!!.jsonPrimitive.content)
        assertTrue(nap["untilMs"]!!.jsonPrimitive.long > fixture.epochMillis)
        val visits = l.snapshot("u").toString()
        l.arrive("u", setOf("cat"))
        assertEquals(visits.length, l.snapshot("u").toString().length, "a second arrive the same day adds nothing")
        assertNull(life().snapshot("x")["napping"], "no lure, no nap")
        // names
        l.localSet("u", "guest_names", "cat", "  Mướp<>!! ")
        assertEquals("Mướp", l.snapshot("u")["guestNames"]!!.jsonObject["cat"]!!.jsonPrimitive.content)
        assertEquals("Một cái tên rất", AsaHomeLifeRoundE.cleanName("Một cái tên rất dài quá đi"))
        assertFalse(l.localSet("u", "guest_names", "dragon", "x").accepted)
        l.localSet("u", "guest_names", "cat", "")
        assertNull(l.snapshot("u")["guestNames"]!!.jsonObject["cat"])
        // milestone stories
        for (kind in listOf("cat", "rabbit", "bird")) for (m in AsaHomeLifeExtras.GUEST_MILESTONES) {
            assertEquals(3, AsaHomeLifeRoundE.milestoneStory(kind, m).size, "$kind $m")
        }
        repeat(3) { i -> fixture.epochMillis += day; l.arrive("u", setOf("cat")) }
        val gift = l.openGift("u", "cat", 3)
        assertEquals(AsaHomeLifeRoundE.milestoneStory("cat", 3), gift.story)
    }

    // ---------------------------------------------------------------- GAME 5: honest invites

    @Test
    fun invites_honestCopy_catOnlyWhenRolled_storyOnlyWhenReadable() = runBlocking<Unit> {
        val all = (AsaHomeInvites.COPY_VI + listOf(AsaHomeInvites.RAIN_COPY, AsaHomeInvites.SUN_COPY, AsaHomeInvites.EVENING_COPY)).joinToString { it.first + it.second }
        assertFalse("lá mới" in all, "no made-up plant growth")
        val noFacts = (0L until 40L).flatMap { d -> (0..1).map { AsaHomeInvites.copyFor(d, it) } }
        assertTrue(noFacts.none { it == AsaHomeInvites.CAT_COPY || it == AsaHomeInvites.STORY_COPY })
        assertEquals(AsaHomeInvites.STORY_COPY, AsaHomeInvites.copyFor(3, 0, storyReady = true))
        assertTrue((0L until 40L).none { AsaHomeInvites.copyFor(it, 0, raining = false, hour = 10) == AsaHomeInvites.RAIN_COPY })
        // the glance uses the same roll as arrive: catVisiting true exactly when arrive brings the cat
        var agree = 0
        var cats = 0
        repeat(20) {
            fixture.epochMillis = monday + it * 2 * day + 10 * hour
            val l = life()
            l.arrive("u$it", setOf("cat"))           // yesterday: the lure is in the room
            fixture.epochMillis += day                 // the worker runs the next morning
            val g = l.glance("u$it")
            val r = l.arrive("u$it", setOf("cat"))
            if ("cat" in r.away) cats++
            if (g.catVisiting == ("cat" in r.away)) agree++
        }
        assertTrue(cats in 1..19, "the roll decides ($cats)")
        assertEquals(20, agree)
    }

    // ---------------------------------------------------------------- GAME 6: saving goal

    @Test
    fun saving_pinnedItem_inSnapshot_clearedWhenBought() = runBlocking<Unit> {
        fixture.epochMillis = monday + 10 * hour
        val l = life()
        l.localSet("u", "saving", "x", "lamp_paper|Đèn giấy|180")
        val sv = l.snapshot("u")["saving"]!!.jsonObject
        assertEquals("lamp_paper", sv["id"]!!.jsonPrimitive.content)
        assertEquals(180L, sv["price"]!!.jsonPrimitive.long)
        l.notePurchase("u", "lamp_paper", "Đèn giấy")
        assertNull(l.snapshot("u")["saving"], "bought together: the goal is done")
        l.localSet("u", "saving", "x", "rug_round|Thảm tròn|90")
        l.localSet("u", "saving", "x", "")
        assertNull(l.snapshot("u")["saving"])
    }
}
