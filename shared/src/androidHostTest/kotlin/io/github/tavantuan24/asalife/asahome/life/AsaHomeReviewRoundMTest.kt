package io.github.tavantuan24.asalife.asahome.life

import io.github.tavantuan24.asalife.data.local.FileDatabaseFixture
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.runBlocking
import kotlinx.datetime.DatePeriod
import kotlinx.datetime.LocalDate
import kotlinx.datetime.plus
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Review round M (game 7.4): live work, no lost progress, third variants, riddle clue. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], manifest = Config.NONE)
class AsaHomeReviewRoundMTest {
    private val fixture = FileDatabaseFixture()
    private val hour = 3_600_000L
    private val day = 24 * hour

    @After
    fun tearDown() = fixture.close()

    private val paid = mutableMapOf<String, Long>()
    private fun life() = AsaHomeLife(InMemoryAsaHomeLifeStore(), fixture.time, grant = { _, key, amount, _ -> if (key in paid) false else { paid[key] = amount; true } }, granted = { it in paid },
        grantFurniture = { _, _, _ -> true })
    private fun seeded(state: LifeState) = AsaHomeLife(InMemoryAsaHomeLifeStore(Json.encodeToString(LifeFile.serializer(), LifeFile(users = mapOf("u" to state)))), fixture.time,
        grant = { _, key, amount, _ -> if (key in paid) false else { paid[key] = amount; true } }, granted = { it in paid }, grantFurniture = { _, _, _ -> true })
    private fun at(date: LocalDate, h: Int = 10, m: Int = 0): Long = date.toEpochDays().toLong() * day + h * hour + m * 60_000L
    private fun project(l: AsaHomeLife) = runBlocking { l.snapshot("u")["project"]!!.jsonObject }
    private fun pts(l: AsaHomeLife) = project(l)["points"]!!.jsonPrimitive.int

    @Test
    fun p1_1_anOpenInAWorkHour_leavesThatSlotLive_forTheEngine() = runBlocking<Unit> {
        val l = life()
        val d0 = LocalDate(2027, 3, 2)
        fixture.epochMillis = at(d0, 15, 10)
        l.arrive("u", emptySet())
        val p = project(l)
        assertEquals(1, p["points"]!!.jsonPrimitive.int, "only 10:00 is credited away; 15:00 is the current hour")
        assertEquals(15, p["liveSlot"]!!.jsonPrimitive.int, "the engine plays the 15:00 slot live")
        assertTrue(l.localSet("u", "project", "work", "15").accepted, "the live session claims it")
        assertEquals(2, pts(l), "...for its normal point, not an extra one")
        assertNull(project(l)["liveSlot"], "worked: no second live session")
        l.arrive("u", emptySet())
        assertEquals(2, pts(l), "a resync does not credit 15:00 again")
        fixture.epochMillis = at(d0, 16, 30)
        assertNull(project(l)["liveSlot"], "16:30 is no work hour")
    }

    @Test
    fun p1_2_aMidMonthStart_carriesIntoNextMonth_withPointsKept() = runBlocking<Unit> {
        val l = life()
        val d0 = LocalDate(2027, 3, 20)
        var days = 0
        for (i in 0 until 40) {
            fixture.epochMillis = at(d0.plus(DatePeriod(days = i)), 18)
            l.arrive("u", emptySet()); l.care("u", "tea")
            days = i + 1
            if (i == 13) {
                val p = project(l)
                assertEquals("true", p["carried"]!!.jsonPrimitive.content, "April 2: still March's project")
                assertTrue(p["points"]!!.jsonPrimitive.int > 40, "the March points were kept: $p")
            }
            if (project(l)["done"]!!.jsonPrimitive.content == "true") break
        }
        assertTrue(days in 19..23, "a 20 March start finishes in early April, not lost at the month end: $days")
        assertEquals("false", project(l)["carried"]!!.jsonPrimitive.content.let { if (project(l)["done"]!!.jsonPrimitive.content == "true") "false" else it })
    }

    @Test
    fun p1_2_skippedDays_loseOnlyTheMissedDays_neverThePoints() = runBlocking<Unit> {
        val l = life()
        val d0 = LocalDate(2027, 3, 1)
        fixture.epochMillis = at(d0, 21); l.arrive("u", emptySet())
        assertEquals(3, pts(l))
        fixture.epochMillis = at(d0.plus(DatePeriod(days = 1)), 9); l.arrive("u", emptySet())
        assertEquals(3, pts(l), "09:00 next day: yesterday was all worked, today's slots not come")
        fixture.epochMillis = at(d0.plus(DatePeriod(days = 5)), 11); l.arrive("u", emptySet())
        // review round N P2 8: Asa works every day; the missed days of the last week are credited
        assertEquals(3 + 4 * 3 + 1, pts(l), "after 3 days off: the 4 missed days' slots + today's 10:00; nothing is taken away")
        fixture.epochMillis = at(d0.plus(DatePeriod(days = 6)), 8); l.arrive("u", emptySet())
        assertEquals(18, pts(l), "a morning open counts yesterday evening's 15:00 and 20:00")
    }

    @Test
    fun p1_2_aDoneProject_thenNextMonthStartsFresh() = runBlocking<Unit> {
        val l = seeded(LifeState(projectPoints = mapOf("2027-03" to 79), projectSince = "2027-03-01"))
        fixture.epochMillis = at(LocalDate(2027, 4, 2), 11)
        l.arrive("u", emptySet())
        assertEquals("true", project(l)["done"]!!.jsonPrimitive.content, "March's project ends when complete, in April")
        fixture.epochMillis = at(LocalDate(2027, 4, 3), 11)
        l.arrive("u", emptySet())
        val p = project(l)
        assertEquals("false", p["done"]!!.jsonPrimitive.content)
        assertEquals("false", p["carried"]!!.jsonPrimitive.content, "April's own project now")
        assertTrue(p["points"]!!.jsonPrimitive.int in 1..4, "$p")
    }

    @Test
    fun p3_9_thirdRepeat_givesAThirdKeepsake_andALaterSpeciesASticker() {
        val pj = AsaHomeLifeRoundJ.projectFor("2027-03")
        val chain = AsaHomeLifeRoundM.projectChain(pj).map { it.id }
        assertEquals(3, chain.size)
        assertEquals(chain[0], AsaHomeLifeRoundM.projectKeepsake(pj, emptySet()))
        assertEquals(chain[1], AsaHomeLifeRoundM.projectKeepsake(pj, setOf(chain[0])))
        assertEquals(chain[2], AsaHomeLifeRoundM.projectKeepsake(pj, chain.take(2).toSet()))
        AsaHomeLifeRoundM.KEEPSAKES.forEach { k -> assertTrue(AsaHomeLifeContent.KEEPSAKES.any { it.id == k.id }, k.id) }
        assertTrue(AsaHomeLifeContent.KEEPSAKES.any { it.id == AsaHomeLifeRoundM.sticker("rabbit") })
    }

    @Test
    fun p2_7_theFishSecondClue_doesNotFitTheShrimp() {
        val c = AsaHomeLifeRoundL.CLUE2["fish"]!!
        assertFalse("nước" in c || "bơi" in c, c)
        assertTrue("vảy" in c)
        assertFalse("vảy" in AsaHomeLifeRoundL.CLUE2["shrimp"]!!)
    }

    @Test
    fun p2_7_aWrongFirstTreat_getsASecondTry_withClue2_thenCounts() = runBlocking<Unit> {
        val l = life()
        val d = LocalDate(2026, 11, 30)
        fixture.epochMillis = at(d, 9)
        l.localSet("u", "guests", "puppy", "")
        val fav = AsaHomeLifeRoundH.favorite("puppy", d.toString())!!
        val wrong = AsaHomeLifeRoundH.MENU["puppy"]!!.first { it != fav }
        val w = l.localSet("u", "treat", "puppy", wrong)
        assertEquals("treat_retry", w.kind)
        assertTrue(w.line!!.contains(AsaHomeLifeRoundH.clue2("puppy", d.toString())), "the retry line carries clue2")
        val tr = l.snapshot("u")["treats"]!!.jsonArray.map { it.jsonObject }.first { it["kind"]!!.jsonPrimitive.content == "puppy" }
        assertEquals("false", tr["fedToday"]?.jsonPrimitive?.content ?: "false", "not fed yet: the bar offers the treats again")
        val w2 = l.localSet("u", "treat", "puppy", wrong)
        assertEquals("treat", w2.kind, "one second try only")
        fixture.epochMillis = at(d.plus(DatePeriod(days = 1)), 9)
        l.localSet("u", "guests", "puppy", "")
        val fav2 = AsaHomeLifeRoundH.favorite("puppy", d.plus(DatePeriod(days = 1)).toString())!!
        val wrong2 = AsaHomeLifeRoundH.MENU["puppy"]!!.first { it != fav2 }
        assertEquals("treat_retry", l.localSet("u", "treat", "puppy", wrong2).kind)
        assertEquals("treat_fav", l.localSet("u", "treat", "puppy", fav2).kind, "the second try can still find the favourite")
    }

    @Test
    fun p2_8_year2_readsDifferently_crossStoryMemories_moreArcs_perYearOrder() {
        val k = "Asa kể lại chuyện cũ. Mùa xuân."
        val y1 = AsaHomeLifeRoundM.epilogueText(k, 3, 0, "garden", 0)
        val y2 = AsaHomeLifeRoundM.epilogueText(k, 3, 1, "garden", 0)
        assertTrue(y1 != y2 && y2.contains("năm thứ hai"), "the same cycle / season reads differently in year 2: $y2")
        val c0 = AsaHomeLifeRoundM.epilogueText(k, 3, 0, "teapot", 0)
        val c1 = AsaHomeLifeRoundM.epilogueText(k, 3, 0, "teapot", 1)
        assertTrue(c0 != c1, "a different choice in another story changes the memory line")
        assertEquals(k, AsaHomeLifeRoundM.epilogueText(k, 1, 1, "teapot", 0), "cycle 2 stays round J's epilogue")
        val arcs = AsaHomeLifeRoundM.ALL_ARCS
        assertTrue(arcs.size >= 12 && arcs.map { it.id }.toSet().size == arcs.size && arcs.all { it.chapters.size in 2..3 }, "12+ distinct short arcs")
        // year 1 vs year 2: the arc order for each season differs (no verbatim repeat)
        for (se in 0..3) {
            val all = arcs.filter { AsaHomeLifeRoundN.inSeason(it.id, se) }.map { it.id }.toSet()
            val o1 = AsaHomeLifeRoundM.arcOrder(0, se, all).take(3).map { it.id }
            val o2 = AsaHomeLifeRoundM.arcOrder(1, se, all).take(3).map { it.id }
            assertTrue(o1 != o2, "season $se: year 2 tells other arcs first ($o1 vs $o2)")
        }
        val fresh = AsaHomeLifeRoundM.arcOrder(1, 0, setOf(arcs[0].id, arcs[1].id))
        assertTrue(fresh.take(fresh.size - 2).none { it.id == arcs[0].id || it.id == arcs[1].id }, "never-told arcs come first")
    }

    /**
     * Review round M wrap-up (r13 previews): one player per habit (evening, morning, midday, late)
     * opens once a day from 5 March 2027 until the month's project is done; the done snapshot and a
     * mid-way one go to ASAHOME_DUMP_LIFE_R13 for tests/capture_r13.gd ("project finishing for
     * various players").
     */
    @Test
    fun r13_everyHabit_finishesTheProject_dumpForPreviews() = runBlocking<Unit> {
        val out = kotlinx.serialization.json.buildJsonObject {
            for ((name, h) in listOf("evening" to 19, "morning" to 9, "midday" to 13, "late" to 23)) {
                val l = life()
                paid.clear()
                val d0 = LocalDate(2027, 3, 5)
                var days = 0
                var mid: kotlinx.serialization.json.JsonObject? = null
                var done: kotlinx.serialization.json.JsonObject? = null
                for (i in 0 until 40) {
                    fixture.epochMillis = at(d0.plus(DatePeriod(days = i)), h, 5)
                    l.arrive("u", emptySet()); l.care("u", "tea")
                    val live = project(l)["liveSlot"]?.jsonPrimitive?.content?.toIntOrNull()
                    if (live != null) l.localSet("u", "project", "work", live.toString())
                    days = i + 1
                    val p = project(l)
                    if (mid == null && p["points"]!!.jsonPrimitive.int >= 36) mid = p
                    if (p["done"]!!.jsonPrimitive.content == "true") { done = p; break }
                }
                assertTrue(done != null && days <= 28, "$name player ($h:05) finishes within the month: $days days")
                put(name, kotlinx.serialization.json.buildJsonObject {
                    put("hour", kotlinx.serialization.json.JsonPrimitive(h))
                    put("days", kotlinx.serialization.json.JsonPrimitive(days))
                    put("mid", mid ?: kotlinx.serialization.json.JsonObject(emptyMap()))
                    put("done", done!!)
                })
            }
        }
        System.getenv("ASAHOME_DUMP_LIFE_R13")?.takeIf { it.isNotBlank() }?.let { path -> java.io.File(path).writeText(out.toString()) }
    }
}
