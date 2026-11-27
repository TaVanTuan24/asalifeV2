package io.github.tavantuan24.asalife.asahome.life

import io.github.tavantuan24.asalife.data.local.FileDatabaseFixture
import kotlin.test.assertEquals
import kotlin.test.assertFalse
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

/** Review round F (game 6.7 + decisions t286u): memory, less checklist, stories, guests, seasonal events. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], manifest = Config.NONE)
class AsaHomeReviewRoundFTest {
    private val fixture = FileDatabaseFixture()
    private val hour = 3_600_000L
    private val day = 86_400_000L
    private val monday = 1_795_996_800_000L // Monday 2026-11-30 00:00 UTC

    @After
    fun tearDown() = fixture.close()

    private val paid = mutableMapOf<String, Long>()
    private fun life() =
        AsaHomeLife(InMemoryAsaHomeLifeStore(), fixture.time, grant = { _, key, amount, _ -> if (key in paid) false else { paid[key] = amount; true } }, granted = { it in paid })

    // ---------------------------------------------------------------- memory

    @Test
    fun prefs_recordedFromSitAndRead_andTeaRemembers() = runBlocking<Unit> {
        val l = life()
        fixture.epochMillis = monday + 9 * hour
        assertTrue(l.care("u", "sit", choice = "t_tea:1").accepted)
        assertTrue(l.care("u", "read", choice = AsaHomeLifeExtras.BOOKS[1]).accepted)
        val prefs = l.snapshot("u")["prefs"]!!.jsonObject
        assertEquals(1, prefs["t_tea"]!!.jsonPrimitive.int)
        assertEquals(1, prefs[AsaHomeLifeRoundF.PREF_BOOK]!!.jsonPrimitive.int)
        val tea = l.care("u", "tea")
        assertTrue(tea.accepted)
        assertEquals(AsaHomeLifeRoundF.TEA_PREF_LINE[1], tea.talk, "the tea care remembers iced tea")
        // a bad reply index records nothing
        fixture.epochMillis += 3 * hour
        l.care("u", "sit", choice = "t_rain:9")
        assertNull(l.snapshot("u")["prefs"]!!.jsonObject["t_rain"])
    }

    @Test
    fun prefCallbacks_fifteenAndGated_outrankNothingWhenUnknown() {
        val l = life()
        assertTrue(AsaHomeLifeRoundF.PREF_CALLBACKS.size in 10..15)
        assertTrue(AsaHomeLifeRoundF.PREF_CALLBACKS.all { c -> c.needs.all { it.startsWith("pref:") } })
        val d = LocalDate(2026, 12, 1)
        val withPref = LifeState(prefs = mapOf("t_tea" to 0))
        val ids = (0 until 30).mapNotNull { i -> l.callbackFor("u$i", withPref, d)?.first }.toSet()
        assertTrue("cbp_tea_hot" in ids, "a remembered pref can be called back ($ids)")
        assertFalse("cbp_tea_ice" in ids)
    }

    @Test
    fun itemCallback_onlyWhenPlacedAndRecent_dailyNeedsAStreak() {
        val l = life()
        val d = LocalDate(2026, 12, 10)
        val bought = LifeState(lastPurchase = "lamp_a|Đèn bàn|2026-12-05")
        fun ids(s: LifeState, placed: List<String>?) = (0 until 40).mapNotNull { i -> l.callbackFor("u$i", s, d, placed)?.first }.toSet()
        val itemIds = AsaHomeLifeRoundE.CALLBACKS.filter { "item" in it.needs }.map { it.id }.toSet()
        assertTrue(itemIds.isNotEmpty())
        assertTrue(ids(bought, listOf("lamp_a")).any { it in itemIds }, "placed + 5 days: {item} allowed")
        assertTrue(ids(bought, emptyList()).none { it in itemIds }, "not placed: no {item}")
        assertTrue(ids(bought, null).none { it in itemIds }, "unknown room: no {item}")
        val old = LifeState(lastPurchase = "lamp_a|Đèn bàn|2026-11-20")
        assertTrue(ids(old, listOf("lamp_a")).none { it in itemIds }, "bought 20 days ago: no {item}")
        val daily = AsaHomeLifeRoundE.CALLBACKS.first { it.id == "cb_daily_2" }
        assertTrue("streak_3" in daily.needs)
        assertTrue(ids(LifeState(daysAway = 1, streak = 1), null).none { it == "cb_daily_2" })
    }

    @Test
    fun streak_countsDaysInARow_resetsOnAGap() = runBlocking<Unit> {
        val l = life()
        for (i in 0 until 3) { fixture.epochMillis = monday + i * day + 9 * hour; l.arrive("u", emptySet()) }
        assertEquals(3, l.snapshot("u")["streak"]!!.jsonPrimitive.int)
        fixture.epochMillis = monday + 5 * day + 9 * hour
        l.arrive("u", emptySet())
        assertEquals(1, l.snapshot("u")["streak"]!!.jsonPrimitive.int)
    }

    @Test
    fun talks_aboutSixty_followUpsAfterTheirAnswer() = runBlocking<Unit> {
        val all = AsaHomeLifeRoundF.ALL_TALKS
        assertTrue(all.size in 55..65, "~60 exchanges (${all.size})")
        assertEquals(all.size, all.map { it.id }.toSet().size)
        assertTrue(AsaHomeLifeRoundF.TALKS_F.count { it.after.isNotEmpty() } >= 8)
        val l = life()
        fixture.epochMillis = monday + 9 * hour
        val before = l.talksFor("u", LifeState(), LocalDate(2026, 12, 1)).map { it.id }
        assertTrue(before.none { it.startsWith("f_") }, "no follow-up before its question")
        val after = l.talksFor("u", LifeState(prefs = mapOf("t_tea" to 0)), LocalDate(2026, 12, 1)).map { it.id }
        assertEquals("f_tea_hot", after.first(), "the follow-up comes first once the answer is known")
        assertTrue(AsaHomeLifeRoundF.talkById("f_tea_hot") != null)
    }

    // ---------------------------------------------------------------- less checklist

    @Test
    fun tasks_noticeReplacesVisit_guestTaskOnlyWithAGuest() = runBlocking<Unit> {
        val l = life()
        val caps = AsaHomeLifeExtras.capabilities(listOf("plant_potted", "teapot_a", "bookshelf_low", "rug_round", "window_small_mint"))
        for (i in 0 until 20) {
            val d = LocalDate(2026, 12, 1 + i)
            val none = l.tasksFor("u", d, caps, guestNow = false).map { it.id }
            assertEquals("notice", none.first())
            assertFalse("visit" in none)
            assertFalse("guest" in none, "no pet task without a guest")
        }
        assertEquals("notice", AsaHomeLifeExtras.actionFor("notice"))
        fixture.epochMillis = monday + 9 * hour
        l.arrive("u", emptySet(), caps = caps)
        assertFalse(l.snapshot("u")["tasks"]!!.jsonArray.any { it.jsonObject["id"]!!.jsonPrimitive.content == "guest" })
        val r = l.event("u", "notice")
        assertTrue(r.justTasks.contains("notice"), "noticing a trace / Asa's note completes the task")
    }

    // ---------------------------------------------------------------- stories

    @Test
    fun stories_fuller_choiceOnce_twoBeats() = runBlocking<Unit> {
        assertFalse(AsaHomeLifeRoundE.STORY_WAITS_FOR_MONDAY)
        for (st in AsaHomeLifeContent.STORIES) {
            st.chapters.forEachIndexed { i, ch ->
                val t = AsaHomeLifeRoundF.chapterText(st.id, i, ch.text, 0)
                val n = t.split(Regex("[.!?…]+")).count { it.isNotBlank() }
                assertTrue(n in 3..5, "${st.id} ch$i has $n sentences: $t")
            }
            assertEquals(2, AsaHomeLifeRoundF.BEATS[st.id]!!.size, "two in-room beats for ${st.id}")
            assertNotNull(AsaHomeLifeRoundF.CHOICES[st.id], "one remembered choice for ${st.id}")
        }
        val l = life()
        fixture.epochMillis = monday + 9 * hour
        val sid = l.snapshot("u")["quest"]!!.jsonObject["story"]!!.jsonPrimitive.content
        assertTrue(l.localSet("u", "storyChoice", sid, "1").accepted)
        l.localSet("u", "storyChoice", sid, "0")   // set once: the first pick stays
        val q = l.snapshot("u")["quest"]!!.jsonObject
        assertEquals(1, q["choice"]!!.jsonObject["picked"]!!.jsonPrimitive.int)
        assertEquals(2, q["beats"]!!.jsonArray.size)
        assertFalse(l.localSet("u", "storyChoice", sid, "7").accepted)
    }

    // ---------------------------------------------------------------- guests

    @Test
    fun guests_lruDrawFavoursLeastRecentlySeen_puppyHamsterShipped() {
        val kinds = listOf("bird", "cat", "rabbit")
        val today = LocalDate(2026, 12, 10)
        val last = mapOf("cat" to "2026-12-09", "rabbit" to "2026-12-09", "bird" to "2026-11-01")
        val firsts = (0 until 200).map { AsaHomeLifeRoundF.lruOrder(kinds, last, today, it).first() }
        val birds = firsts.count { it == "bird" }
        assertTrue(birds > 100, "the long-unseen bird comes first most often ($birds/200)")
        assertTrue(firsts.toSet().size > 1, "but it is still a draw")
        assertEquals(AsaHomeLifeRoundF.lruOrder(kinds, last, today, 7), AsaHomeLifeRoundF.lruOrder(kinds, last, today, 7), "seeded")
        val g = AsaHomeLifeExtras.GUESTS.associateBy { it.kind }
        assertTrue(g["puppy"]!!.hasSprite && g["hamster"]!!.hasSprite)
        assertTrue(g["squirrel"]!!.hasSprite, "the squirrel (p8 v9) is approved and ships")
        assertEquals("squirrel_acorn", g["squirrel"]!!.keepsake)
        assertTrue(listOf("puppy_ball", "hamster_seed", "squirrel_acorn").all { id -> AsaHomeLifeContent.KEEPSAKES.any { it.id == id } })
        assertTrue(AsaHomeLifeRoundF.TASTES.count { it.kind == "squirrel" } >= 2, "the squirrel has weekly tastes")
    }

    @Test
    fun guestTastes_changeOverWeeks_andAreInTheSnapshot() = runBlocking<Unit> {
        for (k in listOf("cat", "rabbit", "bird", "puppy", "hamster", "squirrel")) {
            val weeks = (1..8).mapNotNull { AsaHomeLifeRoundF.tasteFor(k, "2026-W${40 + it}")?.id }.toSet()
            assertTrue(weeks.size >= 2, "$k's taste changes over time ($weeks)")
        }
        val l = life()
        fixture.epochMillis = monday + 9 * hour
        val tastes = l.snapshot("u")["guestTastes"]!!.jsonArray
        assertEquals(6, tastes.size, "one taste per shipped guest (squirrel too)")
        assertTrue(tastes.all { it.jsonObject["line"]!!.jsonPrimitive.content.isNotEmpty() })
    }

    // ---------------------------------------------------------------- seasonal events (t286u)

    @Test
    fun seasonalEvents_windowsFromData_keepsakeAndWish_rewardOnly() = runBlocking<Unit> {
        assertEquals("xmas", AsaHomeLifeRoundF.eventOn(LocalDate(2026, 12, 20))?.id)
        // review round H: the rainy season is weather-driven spells inside June-September
        val spell = generateSequence(LocalDate(2027, 6, 1)) { LocalDate.fromEpochDays(it.toEpochDays() + 1) }.take(30).first { AsaHomeLifeRoundH.spellDay(it) >= 0 }
        assertEquals("rain", AsaHomeLifeRoundF.eventOn(spell)?.id)
        assertEquals("rain", AsaHomeLifeExtras.weatherFor(spell.toString()), "a rainy-spell day is a rainy day")
        assertEquals("tet", AsaHomeLifeRoundF.eventOn(LocalDate(2027, 2, 6))?.id)
        assertNull(AsaHomeLifeRoundF.eventOn(LocalDate(2026, 11, 27)), "nothing on a plain day")
        for (ev in AsaHomeLifeRoundF.EVENTS) {
            assertTrue(ev.lines.size >= 8)
            assertEquals(ev.lines.size, ev.linesEn.size)
            assertTrue(AsaHomeLifeContent.KEEPSAKES.any { it.id == ev.keepsake.id })
        }
        assertTrue(AsaHomeLifeRoundF.EVENTS.first { it.id == "rain" }.lines.size >= 20, "rainy spells have 20+ lines")
        val l = life()
        fixture.epochMillis = 1_797_292_800_000L + 9 * hour   // 2026-12-15, the window's day 1
        assertTrue(l.arrive("u", emptySet()).accepted)
        val snap = l.snapshot("u")
        val ev = snap["event"]!!.jsonObject
        assertEquals("xmas", ev["id"]!!.jsonPrimitive.content)
        assertEquals("w_ev_xmas", snap["wish"]!!.jsonObject["id"]!!.jsonPrimitive.content, "the event wish on day 1")
        assertFalse(snap.toString().contains("\"ev_xmas_star\",\"name\":\"Ngôi sao cây thông\",\"nameEn\":\"Tree-top star\",\"hint\":\"Ghé nhà Asa dịp Giáng sinh\",\"hintEn\":\"Visit Asa at Christmas\",\"date\""), "round H: no star keepsake for just visiting")
        val d18 = LocalDate(2026, 12, 18)
        val teaTask = l.tasksFor("u", d18).any { it.event == "care_tea" }
        assertEquals(if (teaTask) false else true, l.wishFor("u", d18).id == "w_ev_xmas", "every 3rd day, unless a task already asks for tea")
        assertTrue(l.wishFor("u", LocalDate(2026, 12, 20)).id != "w_ev_xmas", "a normal wish in between")
        // after the window: no event, nothing lost
        fixture.epochMillis += 20 * day
        l.arrive("u", emptySet())
        val after = l.snapshot("u")
        assertNull(after["event"])
    }

    @Test
    fun greeting_callbackSentInSnapshot() = runBlocking<Unit> {
        val l = life()
        fixture.epochMillis = monday + 9 * hour
        l.care("u", "sit", choice = "t_tea:0")
        fixture.epochMillis += day
        l.arrive("u", emptySet())
        assertNotNull(l.snapshot("u")["callback"], "a callback is ready for the greeting")
    }
}
