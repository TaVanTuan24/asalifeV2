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
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Review round R (game 8.2 P2): step-0 label, one fraction style, natural away lines, varied daily beats. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], manifest = Config.NONE)
class AsaHomeReviewRoundRTest {
    private val fixture = FileDatabaseFixture()

    @After
    fun tearDown() = fixture.close()

    /** P2 1-2: no "bước 1" at sub 0, and one numeric fraction style (n/d đoạn) for the sub-steps. */
    @Test
    fun p2_stepLabels_noStepOneAtStart_oneFractionStyle() {
        for (pj in AsaHomeLifeRoundJ.PROJECTS) for (st in 1..4) {
            val subs = AsaHomeLifeRoundO.subsOf(st)
            for (sub in 0..subs) {
                for (en in listOf(false, true)) {
                    val show = AsaHomeLifeRoundO.showLine(pj.id, st, sub, false, en)
                    assertFalse("bước" in show || "step" in show, "${pj.id} $st/$sub: '$show' has a step number")
                    assertFalse("một phần" in show || "half" in show || "a third" in show, "${pj.id}: words for fractions in '$show'")
                }
                val vi = AsaHomeLifeRoundO.changeAt(pj.id, st, sub, false)!!
                // review round S GAME P2 1/3: no digits at all in a sub-step line, "sắp bắt đầu" at the start (not "chuẩn bị cho ..."), parts in words
                assertFalse(vi.contains(Regex("\\d")) || "chuẩn bị" in vi, "no number / no command-like start: '$vi'")
                if (sub == 0) assertTrue(vi.endsWith("sắp bắt đầu"), "sub 0 says what comes next: '$vi'")
                if (sub in 1 until subs) assertTrue("phần" in vi, "'$vi' names the part")
                if (sub == subs && subs > 0) assertTrue(vi.endsWith("đã xong"), "'$vi'")
            }
        }
    }

    /** P2 3: the away line reads naturally (no "đã trọn", no "Bạn nhìn thử ..., được 1/5 xem"). */
    @Test
    fun p2_awayLines_natural() {
        val d0 = LocalDate(2027, 3, 1)
        for (pj in AsaHomeLifeRoundJ.PROJECTS) for (st in 1..4) for (dd in 0 until 4) for (sub in 0..AsaHomeLifeRoundO.subsOf(st)) {
            val line = AsaHomeLifeRoundO.awayLine(pj.id, 2, st, d0.plus(DatePeriod(days = dd)), sub = sub)!!
            assertFalse("đã trọn" in line || "nhìn thử" in line || "và " in line.substringBefore(":", ""), "'$line'")
            assertFalse("được 1/" in line, "'$line'")
        }
    }

    /** P2 4: more kinds, 2-3 wordings per kind, never the same kind twice running, no fixed cycle. */
    @Test
    fun p2_dailyBeats_variants_fourthKind_noFixedCycle() {
        val d0 = LocalDate(2027, 3, 1)
        val extras = listOf(
            AsaHomeLifeRoundO.Today("tea", "t1", "t1"),
            AsaHomeLifeRoundO.Today("story", "s1", "s1"),
        )
        val photos = listOf(LifePhoto("p0", d0.toString(), "guest"))
        var lastKind = ""
        var lastLine = ""
        val kinds = mutableListOf<String>()
        val lines = mutableMapOf<String, MutableSet<String>>()
        for (i in 0 until 60) {
            val d = d0.plus(DatePeriod(days = i))
            val t = AsaHomeLifeRoundO.todayBeat(d, mapOf("cat" to d0.toString()), emptyMap(), photos, "Ba bạn nhỏ", "Three friends", 1, 3, lastKind, lastLine, extras)
            assertNotEquals(lastKind, t.kind, "day ${i + 1}: kind repeats ($kinds)")
            kinds += t.kind; lines.getOrPut(t.kind) { mutableSetOf() } += t.line
            lastKind = t.kind; lastLine = t.line
        }
        assertTrue(kinds.toSet().size >= 4, "four kinds or more: ${kinds.toSet()}")
        for (k in listOf("guest", "photo", "goal")) assertTrue((lines[k]?.size ?: 0) >= 2, "kind $k has 2+ wordings: ${lines[k]}")
        // not a fixed cycle: the kind sequence must not repeat with any period <= 5
        for (p in 1..5) assertTrue((p until kinds.size).any { kinds[it] != kinds[it - p] }, "kinds repeat with period $p: $kinds")
    }

    /** P2 4: day 1, no guests ever, the weekly goal reads 0 (not 1/2). */
    @Test
    fun p2_weeklyGoal_day1_noGuests_isZero() = runBlocking<Unit> {
        val l = AsaHomeLife(InMemoryAsaHomeLifeStore(), fixture.time, grant = { _, _, _, _ -> true }, granted = { false }, grantFurniture = { _, _, _ -> true })
        fixture.epochMillis = LocalDate(2027, 3, 5).toEpochDays().toLong() * 86_400_000L + 10 * 3_600_000L
        val today = l.snapshot("u")["today"]!!.jsonObject
        val line = today["line"]!!.jsonPrimitive.content
        if (today["kind"]!!.jsonPrimitive.content == "goal") assertTrue(": 0/" in line || "0/" in line, "no guest yet, so 0 of the goal: '$line'")
        assertEquals("goal", today["kind"]!!.jsonPrimitive.content, "nothing else to say on day 1")
    }

    /** P3: today's beat (kind + line) is persisted by the snapshot, so a restart still knows yesterday's kind. */
    @Test
    fun p3_todayBeat_persisted() = runBlocking<Unit> {
        val store = InMemoryAsaHomeLifeStore()
        val l = AsaHomeLife(store, fixture.time, grant = { _, _, _, _ -> true }, granted = { false }, grantFurniture = { _, _, _ -> true })
        fixture.epochMillis = LocalDate(2027, 3, 5).toEpochDays().toLong() * 86_400_000L + 10 * 3_600_000L
        val kind = l.snapshot("u")["today"]!!.jsonObject["kind"]!!.jsonPrimitive.content
        val saved = store.read() ?: ""
        assertTrue("todayBeats" in saved && "2027-03-05" in saved && "$kind|" in saved, "the beat is in the stored file: ${saved.take(200)}")
        val l2 = AsaHomeLife(store, fixture.time, grant = { _, _, _, _ -> true }, granted = { false }, grantFurniture = { _, _, _ -> true })
        assertEquals(kind, l2.snapshot("u")["today"]!!.jsonObject["kind"]!!.jsonPrimitive.content, "a restart keeps today's beat")
    }
}
