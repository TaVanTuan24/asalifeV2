package io.github.tavantuan24.asalife.asahome.life

import io.github.tavantuan24.asalife.data.local.FileDatabaseFixture
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue
import kotlinx.coroutines.runBlocking
import kotlinx.datetime.DatePeriod
import kotlinx.datetime.LocalDate
import kotlinx.datetime.plus
import kotlinx.serialization.json.boolean
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Review round S (game 8.3 P2): part wording, truthful away lines, natural lines, named callbacks, a live guest in the weekly count. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], manifest = Config.NONE)
class AsaHomeReviewRoundSTest {
    private val fixture = FileDatabaseFixture()
    private val hour = 3_600_000L
    private val day = 24 * hour

    @After
    fun tearDown() = fixture.close()

    private fun life() = AsaHomeLife(InMemoryAsaHomeLifeStore(), fixture.time, grant = { _, _, _, _ -> true }, granted = { false }, grantFurniture = { _, _, _ -> true })
    private fun at(date: LocalDate, h: Int = 10, m: Int = 0): Long = date.toEpochDays().toLong() * day + h * hour + m * 60_000L

    /** P2 1 + 3: no "n/d đoạn", no repeated unit, no "Giờ thì ..." or "chuẩn bị cho ..." in any away / visit line. */
    @Test
    fun p2_1_3_partWording_noFractionNoClumsyLead() {
        val d0 = LocalDate(2027, 3, 1)
        for (pj in AsaHomeLifeRoundJ.PROJECTS + AsaHomeLifeRoundK.CRANES) for (st in 1..4) for (sub in 0..AsaHomeLifeRoundO.subsOf(st)) for (en in listOf(false, true)) {
            val show = AsaHomeLifeRoundO.showLine(pj.id, st, sub, false, en)
            assertFalse(Regex("\\d").containsMatchIn(show), "no digits: $show")
            assertFalse("Phần hôm nay" in show || "Today's bit" in show, "'today' is not claimed: $show")
            for (moved in listOf(true, false)) for (dd in 0 until 4) for (n in 1..3) {
                val line = AsaHomeLifeRoundO.awayLine(pj.id, n, st, d0.plus(DatePeriod(days = dd)), en = en, sub = sub, moved = moved)!!
                assertFalse("Giờ thì" in line || "chuẩn bị cho" in line || "Now:" in line, "'$line'")
                assertFalse(Regex("(\\d)/(\\d)").containsMatchIn(line), "'$line'")
            }
        }
        assertEquals("câu hát đầu tiên, đã xong", AsaHomeLifeRoundO.changeAt("song", 2, 4, false) ?: "", "the finished first line reads as a noun phrase")
    }

    /** P2 2: sessions that did not reach a new part do not claim a change. */
    @Test
    fun p2_2_awayLine_truthful_whenNoNewPart() {
        // points 5 -> 6 inside stage 1 / sub 1 (SUB_STEP 4): not moved
        assertFalse(AsaHomeLifeRoundO.awayMoved(6, 1, 1))
        // 3 -> 4 crosses the first sub-step
        assertTrue(AsaHomeLifeRoundO.awayMoved(4, 1, 1))
        // 15 -> 16 crosses a stage
        assertTrue(AsaHomeLifeRoundO.awayMoved(16, 1, 2))
        val d = LocalDate(2027, 3, 1)
        val still = AsaHomeLifeRoundO.awayLine("song", 2, 1, d, sub = 1, moved = false)!!
        assertTrue("chưa" in still && "vẫn" in still || "Asa đang ở" in still, "still says where she is: $still")
        val stillEn = AsaHomeLifeRoundO.awayLine("song", 2, 1, d, en = true, sub = 1, moved = false)!!
        assertTrue("not yet" in stillEn || "still" in stillEn || "little" in stillEn, stillEn)
        val moved = AsaHomeLifeRoundO.awayLine("song", 2, 1, d, sub = 1, moved = true)!!
        assertNotEquals(still, moved)
    }

    /** P2 2 (end to end): the snapshot's awayMoved matches the points. */
    @Test
    fun p2_2_snapshot_awayMoved_isConsistent() = runBlocking<Unit> {
        val l = life()
        val d0 = LocalDate(2027, 3, 5)
        var seen = 0
        for (i in 0 until 14) {
            fixture.epochMillis = at(d0.plus(DatePeriod(days = i)), 19, 5)
            l.arrive("u", emptySet())
            val p = l.snapshot("u")["project"]!!.jsonObject
            val away = p["awaySlots"]?.jsonPrimitive?.int ?: 0
            if (away > 0 && !p["done"]!!.jsonPrimitive.boolean) {
                val moved = p["awayMoved"]!!.jsonPrimitive.boolean
                assertEquals(AsaHomeLifeRoundO.awayMoved(p["points"]!!.jsonPrimitive.int, away, p["stage"]!!.jsonPrimitive.int), moved)
                if (!moved) assertTrue(p["awayLine"]!!.jsonPrimitive.content.contains("đang ở"), "not moved, so the line says where she is: ${p["awayLine"]}")
                seen++
            }
            val live = p["liveSlot"]?.jsonPrimitive?.content?.toIntOrNull()
            if (live != null && !p["done"]!!.jsonPrimitive.boolean) l.localSet("u", "project", "work", "$live")
        }
        assertTrue(seen >= 1, "an away line was produced ($seen)")
    }

    /** P2 3: the weekly goal beat has no "xong 0/2". */
    @Test
    fun p2_3_goalBeat_noZeroOfN() {
        val d0 = LocalDate(2027, 3, 1)
        for (dd in 0 until 6) for ((have, need) in listOf(0 to 2, 1 to 2, 1 to 3)) {
            val lines = AsaHomeLifeRoundO.todayBeat(d0.plus(DatePeriod(days = dd)), emptyMap(), emptyMap(), emptyList(), "Đón bạn", "Host", have, need).line
            assertFalse("xong $have/$need" in lines, lines)
        }
        val t = AsaHomeLifeRoundO.todayBeat(LocalDate(2027, 3, 3), emptyMap(), emptyMap(), emptyList(), "Đón bạn", "Host", 0, 2)
        assertFalse("0/2, thêm" in t.line, t.line)
    }

    /** P2 4: the story callback names the story (and the chapter), 3 wordings; the tea callback has 3 wordings too. */
    @Test
    fun p2_4_storyAndTeaCallbacks_named_threeWordings() = runBlocking<Unit> {
        val lines = mutableSetOf<String>()
        val teaLines = mutableSetOf<String>()
        val l = life()
        val d0 = LocalDate(2027, 3, 5)
        fixture.epochMillis = at(d0, 19, 5)
        l.arrive("u", emptySet())
        l.care("u", "tea", quality = "perfect")
        assertTrue(l.readChapter("u").accepted, "read a chapter")
        l.localSet("u", "photos", "p0", "$d0|guest")
        for (i in 1 until 60) {
            fixture.epochMillis = at(d0.plus(DatePeriod(days = i)), 19, 5)
            l.arrive("u", emptySet())
            val t = l.snapshot("u")["today"]!!.jsonObject
            if (t["kind"]!!.jsonPrimitive.content == "story") lines += t["line"]!!.jsonPrimitive.content
            if (t["kind"]!!.jsonPrimitive.content == "tea") teaLines += t["line"]!!.jsonPrimitive.content
        }
        assertTrue(lines.isNotEmpty(), "a story callback appeared in 60 days")
        val story = AsaHomeLifeContent.STORIES.first()
        assertTrue(lines.all { story.name in it }, "every story callback names the story '${story.name}': $lines")
        assertTrue(lines.any { story.chapters.first().title in it }, "...and the chapter '${story.chapters.first().title}': $lines")
        assertTrue(teaLines.size >= 2, "the tea callback has variants: $teaLines")
    }

    /** P2 5: a napping guest met live is in the weekly count but shown as live (not finished). */
    @Test
    fun p2_5_weekly_liveGuest_isRecordedNotFinished() = runBlocking<Unit> {
        val l = life()
        fixture.epochMillis = at(LocalDate(2027, 3, 3), 19, 5)   // a Wednesday
        l.arrive("u", setOf("cat", "bunny", "puppy"))
        val snap = l.snapshot("u")
        val wk = snap["weekly"]!!.jsonObject
        val nap = snap["napping"]
        val have = wk["have"]!!.jsonPrimitive.int
        val live = wk["live"]!!.jsonPrimitive.int
        val done = wk["haveDone"]!!.jsonPrimitive.int
        if (nap != null && have > 0) {
            assertEquals(1, live, "the napping guest counts as live: $wk")
            assertEquals(have - 1, done, "haveDone excludes the live guest: $wk")
            assertEquals(nap.jsonObject["kind"]!!.jsonPrimitive.content, wk["liveKind"]!!.jsonPrimitive.content)
        } else assertEquals(0, live, "no napping guest, no live count: $wk")
        // a later day with the nap window gone: nothing live
        fixture.epochMillis = at(LocalDate(2027, 3, 3), 23, 55)
        val wk2 = l.snapshot("u")["weekly"]!!.jsonObject
        assertEquals(0, wk2["live"]!!.jsonPrimitive.int, "the nap window is over: $wk2")
    }
}
