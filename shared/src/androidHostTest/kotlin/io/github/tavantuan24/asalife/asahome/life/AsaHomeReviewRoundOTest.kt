package io.github.tavantuan24.asalife.asahome.life

import io.github.tavantuan24.asalife.data.local.FileDatabaseFixture
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue
import kotlinx.coroutines.runBlocking
import kotlinx.datetime.DatePeriod
import kotlinx.datetime.LocalDate
import kotlinx.datetime.plus
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.boolean
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Review round O (game 7.8): evening players see live work and the side project, away-line variety, daily novelty. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], manifest = Config.NONE)
class AsaHomeReviewRoundOTest {
    private val fixture = FileDatabaseFixture()
    private val hour = 3_600_000L
    private val day = 24 * hour

    @After
    fun tearDown() = fixture.close()

    private val paid = mutableMapOf<String, Long>()
    private fun life() = AsaHomeLife(InMemoryAsaHomeLifeStore(), fixture.time, grant = { _, key, amount, _ -> if (key in paid) false else { paid[key] = amount; true } }, granted = { it in paid },
        grantFurniture = { _, _, _ -> true })
    private fun at(date: LocalDate, h: Int = 10, m: Int = 0): Long = date.toEpochDays().toLong() * day + h * hour + m * 60_000L
    private fun project(l: AsaHomeLife) = runBlocking { l.snapshot("u")["project"]!!.jsonObject }
    private fun done(p: JsonObject) = p["done"]!!.jsonPrimitive.boolean

    /** P1 2: an evening player (19:05) gets a live slot every day, before and after the finish (the side project). */
    @Test
    fun p1_2_eveningPlayer_seesLiveWork_andTheSideProject() = runBlocking<Unit> {
        val l = life()
        val d0 = LocalDate(2027, 3, 1)
        assertEquals(listOf(10, 15, 19), AsaHomeLifeRoundJ.WORK_HOURS, "the evening slot is 19:00")
        var liveDays = 0
        var sideLive = 0
        for (i in 0 until 34) {
            fixture.epochMillis = at(d0.plus(DatePeriod(days = i)), 19, 5)
            l.arrive("u", emptySet())
            val p = project(l)
            val live = p["liveSlot"]?.jsonPrimitive?.content?.toIntOrNull()
            if (live == 19) liveDays++
            if (done(p) && live == 19 && p["side"] != null) sideLive++
            if (live != null && !done(p)) l.localSet("u", "project", "work", "$live")
        }
        assertEquals(34, liveDays, "every 19:05 open has a live slot")
        assertTrue(sideLive >= 3, "after the finish, the evening slot plays the side project live ($sideLive days)")
    }

    /** P2 3: at least 4 away lines per project, picked by stage and date, each naming what changed. */
    @Test
    fun p2_3_awayLines_varyByStageAndDate_andNameTheChange() {
        val projects = AsaHomeLifeRoundJ.PROJECTS + AsaHomeLifeRoundK.CRANES
        for (pj in projects) {
            assertTrue(AsaHomeLifeRoundO.variants(pj.id) >= 4, "${pj.id}: 4+ frames")
            val seen = mutableSetOf<String>()
            for (st in 1..4) for (dd in 0 until 8) {
                val line = AsaHomeLifeRoundO.awayLine(pj.id, 2, st, LocalDate(2027, 3, 1).plus(DatePeriod(days = dd)))!!
                seen += line
                assertTrue(line.contains("2"), "the count is in it: $line")
            }
            assertTrue(seen.size >= 12, "${pj.id}: lines vary by stage and date (${seen.size})")
            val a = AsaHomeLifeRoundO.awayLine(pj.id, 1, 2, LocalDate(2027, 3, 1))!!
            val b = AsaHomeLifeRoundO.awayLine(pj.id, 1, 3, LocalDate(2027, 3, 1))!!
            assertNotEquals(a, b, "${pj.id}: another stage names another change")
            assertTrue(!AsaHomeLifeRoundO.awayLine(pj.id, 1, 2, LocalDate(2027, 3, 1), en = true)!!.contains(" 1 "), "${pj.id}: English singular")
        }
    }

    /** P2 5: the side project uses another prop and pose than the month's project. */
    @Test
    fun p2_5_sideProject_isAtAnotherPropAndPose() {
        for (pj in AsaHomeLifeRoundJ.PROJECTS + AsaHomeLifeRoundK.CRANES) for (m in 1..12) {
            val sd = AsaHomeLifeRoundO.sideFor("2027-%02d".format(m), pj)
            assertNotEquals(pj.prop, sd.prop, "${pj.id} ${m}: side ${sd.id} at another prop")
            assertNotEquals(pj.pose, sd.pose, "${pj.id} ${m}: side ${sd.id} in another pose")
        }
    }

    /** P3 10: the stars memory says which constellation the player picked. */
    @Test
    fun p3_10_starsMemory_namesThePick() {
        assertEquals("Asa nhớ chòm sao hình chú thỏ bạn chọn.", AsaHomeLifeRoundN.crossMemory("stars", 0))
        assertEquals("Asa nhớ chòm sao hình ấm trà bạn chọn.", AsaHomeLifeRoundN.crossMemory("stars", 1))
    }

    /** P2 4 + P2 6: a sub-stage every ~4 points, a "today" beat every day, a visit line; R15 days dump with guests and goals. */
    @Test
    fun p2_4_dailyNovelty_subStages_todayBeat_daysDump() = runBlocking<Unit> {
        assertEquals(listOf(3, 4, 5, 5, 0), (1..5).map { AsaHomeLifeRoundO.subsOf(it) }, "sub-stages between the stages")
        val l = life()
        val d0 = LocalDate(2027, 3, 5)
        val lures = setOf("cat", "bunny", "puppy")
        var lastSub = "" ; var subMoves = 0
        val kinds = mutableSetOf<String>()
        val days = buildJsonArray {
            for (i in 0 until 14) {
                val d = d0.plus(DatePeriod(days = i))
                fixture.epochMillis = at(d, 19, 5)
                val r = l.arrive("u", lures)
                val p0 = project(l)
                val live = p0["liveSlot"]?.jsonPrimitive?.content?.toIntOrNull()
                if (live != null && !done(p0)) l.localSet("u", "project", "work", "$live")
                val c = l.care("u", "tea")
                val snap = l.snapshot("u")
                val p = snap["project"]!!.jsonObject
                val today = snap["today"]!!.jsonObject
                val wk = snap["weekly"]!!.jsonObject
                kinds += today["kind"]!!.jsonPrimitive.content
                val sub = "${p["stage"]!!.jsonPrimitive.int}.${p["sub"]!!.jsonPrimitive.int}"
                if (sub != lastSub) subMoves++
                lastSub = sub
                assertTrue(p["show"]!!.jsonPrimitive.content.isNotBlank(), "the visit line")
                add(buildJsonObject {
                    put("day", JsonPrimitive(i + 1)); put("date", JsonPrimitive(d.toString()))
                    put("work", JsonPrimitive(if (live != null) "live" else if ((p0["awaySlots"]?.jsonPrimitive?.int ?: 0) > 0) "forced" else "none"))
                    put("project", JsonPrimitive("${p["id"]!!.jsonPrimitive.content} ${p["stage"]!!.jsonPrimitive.int}/${p["stages"]!!.jsonPrimitive.int} sub ${p["sub"]!!.jsonPrimitive.int}/${p["subs"]!!.jsonPrimitive.int}"))
                    put("points", p["points"]!!)
                    put("show", p["show"]!!)
                    p0["awayLine"]?.let { put("awayLine", it) }
                    put("today", today)
                    put("guests", buildJsonArray { r.away.forEach { add(JsonPrimitive(it)) } })
                    put("goals", buildJsonObject { put("weekly", JsonPrimitive("${wk["name"]!!.jsonPrimitive.content} ${wk["have"]!!.jsonPrimitive.int}/${wk["need"]!!.jsonPrimitive.int}")); put("new", buildJsonArray { (r.justGoals + c.justGoals).forEach { add(JsonPrimitive(it)) } }) })
                    put("new", buildJsonArray { (r.justKeepsakes + c.justKeepsakes).distinct().forEach { add(JsonPrimitive(it)) } })
                })
            }
        }
        assertTrue(subMoves >= 10, "the prop changes (stage or sub-stage) most days: $subMoves of 14")
        assertTrue(kinds.size >= 2, "the today beat varies: $kinds")
        assertTrue(days.all { it.jsonObject["today"]!!.jsonObject["line"]!!.jsonPrimitive.content.isNotBlank() }, "a today beat every day")
        assertTrue(days.any { it.jsonObject["guests"]!!.let { g -> g is kotlinx.serialization.json.JsonArray && g.isNotEmpty() } }, "guests in the dump")
        System.getenv("ASAHOME_DUMP_DAYS_R15")?.takeIf { it.isNotBlank() }?.let { path -> java.io.File(path).writeText(days.toString()) }
    }

    /** P3 8: three seasonal projects (June kite, September lantern, December card) with their own keepsakes. */
    @Test
    fun p3_8_seasonalProjects_withKeepsakes() {
        assertEquals("kite", AsaHomeLifeRoundJ.projectFor("2027-06").id)
        assertEquals("lantern", AsaHomeLifeRoundJ.projectFor("2027-09").id)
        assertEquals("card", AsaHomeLifeRoundJ.projectFor("2027-12").id)
        assertEquals("song", AsaHomeLifeRoundJ.projectFor("2027-03").id, "other months keep the rotation")
        assertTrue(AsaHomeLifeRoundJ.projectFor("2026-12").id != "card", "earlier months keep their project")
        val ks = AsaHomeLifeRoundJ.KEEPSAKES.map { it.id }
        for (pj in AsaHomeLifeRoundO.SEASONAL.values) {
            assertTrue(pj.keepsake.id in ks, "${pj.id}: its keepsake is in the catalogue")
            assertEquals(5, pj.stages.size); assertEquals(4, pj.stageLines.size)
            assertTrue(AsaHomeLifeRoundO.variants(pj.id) >= 4, "${pj.id}: away lines")
            assertEquals("show", AsaHomeLifeRoundN.finish(pj.id).act, "${pj.id}: its own finish act")
            assertTrue(pj.prop in setOf("bookshelf", "table", "sofa"), "${pj.id}: a prop the engine places")
            val sd = AsaHomeLifeRoundO.sideFor("2027-%02d".format(AsaHomeLifeRoundO.SEASONAL.entries.first { it.value == pj }.key), pj)
            assertNotEquals(pj.prop, sd.prop); assertNotEquals(pj.pose, sd.pose)
        }
    }
}
