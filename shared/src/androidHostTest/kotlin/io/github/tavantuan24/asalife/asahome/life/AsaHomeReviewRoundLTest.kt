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

/** Review round L (game 7.6). */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], manifest = Config.NONE)
class AsaHomeReviewRoundLTest {
    private val fixture = FileDatabaseFixture()
    private val hour = 3_600_000L
    private val day = 24 * hour

    @After
    fun tearDown() = fixture.close()

    private val paid = mutableMapOf<String, Long>()
    private fun life() = AsaHomeLife(InMemoryAsaHomeLifeStore(), fixture.time, grant = { _, key, amount, _ -> if (key in paid) false else { paid[key] = amount; true } }, granted = { it in paid },
        grantFurniture = { _, _, _ -> true })
    private fun at(date: LocalDate, h: Int = 10, m: Int = 0): Long = date.toEpochDays().toLong() * day + h * hour + m * 60_000L
    private fun seeded(state: LifeState) = AsaHomeLife(InMemoryAsaHomeLifeStore(Json.encodeToString(LifeFile.serializer(), LifeFile(users = mapOf("u" to state)))), fixture.time,
        grant = { _, key, amount, _ -> if (key in paid) false else { paid[key] = amount; true } }, granted = { it in paid }, grantFurniture = { _, _, _ -> true })
    private fun quest(l: AsaHomeLife) = runBlocking { l.snapshot("u")["quest"]!!.jsonObject }
    private fun project(l: AsaHomeLife) = runBlocking { l.snapshot("u")["project"]!!.jsonObject }

    @Test
    fun p1_openCreditsTodaysPassedSlots_withAnAwayLine_onlyHoursThatCame() = runBlocking<Unit> {
        val l = life()
        val d0 = LocalDate(2027, 3, 2)
        fixture.epochMillis = at(d0, 9)
        l.arrive("u", emptySet())
        assertEquals(0, project(l)["points"]!!.jsonPrimitive.int, "09:00: no slot has come yet")
        assertEquals(0, project(l)["awaySlots"]!!.jsonPrimitive.int)
        assertNull(project(l)["awayLine"])
        fixture.epochMillis = at(d0, 16, 30)
        l.arrive("u", emptySet())
        val p = project(l)
        assertEquals(2, p["points"]!!.jsonPrimitive.int, "16:30: the 10:00 and 15:00 slots, not 20:00")
        assertEquals(listOf(10, 15), p["worked"]!!.jsonArray.map { it.jsonPrimitive.int })
        assertEquals(2, p["awaySlots"]!!.jsonPrimitive.int)
        assertTrue(p["awayLine"]!!.jsonPrimitive.content.startsWith("Lúc bạn vắng, Asa"), "${p["awayLine"]}")
        assertTrue(p["awayLineEn"]!!.jsonPrimitive.content.startsWith("While you were away Asa"))
        l.arrive("u", emptySet())
        assertEquals(2, project(l)["points"]!!.jsonPrimitive.int, "a second sync credits nothing twice")
        assertEquals("not_yet", l.localSet("u", "project", "work", "20").reason, "the engine cannot claim 20:00 at 16:30")
        assertEquals("slot_done", l.localSet("u", "project", "work", "15").reason)
        fixture.epochMillis = at(d0, 23)
        l.arrive("u", emptySet())
        assertEquals(3, project(l)["points"]!!.jsonPrimitive.int, "at most WORK_HOURS.size a day")
        assertEquals(3, project(l)["awaySlots"]!!.jsonPrimitive.int)
        fixture.epochMillis = at(d0.plus(DatePeriod(days = 1)), 8)
        assertEquals(0, project(l)["awaySlots"]!!.jsonPrimitive.int, "the away line is today's only")
    }

    /** Days a once-a-day player (one open at [h], one care) takes to finish a month's project. */
    private fun daysToFinish(h: Int, care: Boolean): Int = runBlocking {
        val l = life()
        val d0 = LocalDate(2027, 3, 1)
        for (i in 0 until 31) {
            fixture.epochMillis = at(d0.plus(DatePeriod(days = i)), h)
            l.arrive("u", emptySet())
            if (care) l.care("u", "tea")
            if (project(l)["done"]!!.jsonPrimitive.content == "true") return@runBlocking i + 1
        }
        99
    }

    @Test
    fun p1_onceADayPace_isAbout20to25Days() {
        assertEquals(listOf(0, 12, 28, 46, 66), AsaHomeLifeRoundK.STAGE_AT)
        val evening = daysToFinish(18, care = true)   // 2 slots + care = 3 a day
        assertTrue(evening in 20..25, "an evening open with a care: $evening days")
        val late = daysToFinish(21, care = false)      // 3 slots a day
        assertTrue(late in 20..25, "a late open, no care: $late days")
        val max = daysToFinish(21, care = true)        // 4 a day, the fastest
        assertTrue(max in 15..19, "the fastest pace still takes over two weeks: $max days")
        val morning = daysToFinish(11, care = true)    // 1 slot + care = 2 a day: finishes inside a 31-day month
        assertFalse(morning in 1..19, "a morning-only player is slower: $morning")
    }

    /** Every story finished at cycle [cycle], each opened in [season] (done on consecutive days, [cur] oldest). */
    private fun allDone(cur: String, cycle: Int, season: String, readCur: Int = 0): LifeState {
        val ids = AsaHomeLifeContent.STORIES.map { it.id }
        val stories = ids.mapIndexed { i, id -> id to LifeStory(read = 1, rewarded = true, doneDate = "2027-03-${(i + 1).toString().padStart(2, '0')}", cycle = cycle, season = season) }.toMap() +
            (cur to LifeStory(read = readCur, cycle = cycle, season = season))
        return LifeState(storyId = cur, stories = stories, storyFirst = ids.associateWith { "2026-06-01" })
    }

    @Test
    fun p2_cycle3_oncePerSeason_thenShortArcs_onceASeasonToo() = runBlocking<Unit> {
        val d = LocalDate(2027, 4, 20)   // spring
        val cur = AsaHomeLifeRoundL.seasonKey(d)
        assertEquals("2027-0", cur)
        assertEquals("2026-3", AsaHomeLifeRoundL.seasonKey(LocalDate(2027, 2, 1)), "winter spans the new year")
        val first = AsaHomeLifeContent.STORIES.first().id
        val l = seeded(allDone(first, cycle = 2, season = cur))
        fixture.epochMillis = at(d, 10)
        l.care("u", "tea"); l.care("u", "read")
        assertTrue(l.readChapter("u").accepted)
        var q = quest(l)
        val arcId = q["arc"]?.jsonPrimitive?.content
        assertTrue(arcId != null && arcId.startsWith("arc_"), "every story was told this spring, so a short arc comes next: $q")
        val arc = AsaHomeLifeRoundL.arc(arcId!!)!!
        assertTrue(arc.chapters.size in 2..3)
        assertEquals(arc.chapters.size, q["total"]!!.jsonPrimitive.int)
        assertEquals(arc.name, q["name"]!!.jsonPrimitive.content)
        assertNull(q["choice"], "no story choice inside an arc")
        assertTrue(AsaHomeLifeRoundL.ARCS.size >= 5 && AsaHomeLifeRoundL.ARCS.all { it.chapters.size in 2..3 })
        assertEquals(AsaHomeLifeRoundL.ARCS.size, AsaHomeLifeRoundL.ARCS.map { it.id }.toSet().size)
        // a new season opens the stories again (no arc)
        val l2 = seeded(allDone(first, cycle = 2, season = "2026-3"))
        l2.care("u", "tea"); l2.care("u", "read")
        assertTrue(l2.readChapter("u").accepted)
        q = quest(l2)
        assertNull(q["arc"], "a story not told this season comes back as itself: $q")
        assertEquals(3, (runBlocking { l2.snapshot("u") })["quest"]!!.jsonObject["cycle"]!!.jsonPrimitive.int)
    }

    @Test
    fun p2_epilogue_isFrozenAtUnlock() = runBlocking<Unit> {
        val d = LocalDate(2027, 4, 20)
        val first = AsaHomeLifeContent.STORIES.first { AsaHomeLifeRoundJ.EPILOGUES.containsKey(it.id) }.id
        // the current story's cycle-3 epilogue waits to be read (others told last season)
        val st = allDone(first, cycle = 2, season = "2026-3").let { it.copy(stories = it.stories + (first to LifeStory(read = 0, cycle = 2, season = "2027-0"))) }
        val l = seeded(st)
        fixture.epochMillis = at(d, 10)
        l.care("u", "tea"); l.care("u", "read")
        assertTrue(l.readChapter("u").accepted)
        fun shown(): Pair<String, String> = runBlocking {
            val fin = l.snapshot("u")["quest"]!!.jsonObject["finished"]!!.jsonArray.map { it.jsonObject }.first { it["id"]!!.jsonPrimitive.content == first }
            val e = fin["epilogue"]!!.jsonObject
            e["title"]!!.jsonPrimitive.content to e["text"]!!.jsonPrimitive.content
        }
        val before = shown()
        fixture.epochMillis = at(LocalDate(2027, 9, 3), 10)   // months later, another season, more guests
        l.arrive("u", setOf("cat"))
        assertEquals(before, shown(), "title (elapsed time) and text stay as they were at unlock")
    }

    // ---------------------------------------------------------------- P2 5 riddles + P3 9 menus
    @Test
    fun p2_5_clue_clue2_hint_areDistinct_neverNameTheAnswer_neverPointAtFurniture() {
        val furniture = listOf("kệ", "bếp", "ghế", "chậu", "thảm", "hộp", "cửa sổ", "bàn", "sofa", "giường",
            "shelf", "stove", "chair", "pot plant", "rug", "box", "window", "table", "bed", "jar", "bowl")
        val weeks = (1..12).map { "2026-W${it.toString().padStart(2, '0')}" }
        for ((kind, menu) in AsaHomeLifeRoundH.MENU) for (w in weeks) {
            val fav = AsaHomeLifeRoundH.favorite(kind, w)!!
            val t = AsaHomeLifeRoundH.treat(fav)!!
            val texts = listOf(AsaHomeLifeRoundH.riddle(kind, w), AsaHomeLifeRoundH.clue2(kind, w), AsaHomeLifeRoundH.hint(kind, w))
            val textsEn = listOf(AsaHomeLifeRoundH.riddleEn(kind, w), AsaHomeLifeRoundH.clue2En(kind, w), AsaHomeLifeRoundH.hintEn(kind, w))
            assertTrue(texts.all { it.isNotEmpty() } && textsEn.all { it.isNotEmpty() }, "$kind/$fav: all three texts")
            assertEquals(3, texts.toSet().size, "$kind/$fav: clue, clue2 and hint are distinct")
            assertEquals(3, textsEn.toSet().size, "$kind/$fav: ... in English too")
            for (x in texts) assertFalse(x.lowercase().contains(t.name.lowercase()), "$kind/$fav: '$x' names the answer")
            for (x in textsEn) {
                val words = t.nameEn.lowercase().split(" ").filter { it.length > 3 }
                assertTrue(words.none { x.lowercase().contains(it) }, "$kind/$fav: '$x' names the answer (${t.nameEn})")
            }
            for (x in texts + textsEn) assertTrue(furniture.none { x.lowercase().contains(it) }, "$kind/$fav: '$x' points at furniture the room may not have")
            assertTrue(fav in menu)
        }
        // the old chicken line gave the answer away in English
        assertFalse(AsaHomeLifeRoundL.CLUE_EN.getValue("chicken").contains("chicken"))
    }

    @Test
    fun p3_9_rabbitAndBird_menusAreSpeciesPlausible() {
        assertEquals(listOf("carrot", "lettuce", "berry"), AsaHomeLifeRoundH.MENU["rabbit"])
        assertEquals(listOf("millet", "seed", "berry"), AsaHomeLifeRoundH.MENU["bird"])
        assertTrue(AsaHomeLifeRoundH.MENU.values.flatten().all { AsaHomeLifeRoundH.treat(it) != null }, "every menu item has a name")
        assertTrue(AsaHomeLifeRoundH.MENU.keys.all { it in AsaHomeLifeRoundH.GUEST_WORD })
    }

    private fun findKey(e: kotlinx.serialization.json.JsonElement, k: String): kotlinx.serialization.json.JsonObject? = when (e) {
        is kotlinx.serialization.json.JsonObject -> (e[k] as? kotlinx.serialization.json.JsonObject) ?: e.values.firstNotNullOfOrNull { findKey(it, k) }
        is kotlinx.serialization.json.JsonArray -> e.firstNotNullOfOrNull { findKey(it, k) }
        else -> null
    }

    // ---------------------------------------------------------------- P2 6: a payoff that grants nothing new says so
    @Test
    fun p2_6_secondSpecies_levelPayoff_hasItsOwnLine() = runBlocking<Unit> {
        val l = life()
        fixture.epochMillis = at(LocalDate(2026, 12, 2), 9)
        l.localSet("u", "guests", "cat", "")
        val r1 = l.localSet("u", "guestPlay", "cat", "great|1|1")
        assertTrue(r1.line!!.contains("giữ lại quả bóng len"), r1.line.toString())
        l.localSet("u", "guests", "rabbit", "")
        val r2 = l.localSet("u", "guestPlay", "rabbit", "great|1|1")
        assertTrue(r2.line!!.contains("Asa có rồi") && !r2.line!!.contains("giữ lại quả bóng len"), "no claim of a new keepsake: ${r2.line}")
        assertEquals(AsaHomeLifeRoundK.LEVEL_PAYOFFS.size, AsaHomeLifeRoundL.PAYOFF_AGAIN.size)
    }

    // ---------------------------------------------------------------- P2 7: cook progress + the next tea reward
    @Test
    fun p2_7_cookStreak_isProgressTowardTheNextDish_noAliveReset_teaNextNamed() = runBlocking<Unit> {
        val l = life()
        for (d in listOf(0, 2, 7, 20)) { fixture.epochMillis = at(LocalDate(2026, 12, 1 + d), 12); l.care("u", "cook", quality = "perfect") }
        fixture.epochMillis = at(LocalDate(2026, 12, 30), 12)   // 9 days after the last cook
        val sk = findKey(l.snapshot("u"), "skills")!!
        assertEquals(4, sk["cookRun"]!!.jsonPrimitive.int)
        assertEquals(1, sk["cookStreak"]!!.jsonPrimitive.int, "4 % 3 = 1 toward the next dish, not reset by the gap")
        assertEquals(AsaHomeLifeRoundJ.COOK_STREAK_STEP, sk["cookStep"]!!.jsonPrimitive.int)
        assertEquals(AsaHomeLifeRoundJ.SKILL_KEEPSAKES[0].name, sk["teaNextName"]!!.jsonPrimitive.content)
    }

    // ---------------------------------------------------------------- P3 10: a repeated project's own reward
    @Test
    fun p3_10_aRepeatedProject_givesItsVariantKeepsake() = runBlocking<Unit> {
        val mo = "2026-12"
        val pj = AsaHomeLifeRoundJ.projectFor(mo)
        val variant = AsaHomeLifeRoundL.PROJECT_VARIANTS[pj.id]!!
        val l = seeded(LifeState(keepsakes = mapOf(pj.keepsake.id to "2025-12-20"), projectPoints = mapOf(mo to AsaHomeLifeRoundJ.STAGE_AT.last() - 1)))
        fixture.epochMillis = at(LocalDate(2026, 12, 15), 10)
        l.care("u", "tea", quality = "good")
        val p = l.snapshot("u")["project"]!!.jsonObject
        assertEquals(true, p["done"]!!.jsonPrimitive.content.toBoolean(), "the project finished")
        assertEquals(variant.id, p["keepsake"]!!.jsonPrimitive.content, "the repeat gives ${variant.id}, not the one already on the shelf")
        assertTrue(AsaHomeLifeContent.KEEPSAKES.any { it.id == variant.id })
    }

    // ---------------------------------------------------------------- P3 11: one EN stamp name per VI name
    @Test
    fun p3_11_stampNames_mapOneToOne() {
        val metrics = listOf("kinds", "visits", "fav", "tea_perfect", "read_days", "decorate", "photo_guests")
        val pairs = metrics.flatMap { m -> (1..52).map { w -> "2026-W${w.toString().padStart(2, '0')}" }.map { w -> AsaHomeLifeRoundJ.stampName(m, w) to AsaHomeLifeRoundJ.stampNameEn(m, w) } }.toSet()
        val byEn = pairs.groupBy({ it.second }, { it.first }).mapValues { it.value.toSet() }
        val byVi = pairs.groupBy({ it.first }, { it.second }).mapValues { it.value.toSet() }
        assertTrue(byEn.values.all { it.size == 1 }, "each English name has one Vietnamese name: $byEn")
        assertTrue(byVi.values.all { it.size == 1 }, "and the other way round: $byVi")
    }
}
