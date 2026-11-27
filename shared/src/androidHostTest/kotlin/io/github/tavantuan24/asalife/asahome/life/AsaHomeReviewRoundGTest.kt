package io.github.tavantuan24.asalife.asahome.life

import io.github.tavantuan24.asalife.data.local.FileDatabaseFixture
import java.io.File
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.runBlocking
import kotlinx.datetime.LocalDate
import kotlinx.serialization.json.Json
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

/** Review round G (game 7.0): tastes off the lures, the new three at par, choices, seasons, weekly goal. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], manifest = Config.NONE)
class AsaHomeReviewRoundGTest {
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

    private val catalogIds: Set<String> by lazy {
        val f = listOf(File("../asahome/assets/manifest.json"), File("asahome/assets/manifest.json")).first { it.isFile }
        Json.parseToJsonElement(f.readText()).jsonObject["furniture"]!!.jsonArray.map { it.jsonObject["id"]!!.jsonPrimitive.content }.toSet()
    }

    // ---------------------------------------------------------------- GAME 1

    @Test
    fun tastes_neverOverlapALure_andEachMatchesARealItem() {
        val lurePrefixes = AsaHomeLifeExtras.GUESTS.flatMap { g -> g.needs.orEmpty().flatMap { it.prefixes } }
        assertTrue(lurePrefixes.isNotEmpty())
        for (t in AsaHomeLifeRoundF.TASTES) {
            for (p in t.prefixes) {
                for (l in lurePrefixes) assertFalse(p.startsWith(l) || l.startsWith(p), "taste ${t.id} ($p) overlaps lure $l")
                val items = catalogIds.filter { it.startsWith(p) }
                assertTrue(items.isNotEmpty(), "taste ${t.id} ($p) matches a real catalog item")
                // no item that meets the taste is also a lure item: a taste is never a subset of the lure
                for (id in items) assertFalse(lurePrefixes.any { id.startsWith(it) }, "$id meets ${t.id} and a lure")
            }
        }
        assertNull(AsaHomeLifeRoundF.TASTES.firstOrNull { it.id == "cat_box" }, "cat_box (no matching item) is gone")
        for (k in AsaHomeLifeRoundG.SIX_KINDS) assertEquals(3, AsaHomeLifeRoundF.TASTES.count { it.kind == k }, "3 tastes for $k")
    }

    @Test
    fun tasteMet_leavesAWeeklyGift_andDoublesTheStay() = runBlocking<Unit> {
        val l = life()
        fixture.epochMillis = monday + 9 * hour
        val week = l.isoWeek(LocalDate(2026, 11, 30))
        val taste = AsaHomeLifeRoundF.tasteFor("cat", week)!!
        val item = catalogIds.first { id -> taste.prefixes.any { id.startsWith(it) } }
        l.arrive("u", setOf("cat"), caps = emptySet(), placed = listOf(item, "rug_round_pink", "sofa_pink"))
        val snap = l.snapshot("u")
        val m = AsaHomeLifeRoundG.tasteGiftMilestone(week)
        val gift = snap["gifts"]!!.jsonArray.map { it.jsonObject }.firstOrNull { it["milestone"]!!.jsonPrimitive.int == m }
        assertNotNull(gift, "a met taste leaves a small gift ($snap)")
        assertEquals("cat", gift["kind"]!!.jsonPrimitive.content)
        val t = snap["guestTastes"]!!.jsonArray.map { it.jsonObject }.first { it["kind"]!!.jsonPrimitive.content == "cat" }
        assertTrue(t["met"]!!.jsonPrimitive.boolean)
        assertEquals(2.0, t["stayMult"]!!.jsonPrimitive.content.toDouble())
        // only once per species per week
        fixture.epochMillis += day
        l.arrive("u", setOf("cat"), caps = emptySet(), placed = listOf(item))
        assertEquals(1, l.snapshot("u")["gifts"]!!.jsonArray.count { it.jsonObject["milestone"]!!.jsonPrimitive.int == m })
        val opened = l.openGift("u", "cat", m)
        assertEquals(AsaHomeLifeRoundG.TASTE_GIFT_COINS, opened.coins)
    }

    // ---------------------------------------------------------------- GAME 2

    @Test
    fun newGuests_atPar_storiesKeepsakesSouvenirsGoal() = runBlocking<Unit> {
        for (k in listOf("puppy", "hamster", "squirrel")) {
            for (n in AsaHomeLifeExtras.GUEST_MILESTONES) assertEquals(3, AsaHomeLifeRoundE.milestoneStory(k, n).size, "$k|$n story")
            assertEquals(2, AsaHomeLifeExtras.guest(k)!!.souvenirs.size, "$k souvenirs")
            val ks = listOf(AsaHomeLifeExtras.guest(k)!!.keepsake, AsaHomeLifeRoundG.SECOND_KEEPSAKE[k]!!)
            assertTrue(ks.all { id -> AsaHomeLifeContent.KEEPSAKES.any { it.id == id } }, "2 keepsakes for $k")
        }
        assertFalse(AsaHomeLifeContent.GOALS.any { it.id == "guests_all" }, "round H: the old 3-guest goal is retired")
        assertEquals("Gặp đủ 6 bạn nhỏ", AsaHomeLifeContent.GOALS.first { it.id == "guests_6" }.name)
        // the 10th puppy visit gives the bandana
        val l = life()
        for (i in 0 until 10) {
            fixture.epochMillis = monday + i * day + 9 * hour
            l.arrive("u", setOf("puppy"), caps = emptySet())
        }
        val snap = l.snapshot("u")
        val ks = snap["keepsakes"]!!.jsonArray.map { it.jsonObject }.associateBy { it["id"]!!.jsonPrimitive.content }
        assertNotNull(ks["puppy_bandana"]!!["date"], "second keepsake after 10 visits ($snap)")
    }

    // ---------------------------------------------------------------- GAME 3

    @Test
    fun perfect_guaranteesOneRareLineADay() = runBlocking<Unit> {
        val l = life()
        fixture.epochMillis = monday + 9 * hour
        val r = l.care("u", "tea", quality = "perfect")
        assertTrue(r.moment == "special" || r.moment == "secret", "a perfect pour always brings something rare (${r.moment})")
        fixture.epochMillis += day
        val r2 = l.care("u", "tea", quality = "perfect")
        assertTrue(r2.moment == "special" || r2.moment == "secret", "again the next day (${r2.moment})")
    }

    // ---------------------------------------------------------------- GAME 4

    @Test
    fun choices_secondChoice_variant_andRecalledNextWeek() = runBlocking<Unit> {
        assertEquals(3, AsaHomeLifeRoundG.CHOICES2.size)
        for ((id, c) in AsaHomeLifeRoundG.CHOICES2) {
            assertEquals(5, c.at); assertNotNull(AsaHomeLifeContent.STORIES.firstOrNull { it.id == id })
            assertTrue(c.echo.keys.all { it >= c.at }, "echo only after the pick")
        }
        for (st in AsaHomeLifeContent.STORIES) assertEquals(2, AsaHomeLifeRoundG.VARIANT_NAMES[st.keepsake]?.size, "variants for ${st.keepsake}")
        val l = life()
        fixture.epochMillis = monday + 9 * hour
        val sid = l.snapshot("u")["quest"]!!.jsonObject["story"]!!.jsonPrimitive.content
        assertTrue(l.localSet("u", "storyChoice", sid, "1").accepted)
        val q = l.snapshot("u")
        val k = AsaHomeLifeContent.STORIES.first { it.id == sid }.keepsake
        val ks = q["keepsakes"]!!.jsonArray.map { it.jsonObject }.first { it["id"]!!.jsonPrimitive.content == k }
        assertEquals(1, ks["variant"]!!.jsonPrimitive.int, "the shelf knows the pick")
        if (sid in AsaHomeLifeRoundG.CHOICES2) {
            assertNotNull(q["quest"]!!.jsonObject["choice2"])
            assertTrue(l.localSet("u", "storyChoice", "$sid#2", "0").accepted)
        }
        assertFalse(l.localSet("u", "storyChoice", "cake#2", "0").accepted, "no second choice for cake")
        // recalled 2..10 days after finishing
        val story = AsaHomeLifeContent.STORIES.first { it.id == "teapot" }
        val s = LifeState(storyChoice = mapOf("teapot" to 1), storyFinished = mapOf("teapot" to "2026-12-01"))
        val ids = (0 until 40).mapNotNull { i -> l.callbackFor("u$i", s, LocalDate(2026, 12, 6)) }
        val hit = ids.firstOrNull { it.first == AsaHomeLifeRoundG.STORY_CALLBACK.id }
        assertNotNull(hit, "the pick is recalled ($ids)")
        assertTrue(hit.second.contains(AsaHomeLifeRoundF.CHOICES["teapot"]!!.options[1]) && hit.second.contains(story.name), hit.second)
        assertTrue((0 until 40).mapNotNull { i -> l.callbackFor("u$i", s, LocalDate(2026, 12, 20))?.first }.none { it == AsaHomeLifeRoundG.STORY_CALLBACK.id }, "not after 10 days")
    }

    // ---------------------------------------------------------------- GAME 5

    @Test
    fun seasons_newYearMidAutumn_priority_andEventPages() = runBlocking<Unit> {
        assertEquals("newyear", AsaHomeLifeRoundF.eventOn(LocalDate(2026, 12, 31))?.id)
        assertEquals("newyear", AsaHomeLifeRoundF.eventOn(LocalDate(2027, 1, 2))?.id)
        assertNull(AsaHomeLifeRoundF.eventOn(LocalDate(2027, 1, 3)))
        assertEquals("xmas", AsaHomeLifeRoundF.eventOn(LocalDate(2026, 12, 30))?.id)
        assertEquals("midautumn", AsaHomeLifeRoundF.eventOn(LocalDate(2027, 9, 15))?.id, "Mid-Autumn wins over the rainy season")
        val spell = generateSequence(LocalDate(2027, 9, 17)) { LocalDate.fromEpochDays(it.toEpochDays() + 1) }.take(14).first { AsaHomeLifeRoundH.spellDay(it) >= 0 }
        assertEquals("rain", AsaHomeLifeRoundF.eventOn(spell)?.id, "a rainy spell after Mid-Autumn")
        for (ev in AsaHomeLifeRoundF.ALL_EVENTS) {
            assertTrue(ev.lines.size >= 8); assertEquals(ev.lines.size, ev.linesEn.size)
            assertTrue(AsaHomeLifeContent.KEEPSAKES.any { it.id == ev.keepsake.id })
            assertNotNull(AsaHomeLifeRoundG.EVENT_PAGES[ev.id], "a season page for ${ev.id}")
        }
        val pages = AsaHomeLifeRoundG.PAGES.size + AsaHomeLifeRoundG.EVENT_PAGES.size
        assertTrue(pages >= 10, "10+ new diary pages ($pages)")
        val l = life()
        fixture.epochMillis = msOf(LocalDate(2026, 12, 31)) + 9 * hour
        l.arrive("u", emptySet())
        val snap = l.snapshot("u")
        assertEquals("newyear", snap["event"]!!.jsonObject["id"]!!.jsonPrimitive.content)
        assertTrue(snap.toString().contains("p_ev_newyear"), "the season page is unlocked")
        assertNotNull(AsaHomeLife.pageOf("p_ev_newyear"))
        assertNotNull(AsaHomeLife.pageOf("p_g_cups"))
    }

    @Test
    fun xmas_dailyOrnamentChain_threeChapters_star() = runBlocking<Unit> {
        // review round H: an ornament is a tap on the tree (LOCAL_SET xmas/hang), once a day
        val l = life()
        for (i in 0 until 8) {
            fixture.epochMillis = msOf(LocalDate(2026, 12, 15)) + i * day + 10 * hour
            l.arrive("u", emptySet())
            val before = l.snapshot("u")["xmas"]!!.jsonObject
            assertEquals(minOf(i, 7), before["ornaments"]!!.jsonPrimitive.int, "arriving hangs nothing")
            val r = l.localSet("u", "xmas", "hang", "")
            if (i < 7) {
                assertTrue(r.accepted); assertEquals("xmas_hang", r.kind); assertEquals(i + 1, r.chapter)
                assertFalse(l.localSet("u", "xmas", "hang", "").accepted, "once a day")
            } else assertFalse(r.accepted, "capped at 7")
            if (i == 0) assertEquals(1, l.snapshot("u")["xmas"]!!.jsonObject["chapters"]!!.jsonArray.size)
        }
        val x = l.snapshot("u")["xmas"]!!.jsonObject
        assertEquals(7, x["ornaments"]!!.jsonPrimitive.int, "capped at 7")
        assertTrue(x["starReady"]!!.jsonPrimitive.boolean)
        assertFalse(x["starPlaced"]!!.jsonPrimitive.boolean)
        assertEquals(2, x["chapters"]!!.jsonArray.size, "chapter 7 waits for the star")
        val r = l.localSet("u", "flags", x["starFlag"]!!.jsonPrimitive.content, "true")
        assertTrue(r.accepted)
        assertEquals("xmas_star", r.kind)
        assertTrue(r.coins in 30L..50L, "30-50 xu (${r.coins})")
        assertEquals(AsaHomeLifeRoundH.STAR_CHAPTER.text, r.story[1])
        assertTrue("ev_xmas_star" in r.justKeepsakes, "the star keepsake comes with the star")
        val after = l.snapshot("u")["xmas"]!!.jsonObject
        assertTrue(after["starPlaced"]!!.jsonPrimitive.boolean)
        assertEquals(3, after["chapters"]!!.jsonArray.size)
        assertEquals(0L, l.localSet("u", "flags", x["starFlag"]!!.jsonPrimitive.content, "true").coins, "pays once")
    }

    @Test
    fun weeklyGoal_threeSpecies_giftOnTheWeekend() = runBlocking<Unit> {
        val l = life()
        fixture.epochMillis = monday + 9 * hour; l.arrive("u", setOf("cat"), caps = emptySet())
        fixture.epochMillis = monday + day + 9 * hour; l.arrive("u", setOf("puppy"), caps = emptySet())
        fixture.epochMillis = monday + 2 * day + 21 * hour; l.arrive("u", setOf("hamster"), caps = emptySet())
        val wk = l.isoWeek(LocalDate(2026, 11, 30))
        val m = AsaHomeLifeRoundG.weeklyGiftMilestone(wk)
        val mid = l.snapshot("u")
        val wkObj = mid["weekly"]!!.jsonObject
        assertTrue(wkObj["have"]!!.jsonPrimitive.int >= wkObj["need"]!!.jsonPrimitive.int, wkObj.toString())
        assertTrue(mid["gifts"]!!.jsonArray.none { it.jsonObject["milestone"]!!.jsonPrimitive.int == m }, "waits for the weekend")
        fixture.epochMillis = monday + 5 * day + 10 * hour   // Saturday
        l.arrive("u", emptySet())
        val sat = l.snapshot("u")
        assertTrue(sat["gifts"]!!.jsonArray.any { it.jsonObject["kind"]!!.jsonPrimitive.content == "weekly" && it.jsonObject["milestone"]!!.jsonPrimitive.int == m }, sat["gifts"].toString())
        assertEquals(AsaHomeLifeRoundH.weeklyCoins(0), l.openGift("u", "weekly", m).coins)
    }
}
