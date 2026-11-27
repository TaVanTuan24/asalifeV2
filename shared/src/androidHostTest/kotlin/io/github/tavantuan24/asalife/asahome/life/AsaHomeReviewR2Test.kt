package io.github.tavantuan24.asalife.asahome.life

import io.github.tavantuan24.asalife.asahome.AsaHomeFeature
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
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.boolean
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

/** Review round 2 (t283u): per-story chapters, care outcomes, guests, return card, seasons, ops, corrupt file. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], manifest = Config.NONE)
class AsaHomeReviewR2Test {
    private val fixture = FileDatabaseFixture()
    private val day = 86_400_000L
    private val hour = 3_600_000L
    private val monday = 1_795_996_800_000L // Monday 2026-11-30 00:00 UTC

    @After
    fun tearDown() = fixture.close()

    private class Env(val feature: AsaHomeFeature, val life: AsaHomeLife, val userId: String, val balance: suspend () -> Long)

    private suspend fun env(store: AsaHomeLifeStore = InMemoryAsaHomeLifeStore()): Env {
        val (db, userId) = fixture.seededDatabase()
        val feature = AsaHomeFeature.room(db, fixture.time, RoomWalletRepository(db), starterFurniture = false, lifeStore = store) { userId }
        feature.ensureReady()
        return Env(feature, feature.dailyRewards!!.life!!, userId) { db.walletDao().balance(userId) }
    }

    private var storyPays = 0

    private suspend fun readAll(e: Env, care: List<String> = listOf("tea", "read", "sit", "teddy")): Int {
        for (k in care) e.life.care(e.userId, k)
        var n = 0
        repeat(4) {
            val r = e.life.readChapter(e.userId)
            if (r.accepted) n++
            if (r.chapter == AsaHomeLifeContent.QUEST_CHAPTERS && r.coins >= AsaHomeLifeContent.QUEST_REWARD) storyPays++
        }
        return n
    }

    @Test
    fun story_perStory_weekend3_nextStartsAfterFinish_payOncePerWeek_week53() = runBlocking<Unit> {
        // Review round E pacing: 1 chapter on weekdays, 2 on Saturday and Sunday; the next story opens
        // on the next ISO Monday after a finish.
        val e = env()
        assertEquals("2026-W53", e.life.isoWeek(LocalDate(2026, 12, 31)))
        assertEquals("2026-W53", e.life.isoWeek(LocalDate(2027, 1, 3)))
        assertEquals("2027-W01", e.life.isoWeek(LocalDate(2027, 1, 4)))
        // Review round F: 2 chapters every day
        assertEquals(2, e.life.chaptersPerDay(LocalDate(2026, 12, 3)))   // Thursday
        assertEquals(2, e.life.chaptersPerDay(LocalDate(2026, 12, 4)))   // Friday
        assertEquals(2, e.life.chaptersPerDay(LocalDate(2026, 12, 5)))   // Saturday
        assertEquals(2, e.life.chaptersPerDay(LocalDate(2026, 12, 6)))   // Sunday
        assertEquals(LocalDate(2026, 12, 7), e.life.nextMonday(LocalDate(2026, 12, 5)))
        assertEquals(LocalDate(2026, 12, 7), e.life.nextMonday(LocalDate(2026, 11, 30)))
        fixture.epochMillis = monday + 9 * hour
        val first = e.life.snapshot(e.userId)["quest"]!!.jsonObject["story"]!!.jsonPrimitive.content
        val perDay = mutableListOf<Int>()
        repeat(4) {
            perDay += readAll(e)
            fixture.epochMillis += day
        }
        // 7 chapters at 2 a day: done on Thursday's first read, the second story opens the same day.
        assertEquals(listOf(2, 2, 2, 2), perDay, "2 chapters every day; the next story starts right away")
        assertEquals(1, storyPays, "60 xu once")
        val q = e.life.snapshot(e.userId)["quest"]!!.jsonObject
        assertTrue(q["story"]!!.jsonPrimitive.content != first, "the next story is chosen once the first is finished")
        assertEquals(1, q["read"]!!.jsonPrimitive.int, "the second story already has its first chapter")
        assertFalse(e.feature.dailyRewards!!.isGranted(AsaHomeLife.questKey2(e.userId, "2026-W49")))
        repeat(3) { readAll(e); fixture.epochMillis += day }   // Fri..Sun: the second story ends Sunday (same week)
        assertTrue(e.feature.dailyRewards!!.isGranted(AsaHomeLife.questKey2(e.userId, "2026-W49")), "a second story in a week pays the half reward")
        val q2 = e.life.snapshot(e.userId)["quest"]!!.jsonObject
        assertEquals(AsaHomeLifeContent.STORIES[2].id, q2["story"]!!.jsonPrimitive.content, "the next unfinished story starts")
        assertEquals(0, q2["cycle"]!!.jsonPrimitive.int)
        assertEquals(AsaHomeLifeRoundF.SECOND_STORY_REWARD.toInt(), q2["secondReward"]!!.jsonPrimitive.int)
    }

    @Test
    fun story_onePerWeek_nextWaitsForMonday_rereadOpen() = runBlocking<Unit> {
        val e = env()
        fixture.epochMillis = monday + 9 * hour
        repeat(3) { readAll(e); fixture.epochMillis += day }   // Mon..Wed: 6 chapters
        assertEquals(0, storyPays)
        assertEquals(2, readAll(e), "Thursday: the last chapter, then the next story opens at once (round F)")
        assertEquals(1, storyPays)
        val q = e.life.snapshot(e.userId)["quest"]!!.jsonObject
        assertNull(q["nextRelease"], "no wait for Monday")
        assertTrue(e.life.snapshot(e.userId).toString().contains(AsaHomeLifeContent.STORIES[0].id), "the finished story stays for rereading")
    }

    @Test
    fun story_oldWeekState_migrates() = runBlocking<Unit> {
        val store = InMemoryAsaHomeLifeStore()
        val e = env(store)
        val uid = e.userId
        store.text = """{"version":1,"users":{"$uid":{"quest":{"2026-W48":{"story":"musicbox","read":3,"perDay":{}}}}}}"""
        val fresh = AsaHomeLife(store, fixture.time)
        val q = fresh.snapshot(uid)["quest"]!!.jsonObject
        assertEquals("musicbox", q["story"]!!.jsonPrimitive.content)
        assertEquals(3, q["read"]!!.jsonPrimitive.int)
    }

    @Test
    fun care_outcomes_proposal_suggest() = runBlocking<Unit> {
        val e = env()
        fixture.epochMillis = monday + 10 * hour
        val counts = mutableMapOf<String, Int>()
        repeat(400) { i ->
            val m = AsaHomeLife.roll("care|u$i|tea|$i|2026-12-01")
            val k = if (m < 5) "secret" else if (m < 30) "special" else "normal"
            counts[k] = (counts[k] ?: 0) + 1
        }
        assertTrue((counts["normal"] ?: 0) in 230..330 && (counts["special"] ?: 0) in 60..140 && (counts["secret"] ?: 0) in 5..40, "about 70 / 25 / 5 ($counts)")
        val r = e.life.care(e.userId, "tea")
        assertTrue(r.accepted && r.moment in setOf("normal", "special", "secret"))
        val wait = e.life.care(e.userId, "tea")
        assertFalse(wait.accepted)
        assertEquals("cooldown", wait.reason)
        assertNotNull(wait.suggest, "a waiting care suggests a free one")
        assertTrue(wait.suggest != "tea")
        assertTrue(e.life.care(e.userId, "tea", proposed = true).accepted, "Asa's proposal skips the cooldown")
        assertTrue(e.life.care(e.userId, "tea", proposed = true).accepted, "twice a day")
        assertFalse(e.life.care(e.userId, "tea", proposed = true).accepted, "not a third time")
        // secret pages appear in the snapshot when unlocked
        repeat(60) { i ->
            fixture.epochMillis += 5 * hour
            e.life.care(e.userId, listOf("tea", "teddy", "read", "sit")[i % 4])
        }
        val pages = e.life.snapshot(e.userId)["pages"]!!.jsonArray
        assertTrue(pages.isNotEmpty(), "a secret diary page shows up after many care moments")
    }

    @Test
    fun guests_petCountsTask_milestoneGifts_offlineVisits_returnCard() = runBlocking<Unit> {
        val e = env()
        fixture.epochMillis = monday + 9 * hour
        val today = fixture.time.snapshot().localDate.toString()
        val v = e.life.localSet(e.userId, "guests", "cat", today)
        assertTrue("guest" !in v.justTasks, "a visit alone never counts the guest task")
        val tasksToday = e.life.tasksFor(e.userId, fixture.time.snapshot().localDate).map { it.id }
        val p = e.life.pet(e.userId, "cat")
        assertTrue(p.accepted)
        if ("guest" in tasksToday) assertTrue("guest" in p.justTasks, "petting counts the guest task")
        assertFalse(e.life.pet(e.userId, "dragon").accepted)
        // review r4: at most 2 visits a day count, so the 3rd counted visit is tomorrow
        e.life.localSet(e.userId, "guests", "cat", today)
        fixture.epochMillis += 24 * hour
        e.life.localSet(e.userId, "guests", "cat", fixture.time.snapshot().localDate.toString())
        fixture.epochMillis -= 24 * hour
        val gifts = e.life.snapshot(e.userId)["gifts"]!!.jsonArray
        assertEquals(1, gifts.size, "the 3rd visit leaves a sparkle gift")
        val before = e.balance()
        val o = e.life.openGift(e.userId, "cat", 3)
        assertEquals(10L, o.coins, "review r3: 10 / 15 / 25 xu")
        assertEquals(before + 10L, e.balance())
        assertFalse(e.life.openGift(e.userId, "cat", 3).accepted, "a gift opens once")
        assertEquals(before + 10L, e.balance())
        assertTrue(AsaHomeLifeExtras.luresMet(listOf("rug_round", "sofa_pink")).contains("cat"))
        assertFalse(AsaHomeLifeExtras.luresMet(listOf("rug_doormat", "sofa_pink")).contains("cat"))
        assertTrue(AsaHomeLifeExtras.luresMet(listOf("plant_a", "plant_b", "plant_c")).contains("rabbit"))
        // away 30 days of 8 hours: offline visits are deterministic and happen on some days only
        var awayDays = 0
        var cards = 0
        repeat(30) {
            fixture.epochMillis += day
            val r = e.life.arrive(e.userId, setOf("cat"), "WORK")
            if ("cat" in r.away) awayDays++
            val again = e.life.arrive(e.userId, setOf("cat"), "WORK")
            assertTrue(again.away.isEmpty(), "at most one offline visit per guest per day")
            val snap = e.life.snapshot(e.userId)
            if (snap["returnCards"]!!.jsonArray.any { it.jsonObject["date"]!!.jsonPrimitive.content == fixture.time.snapshot().localDate.toString() }) cards++
        }
        assertTrue(awayDays in 5..25, "about 45% of days ($awayDays)")
        assertEquals(30, cards, "a return card every day after a long absence")
        val card = e.life.snapshot(e.userId)["returnCards"]!!.jsonArray.first().jsonObject["items"]!!.jsonArray
        assertTrue(card.size in 1..3)
        assertTrue(e.life.snapshot(e.userId)["away"]!!.jsonArray.isNotEmpty() || awayDays == 0)
        e.life.awaySeen(e.userId)
        assertTrue(e.life.snapshot(e.userId)["away"]!!.jsonArray.isEmpty())
    }

    @Test
    fun seasons_afterLevel7_andSoftWish() = runBlocking<Unit> {
        val store = InMemoryAsaHomeLifeStore()
        var points = 100
        val life = AsaHomeLife(store, fixture.time, bondPoints = { _, _ -> points })
        fixture.epochMillis = monday + 18 * hour
        life.care("u", "sit")
        assertEquals(0, life.snapshot("u")["season"]!!.jsonPrimitive.int)
        points = 140 + 60 * 3 + 5   // review r4: level 7 moved to 140
        fixture.epochMillis += 5 * hour
        life.care("u", "teddy")
        val snap = life.snapshot("u")
        assertEquals(3, snap["season"]!!.jsonPrimitive.int, "every 60 points after level 7")
        assertTrue(snap["pages"]!!.jsonArray.any { it.jsonObject["id"]!!.jsonPrimitive.content == "season_1" })
        val w = life.wishFor("u", fixture.time.snapshot().localDate)
        assertTrue(w.id in AsaHomeLifeExtras.WISHES.map { it.id })
        assertTrue(snap["wish"]!!.jsonObject["name"]!!.jsonPrimitive.content.isNotBlank())
        assertFalse(snap["tasks"]!!.jsonArray.first().jsonObject["action"]!!.jsonPrimitive.content.isBlank())
    }

    @Test
    fun ops_replayIsIdempotent_overTheBridge() = runBlocking<Unit> {
        val e = env()
        fixture.epochMillis = monday + 10 * hour
        val session = e.feature.hostSession()
        session.onEngineMessage("engine.ready", "e1", JsonObject(emptyMap()))
        val msg = buildJsonObject { put("action", "CARE"); put("kind", "teddy"); put("op", "op-1") }
        val a = session.onEngineMessage("event.ui", "e2", msg).first { it.type == "life.update" }.payload
        val b = session.onEngineMessage("event.ui", "e3", msg).first { it.type == "life.update" }.payload
        assertTrue(a["result"]!!.jsonObject["accepted"]!!.jsonPrimitive.boolean)
        assertTrue(b["result"]!!.jsonObject["accepted"]!!.jsonPrimitive.boolean, "the resend gets the same answer, not a cooldown")
        assertTrue(b["result"]!!.jsonObject["replayed"]!!.jsonPrimitive.boolean)
        assertEquals("op-1", b["op"]!!.jsonPrimitive.content)
        val count = b["life"]!!.jsonObject["care"]!!.jsonArray.first { it.jsonObject["id"]!!.jsonPrimitive.content == "teddy" }.jsonObject["count"]!!.jsonPrimitive.int
        assertEquals(1, count, "no second care moment")
    }

    @Test
    fun corruptFile_isMovedAside_backupUsed_neverOverwritten() = runBlocking<Unit> {
        val dir = File(fixture.directory, "life_r2").apply { mkdirs() }
        val file = File(dir, "life.json")
        val good = AsaHomeLife(FileAsaHomeLifeStore(file), fixture.time)
        good.localSet("u", "flags", "kept", "true")
        assertTrue(File(dir, "life.json.bak").exists(), "the last good write is kept")
        file.writeText("{ not json at all \u0000")
        val after = AsaHomeLife(FileAsaHomeLifeStore(file, now = { 42L }), fixture.time)
        assertTrue(after.snapshot("u")["flags"]!!.jsonObject["kept"]!!.jsonPrimitive.boolean, "falls back to the backup")
        val aside = File(dir, "life.json.corrupt-42")
        assertTrue(aside.exists(), "the garbage file is moved aside")
        assertTrue(aside.readText().startsWith("{ not json"), "and never overwritten")
        after.localSet("u", "flags", "next", "true")
        assertTrue(file.readText().contains("next"))
        // an unreadable store blocks writes for the session
        val broken = object : AsaHomeLifeStore {
            var writes = 0
            override fun read(): String? = throw java.io.IOException("disk")
            override fun write(text: String) { writes++ }
        }
        val b = AsaHomeLife(broken, fixture.time)
        b.localSet("u", "flags", "x", "true")
        assertTrue(b.writesBlocked)
        assertEquals(0, broken.writes)
        assertNull(AsaHomeLife.resultFromJson("nope"))
    }
}
