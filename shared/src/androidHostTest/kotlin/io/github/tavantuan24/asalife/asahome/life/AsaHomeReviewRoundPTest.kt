package io.github.tavantuan24.asalife.asahome.life

import io.github.tavantuan24.asalife.data.local.FileDatabaseFixture
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertFalse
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

/** Review round P (game 8.1): away + visit lines on the same sub-step, no repeated daily beat, the photo beat, storyBeat / unlocks in the days dump. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], manifest = Config.NONE)
class AsaHomeReviewRoundPTest {
    private val fixture = FileDatabaseFixture()
    private val hour = 3_600_000L
    private val day = 24 * hour

    @After
    fun tearDown() = fixture.close()

    private val paid = mutableMapOf<String, Long>()
    private fun life() = AsaHomeLife(InMemoryAsaHomeLifeStore(), fixture.time, grant = { _, key, amount, _ -> if (key in paid) false else { paid[key] = amount; true } }, granted = { it in paid },
        grantFurniture = { _, _, _ -> true })
    private fun at(date: LocalDate, h: Int = 10, m: Int = 0): Long = date.toEpochDays().toLong() * day + h * hour + m * 60_000L

    /** GAME P2: one change line per sub-step, and the away line names the same stage + sub-step as the visit line. */
    @Test
    fun p2_awayAndVisit_sameSubStep_oneLinePerSubStep() = runBlocking<Unit> {
        for (pj in AsaHomeLifeRoundJ.PROJECTS + AsaHomeLifeRoundK.CRANES) for (st in 1..4) {
            val lines = (0..AsaHomeLifeRoundO.subsOf(st)).map { AsaHomeLifeRoundO.changeAt(pj.id, st, it, false)!! }
            assertEquals(lines.size, lines.toSet().size, "${pj.id} stage $st: a line per sub-step $lines")
            val subs = AsaHomeLifeRoundO.subsOf(st)
            for (sub in 0..subs) {
                val step = AsaHomeLifeRoundO.stepOf(sub, st)
                assertTrue(step in 1..subs, "${pj.id} stage $st sub $sub: bước $step past $subs")
                val show = AsaHomeLifeRoundO.showLine(pj.id, st, sub, false, false)
                // review round R GAME P2 1-2: no "bước N" at all (it clashed with the chip's 3/5); one numeric style
                assertTrue("bước" !in show, "${pj.id}: show '$show' has no step number")
                // review round S GAME P2 1: no n/d fraction in the line (the chip already shows the stage's n/5)
                if (sub in 1 until subs) assertTrue("phần" in show && !Regex("\\d/\\d").containsMatchIn(show), "${pj.id}: show '$show' names the part in words")
                if (sub == 0) assertTrue("/" !in AsaHomeLifeRoundO.changeAt(pj.id, st, 0, false)!!, "${pj.id}: sub 0 has no fraction")
                val c = lines[sub]
                assertFalse(c.contains("một phần ba một "), "${pj.id}: clumsy fraction '$c'")
            }
        }
        val l = life()
        val d0 = LocalDate(2027, 3, 5)
        var checked = 0
        for (i in 0 until 20) {
            val d = d0.plus(DatePeriod(days = i))
            fixture.epochMillis = at(d, 19, 5)
            l.arrive("u", emptySet())
            val p = l.snapshot("u")["project"]!!.jsonObject
            val live = p["liveSlot"]?.jsonPrimitive?.content?.toIntOrNull()
            val away = p["awayLine"]?.jsonPrimitive?.content
            if (away != null && !p["done"]!!.jsonPrimitive.boolean) {
                val st = p["stage"]!!.jsonPrimitive.int
                val sub = p["sub"]!!.jsonPrimitive.int
                val c = AsaHomeLifeRoundO.changeAt(p["id"]!!.jsonPrimitive.content, st, sub, false)!!
                assertTrue(away.contains(c), "day ${i + 1}: the away line names stage $st sub $sub ('$c'): $away")
                assertTrue(p["show"]!!.jsonPrimitive.content.contains(c), "day ${i + 1}: the visit line names the same bit: ${p["show"]}")
                checked++
            }
            if (live != null && !p["done"]!!.jsonPrimitive.boolean) l.localSet("u", "project", "work", "$live")
        }
        assertTrue(checked >= 8, "away lines checked on $checked days")
    }

    /** GAME P2: the daily beat never repeats its KIND two days running when another kind exists. */
    @Test
    fun p2_todayBeat_neverTheSameTwoDaysRunning() {
        val d0 = LocalDate(2027, 3, 1)
        for (case in 0 until 4) {
            var last = ""
            var lastKind = ""
            val kinds = mutableListOf<String>()
            for (i in 0 until 40) {
                val d = d0.plus(DatePeriod(days = i))
                val guests = if (case % 2 == 0) emptyMap() else mapOf("cat" to d0.toString())
                val photos = if (case < 2) emptyList() else listOf(LifePhoto("p0", d0.toString(), "guest"))
                val t = AsaHomeLifeRoundO.todayBeat(d, guests, emptyMap(), photos, "Ba bạn nhỏ", "Three friends", 1, 3, lastKind, last)
                assertNotEquals(last, t.line, "case $case day ${i + 1}: the same beat as yesterday")
                val otherKind = (case >= 2) || (case % 2 == 1) // photos and/or guests besides the weekly goal
                if (otherKind && lastKind.isNotEmpty()) {
                    assertNotEquals(lastKind, t.kind, "case $case day ${i + 1}: kind '${t.kind}' repeats yesterday (kinds so far $kinds)")
                }
                last = t.line
                lastKind = t.kind
                kinds += t.kind
            }
        }
    }

    /**
     * GAME P2: the 14-evening days dump (ASAHOME_DUMP_DAYS_R16): the today beat (the photo beat fires
     * when the player took a photo), the story beat (chapter read) and the unlocks of each day.
     */
    @Test
    fun p2_daysDump_photoBeat_storyBeat_unlocks() = runBlocking<Unit> {
        val l = life()
        val d0 = LocalDate(2027, 3, 5)
        val lures = setOf("cat", "bunny", "puppy")
        val days = buildJsonArray {
            for (i in 0 until 14) {
                val d = d0.plus(DatePeriod(days = i))
                fixture.epochMillis = at(d, 19, 5)
                val r = l.arrive("u", lures)
                val p0 = l.snapshot("u")["project"]!!.jsonObject
                val live = p0["liveSlot"]?.jsonPrimitive?.content?.toIntOrNull()
                if (live != null && !p0["done"]!!.jsonPrimitive.boolean) l.localSet("u", "project", "work", "$live")
                val c = l.care("u", "tea")
                val read = l.readChapter("u")
                // the engine's album: a photo of the guest on the days one came
                if (r.away.isNotEmpty() || i % 4 == 1) l.localSet("u", "photos", "p_$i", "$d|guest")
                val snap = l.snapshot("u")
                val p = snap["project"]!!.jsonObject
                val quest = snap["quest"]!!.jsonObject
                add(buildJsonObject {
                    put("day", JsonPrimitive(i + 1)); put("date", JsonPrimitive(d.toString()))
                    put("project", JsonPrimitive("${p["id"]!!.jsonPrimitive.content} ${p["stage"]!!.jsonPrimitive.int}/${p["stages"]!!.jsonPrimitive.int} sub ${p["sub"]!!.jsonPrimitive.int}/${p["subs"]!!.jsonPrimitive.int}"))
                    // the open: the away line and the visit line on the same stage + sub-step; then after the live session
                    put("show", p0["show"]!!)
                    p0["awayLine"]?.let { put("awayLine", it) }
                    put("showAfterWork", p["show"]!!)
                    put("today", snap["today"]!!)
                    put("storyBeat", JsonPrimitive(if (read.accepted) "${quest["story"]!!.jsonPrimitive.content} ${quest["read"]!!.jsonPrimitive.int}/${quest["total"]!!.jsonPrimitive.int}" else ""))
                    put("unlocks", buildJsonArray { (r.justKeepsakes + c.justKeepsakes + read.justKeepsakes + r.justGoals + c.justGoals + read.justGoals).distinct().forEach { add(JsonPrimitive(it)) } })
                    put("guests", buildJsonArray { r.away.forEach { add(JsonPrimitive(it)) } })
                })
            }
        }
        val kinds = days.map { it.jsonObject["today"]!!.jsonObject["kind"]!!.jsonPrimitive.content }
        val lines = days.map { it.jsonObject["today"]!!.jsonObject["line"]!!.jsonPrimitive.content }
        assertTrue("photo" in kinds, "the photo beat fires: $kinds")
        assertTrue(lines.zipWithNext().none { (a, b) -> a == b }, "no beat two days running: $lines")
        assertTrue(kinds.zipWithNext().none { (a, b) -> a == b }, "no kind two days running: $kinds")
        assertTrue(days.count { it.jsonObject["storyBeat"]!!.jsonPrimitive.content.isNotEmpty() } >= 10, "story beats in the dump")
        assertTrue(days.all { it.jsonObject.containsKey("unlocks") } && days.any { (it.jsonObject["unlocks"] as kotlinx.serialization.json.JsonArray).isNotEmpty() }, "unlocks in the dump")
        System.getenv("ASAHOME_DUMP_DAYS_R16")?.takeIf { it.isNotBlank() }?.let { path -> java.io.File(path).writeText(days.toString()) }
    }
}
