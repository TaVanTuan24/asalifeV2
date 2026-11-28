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
}
