package io.github.tavantuan24.asalife.asahome.life

import io.github.tavantuan24.asalife.data.local.FileDatabaseFixture
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.runBlocking
import kotlinx.datetime.LocalDate
import kotlinx.serialization.json.boolean
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Review round H (game 7.0): skill integrity, the Christmas tree, wish rhythm, rainy spells, treats, weekly goals, guests, stories. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], manifest = Config.NONE)
class AsaHomeReviewRoundHTest {
    private val fixture = FileDatabaseFixture()
    private val hour = 3_600_000L
    private val day = 86_400_000L
    private val monday = 1_795_996_800_000L // Monday 2026-11-30 00:00 UTC

    @After
    fun tearDown() = fixture.close()

    private val paid = mutableMapOf<String, Long>()
    private fun life() =
        AsaHomeLife(InMemoryAsaHomeLifeStore(), fixture.time, grant = { _, key, amount, _ -> if (key in paid) false else { paid[key] = amount; true } }, granted = { it in paid })

    private fun msOf(d: LocalDate) = d.toEpochDays().toLong() * day
    private fun next(d: LocalDate, n: Int = 1) = LocalDate.fromEpochDays(d.toEpochDays() + n)

    // ---------------------------------------------------------------- GAME 1
    @Test
    fun perfect_onlyOnSkillCares() {
        assertEquals(setOf("tea", "cook", "teddy", "read"), AsaHomeLifeRoundH.PERFECT_CARES)   // round I: read's beat counts
        assertTrue(AsaHomeLifeRoundH.perfectCounts("tea", "perfect"))
        assertFalse(AsaHomeLifeRoundH.perfectCounts("sit", "perfect"), "sit has no tier")
        assertTrue(AsaHomeLifeRoundH.perfectCounts("read", "perfect"), "round I: read's page turn on the beat carries through")
        assertFalse(AsaHomeLifeRoundH.perfectCounts("tea", "ok"))
    }

    // ---------------------------------------------------------------- GAME 3
    @Test
    fun eventWish_day1ThenEvery3rd_neverATaskDuplicate() = runBlocking<Unit> {
        val l = life()
        var eventDays = 0
        for (i in 0 until 16) {
            val d = next(LocalDate(2026, 12, 15), i)
            val ev = AsaHomeLifeRoundF.eventOn(d)!!
            val dayIdx = AsaHomeLifeRoundF.eventDay(ev.id, d)
            assertEquals(i, dayIdx)
            val tasks = l.tasksFor("u", d).map { it.event }.toSet()
            val w = l.wishFor("u", d)
            assertFalse(w.event in tasks, "the wish ${w.id} repeats a task on $d")
            if (w.id == ev.wish.id) { eventDays++; assertEquals(0, i % 3, "the event wish only on day 1 / every 3rd day ($d)") }
        }
        assertTrue(eventDays >= 2, "the event wish shows on its days ($eventDays)")
        // normal wishes rotate: no same wish on consecutive plain days
        var d = LocalDate(2026, 10, 1)
        repeat(20) { assertNotEquals(l.wishFor("u", d).id, l.wishFor("u", next(d)).id, "$d"); d = next(d) }
    }

    @Test
    fun rainySeason_isShortSpells_withFiveWishesAndTwentyLines() = runBlocking<Unit> {
        var d = LocalDate(2027, 6, 1)
        val spells = mutableListOf<Int>()
        var run = 0
        var rainDays = 0
        while (d <= LocalDate(2027, 9, 30)) {
            val sd = AsaHomeLifeRoundH.spellDay(d)
            if (sd >= 0) { run++; rainDays++; assertEquals("rain", AsaHomeLifeExtras.weatherFor(d.toString())) } else { if (run > 0) spells += run; run = 0 }
            assertEquals(sd >= 0, AsaHomeLifeRoundF.eventOn(d)?.id == "rain" || (sd >= 0 && AsaHomeLifeRoundF.eventOn(d)?.id == "midautumn"))
            d = next(d)
        }
        assertTrue(spells.size >= 8, "many short spells (${spells.size})")
        assertTrue(spells.all { it in 2..8 }, "spells are short: $spells")
        assertTrue(rainDays in 25..70, "about a third of the season rains ($rainDays)")
        assertNull(AsaHomeLifeRoundF.eventOn(LocalDate(2027, 11, 3)), "no rain event outside the season")
        assertTrue(AsaHomeLifeRoundH.RAIN_WISHES.size in 4..6)
        assertTrue(AsaHomeLifeRoundH.RAIN_LINES.size >= 20)
        assertEquals(AsaHomeLifeRoundH.RAIN_LINES.size, AsaHomeLifeRoundH.RAIN_LINES_EN.size)
        // several different rainy wishes across the season's spell starts
        val l = life()
        val wishes = mutableSetOf<String>()
        d = LocalDate(2027, 6, 1)
        while (d <= LocalDate(2027, 9, 30)) {
            if (AsaHomeLifeRoundH.spellDay(d) == 0 && AsaHomeLifeRoundF.eventOn(d)?.id == "rain") wishes += l.wishFor("u", d, caps = setOf("window", "seat", "teddy", "plant")).id
            d = next(d)
        }
        assertTrue(wishes.count { it.startsWith("w_ev_rain") } >= 3, "rainy wishes rotate: $wishes")
    }

    // ---------------------------------------------------------------- GAME 4
    @Test
    fun treats_favouriteGivesSouvenirAndLine_otherwiseGentle_capped() = runBlocking<Unit> {
        val l = life()
        fixture.epochMillis = monday + 9 * hour
        val wk = l.isoWeek(LocalDate(2026, 11, 30))
        for ((k, m) in AsaHomeLifeRoundH.MENU) {
            assertTrue(m.size in 2..3, "$k offers 2-3 treats")
            assertTrue(AsaHomeLifeRoundH.favorite(k, wk) in m)
            // round L P2 5: the album hint is its own text (no clue in it), the riddle is said in the room
            assertTrue(AsaHomeLifeRoundH.hint(k, wk).isNotEmpty() && AsaHomeLifeRoundH.hint(k, wk) != AsaHomeLifeRoundH.riddle(k, wk), "round L: hint and clue are distinct")
        }
        // the favourite changes over the weeks
        assertTrue((1..8).map { AsaHomeLifeRoundH.favorite("cat", "2026-W$it") }.toSet().size >= 2)
        l.localSet("u", "guests", "puppy", "")   // round I T5: the guest is here today
        val today = "2026-11-30"   // review round J G4: the favourite re-rolls daily
        val fav = AsaHomeLifeRoundH.favorite("puppy", today)!!
        val wrong = AsaHomeLifeRoundH.MENU["puppy"]!!.first { it != fav }
        val w = l.localSet("u", "treat", "puppy", wrong)
        assertTrue(w.accepted); assertEquals("treat_retry", w.kind, "round M P2 7: a wrong first treat gets a second try"); assertNull(w.souvenir)
        assertEquals(AsaHomeLifeRoundH.wrongLine("puppy", today), w.line)
        val r = l.localSet("u", "treat", "puppy", fav)
        assertEquals("treat_fav", r.kind)
        assertEquals(AsaHomeLifeRoundH.FAV_LINES["puppy"], r.line)
        assertNotNull(r.souvenir, "the right treat brings a souvenir")
        assertFalse(l.localSet("u", "treat", "puppy", "pizza").accepted)
        l.localSet("u", "treat", "puppy", fav)
        assertEquals(0, l.snapshot("u")["favLeftToday"]!!.jsonPrimitive.int, "two right treats a day count")
        val snap = l.snapshot("u")
        val tr = snap["treats"]!!.jsonArray.map { it.jsonObject }.first { it["kind"]!!.jsonPrimitive.content == "puppy" }
        assertTrue(tr["options"]!!.jsonArray.size in 2..3)
        assertTrue(tr["hint"]!!.jsonPrimitive.content.contains("cún con") && tr["clue"]!!.jsonPrimitive.content.isNotEmpty(), "round I: a riddle, not the answer")
    }

    @Test
    fun weeklyGoal_escalates_andCountsOnlySeenVisits() = runBlocking<Unit> {
        assertEquals(8, AsaHomeLifeRoundH.WEEKLY_GOALS.size)
        assertTrue(AsaHomeLifeRoundH.WEEKLY_GOALS.zipWithNext().count { (a, b) -> a.metric == b.metric && b.need < a.need } == 0)
        val l = life()
        // offline (away) visits are not seen: the engine reports live arrivals with LOCAL_SET guests
        fixture.epochMillis = monday + 9 * hour
        l.arrive("u", emptySet(), caps = emptySet())
        assertEquals(0, l.snapshot("u")["weekly"]!!.jsonObject["have"]!!.jsonPrimitive.int)
        l.localSet("u", "guests", "cat", "")
        l.localSet("u", "guests", "puppy", "")
        val w0 = l.snapshot("u")["weekly"]!!.jsonObject
        assertEquals("wk_kinds_2", w0["id"]!!.jsonPrimitive.content)
        assertEquals(2, w0["have"]!!.jsonPrimitive.int)
        fixture.epochMillis = monday + 5 * day + 10 * hour   // Saturday: the gift
        l.arrive("u", emptySet())
        assertTrue(l.snapshot("u")["weekly"]!!.jsonObject["gift"]!!.jsonPrimitive.boolean)
        // next week the goal is the next, harder one
        fixture.epochMillis = monday + 7 * day + 10 * hour
        l.arrive("u", emptySet())
        val w1 = l.snapshot("u")["weekly"]!!.jsonObject
        assertEquals("wk_kinds_3", w1["id"]!!.jsonPrimitive.content)
        assertEquals(1, w1["level"]!!.jsonPrimitive.int)
        assertTrue(AsaHomeLifeRoundH.weeklyCoins(1) > AsaHomeLifeRoundH.weeklyCoins(0))
        assertEquals(AsaHomeLifeRoundH.WEEKLY_GOALS[4], AsaHomeLifeRoundH.weeklyGoal(8), "after eight the top four repeat")
        assertFalse(AsaHomeLifeContent.GOALS.any { it.id == "guests_all" })
    }

    // ---------------------------------------------------------------- GAME 5
    @Test
    fun guests_momentsUnlock_sitOpensATalk_playGreets() = runBlocking<Unit> {
        assertEquals(1, AsaHomeLifeRoundH.momentsUnlocked(0))
        assertEquals(2, AsaHomeLifeRoundH.momentsUnlocked(3))
        assertEquals(3, AsaHomeLifeRoundH.momentsUnlocked(10))
        assertEquals(4, AsaHomeLifeRoundH.momentsUnlocked(25))
        val l = life()
        fixture.epochMillis = monday + 9 * hour
        val p0 = l.snapshot("u")["carePoints"]!!.jsonPrimitive.int
        l.localSet("u", "guests", "cat", "")
        l.localSet("u", "guests", "puppy", "")
        val r = l.localSet("u", "guestSit", "cat", "")
        assertEquals("guest_sit", r.kind)
        assertEquals(AsaHomeLifeRoundH.SIT_LINES["cat"], r.line)
        assertEquals(p0 + 1, l.snapshot("u")["carePoints"]!!.jsonPrimitive.int, "sitting with a guest adds bond")
        val talks = l.snapshot("u")["talks"]!!.jsonArray.map { it.jsonObject["id"]!!.jsonPrimitive.content }
        assertEquals("tg_cat", talks.first(), "the guest's talk opens: $talks")
        assertEquals(AsaHomeLifeRoundH.GUEST_TALKS["cat"]!!.replies[0].answer, l.care("u", "sit", choice = "tg_cat:0").talk, "the guest talk answers like any sit talk")
        val play = l.localSet("u", "guestPlay", "puppy", "great")
        assertEquals("guest_play_great", play.kind, "round I: a great play has its own line once a day")
    }

    // ---------------------------------------------------------------- GAME 6
    @Test
    fun stories_fullChapters_branchesChangeTheEnding_teapotFoundWhereGuessed() = runBlocking<Unit> {
        val sentence = Regex("[.!?…]\"?(\\s|$)")
        for (st in AsaHomeLifeContent.STORIES) {
            for ((i, ch) in st.chapters.withIndex()) {
                val n = sentence.findAll(ch.text).count()
                assertTrue(n in 3..5, "${st.id} ch${i + 1} has $n sentences: ${ch.text}")
            }
            val c = AsaHomeLifeRoundF.CHOICES[st.id]!!
            val br = AsaHomeLifeRoundH.BRANCH[st.id]
            assertNotNull(br, "${st.id} has a branch")
            assertTrue(br.keys.all { it >= c.at }, "a branch only after the pick")
            for ((_, texts) in br) {
                assertEquals(2, texts.size); assertNotEquals(texts[0], texts[1])
                for (t in texts) assertTrue(sentence.findAll(t).count() in 3..5, t)
            }
        }
        val window = AsaHomeLifeRoundH.branchText("teapot", 5, 0)!!
        val kitchen = AsaHomeLifeRoundH.branchText("teapot", 5, 1)!!
        assertTrue("cửa sổ" in window && "bếp" !in window.substringBefore("Asa gỡ"), window)
        assertTrue("trà nhài" in kitchen, kitchen)
        assertTrue("bếp" in AsaHomeLifeRoundH.branchText("teapot", 4, 1)!!)
        assertNull(AsaHomeLifeRoundH.branchText("teapot", 5, -1), "no pick, the plain chapter")
        // the snapshot carries the branch
        val l = life()
        fixture.epochMillis = monday + 9 * hour
        assertEquals("teapot", l.snapshot("u")["quest"]!!.jsonObject["story"]!!.jsonPrimitive.content)
        l.localSet("u", "storyChoice", "teapot", "1")
        repeat(7) { i -> fixture.epochMillis = monday + (i / 2) * day + (9 + i) * hour; l.event("u", "talk"); l.event("u", "water"); assertTrue(l.readChapter("u").accepted, "chapter ${i + 1}: ${l.snapshot("u")["quest"]}") }
        val fin = l.snapshot("u")["quest"]!!.jsonObject["finished"]!!.jsonArray.map { it.jsonObject }.first { it["id"]!!.jsonPrimitive.content == "teapot" }
        assertEquals(kitchen, fin["chapters"]!!.jsonArray[5].jsonObject["text"]!!.jsonPrimitive.content.substring(0, kitchen.length))
    }

    @Test
    fun recap_onTheWeekend_andMonday() = runBlocking<Unit> {
        val l = life()
        fixture.epochMillis = monday + day + 9 * hour
        assertNull(l.snapshot("u")["recap"], "no recap mid-week")
        l.localSet("u", "guests", "cat", "")
        l.care("u", "tea")
        fixture.epochMillis = monday + 5 * day + 9 * hour
        val rc = l.snapshot("u")["recap"]!!.jsonObject
        assertEquals(1, rc["care"]!!.jsonPrimitive.int)
        assertEquals("cat", rc["kinds"]!!.jsonArray[0].jsonPrimitive.content)
        assertTrue(rc["line"]!!.jsonPrimitive.content.isNotEmpty())
        fixture.epochMillis = monday + 7 * day + 9 * hour
        assertEquals(rc["week"], l.snapshot("u")["recap"]!!.jsonObject["week"], "Monday shows last week")
    }
}
