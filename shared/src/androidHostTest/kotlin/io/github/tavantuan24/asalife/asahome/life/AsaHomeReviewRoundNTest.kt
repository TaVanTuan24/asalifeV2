package io.github.tavantuan24.asalife.asahome.life

import io.github.tavantuan24.asalife.data.local.FileDatabaseFixture
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.runBlocking
import kotlinx.datetime.DatePeriod
import kotlinx.datetime.LocalDate
import kotlinx.datetime.plus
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

/** Review round N (game 7.7): the finish moment, the side project, real-pick memories, seasonal arcs, weekly players. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], manifest = Config.NONE)
class AsaHomeReviewRoundNTest {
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
    private fun done(p: kotlinx.serialization.json.JsonObject) = p["done"]!!.jsonPrimitive.boolean

    /** Once a day at [h]:05 from [d0] until done (the live slot worked); returns the day count. */
    private suspend fun playUntilDone(l: AsaHomeLife, d0: LocalDate, h: Int, max: Int = 40): Int {
        for (i in 0 until max) {
            fixture.epochMillis = at(d0.plus(DatePeriod(days = i)), h, 5)
            l.arrive("u", emptySet()); l.care("u", "tea")
            project(l)["liveSlot"]?.jsonPrimitive?.content?.toIntOrNull()?.let { l.localSet("u", "project", "work", it.toString()) }
            if (done(project(l))) return i + 1
        }
        return -1
    }

    @Test
    fun p1_3_aFinishCreditedAway_leavesTheMomentPending_untilTheEnginePlaysIt() = runBlocking<Unit> {
        val l = life()
        val d0 = LocalDate(2027, 3, 1)
        // a morning player: the finish is credited on open (passed slots), so the engine replays it
        val n = playUntilDone(l, d0, 9)
        assertTrue(n in 15..28, "finished in $n days")
        val p = project(l)
        assertEquals(true, p["finalePending"]!!.jsonPrimitive.boolean, "the finish moment waits for the engine: $p")
        val f = p["finish"]!!.jsonObject
        assertTrue(f["act"]!!.jsonPrimitive.content in setOf("sing", "hang", "wrap", "bloom") && f["line"]!!.jsonPrimitive.content.isNotEmpty(), "how Asa performs it: $f")
        assertTrue(p["keepsakeName"]!!.jsonPrimitive.content.isNotEmpty(), "the keepsake's name to hand over")
        val mo = p["month"]!!.jsonPrimitive.content
        // the next open (a resync, the same day) still has it pending: the moment replays
        l.arrive("u", emptySet())
        assertEquals(true, project(l)["finalePending"]!!.jsonPrimitive.boolean, "not played yet: still pending on the next open")
        assertTrue(l.localSet("u", "project", "finale", mo).accepted, "the engine reports the moment played")
        assertEquals(false, project(l)["finalePending"]!!.jsonPrimitive.boolean, "...then it is not replayed")
        assertFalse(l.localSet("u", "project", "finale", mo).accepted, "only once")
        assertFalse(l.localSet("u", "project", "finale", "2026-01").accepted, "a month that is not done is refused")
    }

    @Test
    fun p1_3_afterTheFinish_AsaHasASideProject_forTheRestOfTheMonth() = runBlocking<Unit> {
        val l = life()
        val d0 = LocalDate(2027, 5, 1)
        val n = playUntilDone(l, d0, 19)
        assertTrue(n in 15..28, "finished in $n days")
        for (i in n until 31) {
            fixture.epochMillis = at(d0.plus(DatePeriod(days = i)), 19, 5)
            l.arrive("u", emptySet())
            val p = project(l)
            if (p["month"]!!.jsonPrimitive.content != "2027-05") break
            val side = p["side"]?.jsonObject
            assertNotNull(side, "day ${i + 1}: Asa has a side project after the finish: $p")
            assertTrue(side["status"]!!.jsonPrimitive.content.startsWith("Asa đang") && side["prop"]!!.jsonPrimitive.content.isNotEmpty(), "a status line and a prop: $side")
        }
        fixture.epochMillis = at(LocalDate(2027, 6, 1), 19, 5)
        l.arrive("u", emptySet())
        val june = project(l)
        assertEquals("2027-06", june["month"]!!.jsonPrimitive.content)
        assertFalse(done(june)); assertNull(june["side"], "a new month: the new project, no side project")
    }

    @Test
    fun p2_4_crossMemory_namesThePickedOption_perStoryAndOption() {
        for ((id, ch) in AsaHomeLifeRoundF.CHOICES) {
            for (opt in 0..1) {
                val vi = AsaHomeLifeRoundN.crossMemory(id, opt)
                val en = AsaHomeLifeRoundN.crossMemory(id, opt, english = true)
                assertNotNull(vi, "$id/$opt has a memory line"); assertNotNull(en)
                val word = ch.options[opt].lowercase().split(' ').filter { it.length >= 3 }
                assertTrue(word.any { vi.lowercase().contains(it) }, "$id/$opt names the pick '${ch.options[opt]}': $vi")
                assertTrue(vi != AsaHomeLifeRoundN.crossMemory(id, 1 - opt), "$id: the two options read differently")
                val text = AsaHomeLifeRoundM.epilogueText("K.", 3, 0, id, opt)
                assertTrue(text.contains(vi), "the epilogue carries that memory: $text")
            }
        }
        assertEquals("Năm đầu tiên ở căn nhà này, cái gì cũng còn mới tinh. K.", AsaHomeLifeRoundM.epilogueText("K.", 3, 0, "teapot", -1), "no pick: no memory line (never a generic one)")
        assertEquals("Năm đầu tiên ở căn nhà này, cái gì cũng còn mới tinh. K.", AsaHomeLifeRoundM.epilogueText("K.", 3, 0, null, 0))
    }

    @Test
    fun p2_5_arcs_stayInTheirSeason() {
        val named = mapOf("arc_moon_cake" to setOf(2), "arc_snow_globe" to setOf(3), "arc_kite" to setOf(0, 1), "arc_lantern" to setOf(2, 3))
        for (year in 0..3) for (se in 0..3) {
            val order = AsaHomeLifeRoundM.arcOrder(year, se, emptySet())
            assertTrue(order.size >= 4, "season $se has enough arcs (${order.size})")
            for ((id, ok) in named) assertEquals(se in ok, order.any { it.id == id }, "$id in season $se (year $year)")
            assertTrue(order.all { AsaHomeLifeRoundN.inSeason(it.id, se) })
        }
        // seasons by date: the mooncake never in spring / summer / winter
        for (m in 1..12) {
            val se = AsaHomeLifeRoundK.season(LocalDate(2027, m, 10))
            assertEquals(m in 9..11, AsaHomeLifeRoundM.arcOrder(0, se, emptySet()).any { it.id == "arc_moon_cake" }, "mooncake in month $m")
        }
    }

    @Test
    fun p2_8_aOnceAWeekPlayer_keepsTheProject_andFinishesIt() = runBlocking<Unit> {
        val l = life()
        val d0 = LocalDate(2027, 3, 3)
        var weeks = -1
        var firstId = ""
        var lastPts = 0
        for (w in 0 until 20) {
            fixture.epochMillis = at(d0.plus(DatePeriod(days = 7 * w)), 19, 5)
            l.arrive("u", emptySet()); l.care("u", "tea")
            project(l)["liveSlot"]?.jsonPrimitive?.content?.toIntOrNull()?.let { l.localSet("u", "project", "work", it.toString()) }
            val p = project(l)
            if (w == 0) firstId = p["id"]!!.jsonPrimitive.content
            if (done(p)) { weeks = w + 1; break }
            assertEquals(firstId, p["id"]!!.jsonPrimitive.content, "week ${w + 1}: still the same project (no cut-off at the month end)")
            val pts = p["points"]!!.jsonPrimitive.int
            assertTrue(pts > lastPts, "week ${w + 1}: the project moved ($lastPts -> $pts)")
            lastPts = pts
        }
        assertTrue(weeks in 2..6, "a once-a-week player finishes the project in $weeks weeks")
    }

    @Test
    fun p3_10_theEnglishAwayLine_isSingularForOne() {
        for (id in listOf("window_garden", "scarf", "song", "cranes")) {
            val one = AsaHomeLifeRoundL.awayLineEn(id, 1)
            assertFalse(one.contains("1 more") || one.contains("1 times") || one.contains("bits") || one.contains("rows") || one.contains("batches"), "$id: '$one'")
            assertTrue(AsaHomeLifeRoundL.awayLineEn(id, 3).contains("3"), "$id: the count stays for 3")
        }
    }

    /**
     * P3 13: a 14-day once-a-day evening player (19:05): what they actually see each day: a work
     * session (live or forced after the away line), a story beat, something new. Dumped to
     * ASAHOME_DUMP_DAYS_R14 (r14_days.json).
     */
    @Test
    fun p3_13_fourteenEveningDays_dumpWhatThePlayerSees() = runBlocking<Unit> {
        val l = life()
        val d0 = LocalDate(2027, 3, 5)
        var noWork = 0
        val days = buildJsonArray {
            for (i in 0 until 14) {
                val d = d0.plus(DatePeriod(days = i))
                fixture.epochMillis = at(d, 19, 5)
                val r = l.arrive("u", emptySet())
                val p0 = project(l)
                val live = p0["liveSlot"]?.jsonPrimitive?.content?.toIntOrNull()
                val away = p0["awaySlots"]?.jsonPrimitive?.int ?: 0
                val c = l.care("u", "tea")
                val read = l.readChapter("u")
                val p = project(l)
                val work = when { live != null -> "live"; away > 0 -> "forced"; else -> "none" }
                if (work == "none" && !done(p)) noWork++
                val quest = l.snapshot("u")["quest"]!!.jsonObject
                add(buildJsonObject {
                    put("day", JsonPrimitive(i + 1)); put("date", JsonPrimitive(d.toString()))
                    put("work", JsonPrimitive(work)); put("awaySlots", JsonPrimitive(away))
                    put("project", JsonPrimitive("${p["id"]!!.jsonPrimitive.content} ${p["stage"]!!.jsonPrimitive.int}/${p["stages"]!!.jsonPrimitive.int}"))
                    put("projectMove", JsonPrimitive(r.project ?: ""))
                    put("storyBeat", JsonPrimitive(if (read.accepted) "${quest["story"]!!.jsonPrimitive.content} ${quest["read"]!!.jsonPrimitive.int}/${quest["total"]!!.jsonPrimitive.int}" else ""))
                    put("new", buildJsonArray { (r.justKeepsakes + c.justKeepsakes + read.justKeepsakes + r.justGoals + c.justGoals).distinct().forEach { add(JsonPrimitive(it)) } })
                })
            }
        }
        assertEquals(0, noWork, "every evening shows Asa working (live or after the away line)")
        assertTrue(days.count { it.jsonObject["storyBeat"]!!.jsonPrimitive.content.isNotEmpty() } >= 12, "a story beat nearly every day: $days")
        System.getenv("ASAHOME_DUMP_DAYS_R14")?.takeIf { it.isNotBlank() }?.let { path -> java.io.File(path).writeText(days.toString()) }
    }
}
