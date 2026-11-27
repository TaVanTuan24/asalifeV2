package io.github.tavantuan24.asalife.asahome.life

import io.github.tavantuan24.asalife.asahome.AsaHomeFeature
import io.github.tavantuan24.asalife.asahome.bridge.AsaHomeHostSession
import io.github.tavantuan24.asalife.asahome.bridge.AsaHomeLifeWire
import io.github.tavantuan24.asalife.asahome.catalog.AsaHomeCatalog
import io.github.tavantuan24.asalife.asahome.projects.UnlockRules
import io.github.tavantuan24.asalife.asahome.projects.ProgressionSnapshot
import io.github.tavantuan24.asalife.asahome.projects.UnlockRequirement
import io.github.tavantuan24.asalife.data.local.FileDatabaseFixture
import io.github.tavantuan24.asalife.data.repository.RoomWalletRepository
import io.github.tavantuan24.asalife.data.repository.seededDatabase
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.runBlocking
import kotlinx.datetime.LocalDate
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.boolean
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Round J (+ game 7.3 / tech 7.6 reviews): Tết chain, Asa's monthly project, story cycle 2, moment dates, skills, rain bonus, gates, wire cap. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], manifest = Config.NONE)
class AsaHomeReviewRoundJTest {
    private val fixture = FileDatabaseFixture()
    private val hour = 3_600_000L
    private val day = 24 * hour
    private val monday = 1_795_996_800_000L // Monday 2026-11-30 00:00 UTC

    @After
    fun tearDown() = fixture.close()

    private val paid = mutableMapOf<String, Long>()
    private val granted = mutableListOf<Pair<String, String>>()
    private fun life(store: InMemoryAsaHomeLifeStore = InMemoryAsaHomeLifeStore()) =
        AsaHomeLife(store, fixture.time, grant = { _, key, amount, _ -> if (key in paid) false else { paid[key] = amount; true } }, granted = { it in paid },
            grantFurniture = { _, g, f -> granted += g to f; true })

    private fun at(date: LocalDate, h: Int = 10): Long = date.toEpochDays().toLong() * day + h * hour
    private fun seeded(state: LifeState) = InMemoryAsaHomeLifeStore(Json.encodeToString(LifeFile.serializer(), LifeFile(users = mapOf("u" to state))))

    // ---------------------------------------------------------------- 1. Tết
    @Test
    fun tet_windowTrayVaseLixiChoice_rewardsOnce() = runBlocking<Unit> {
        val tet = LocalDate.parse(AsaHomeLifeRoundF.TET_DATES.first { LocalDate.parse(it) > LocalDate(2026, 11, 30) })
        assertNull(AsaHomeLifeRoundJ.tetOffset(LocalDate.fromEpochDays(tet.toEpochDays() - 11)), "11 days before: not yet")
        assertEquals(-10, AsaHomeLifeRoundJ.tetOffset(LocalDate.fromEpochDays(tet.toEpochDays() - 10)))
        assertEquals(2, AsaHomeLifeRoundJ.tetOffset(LocalDate.fromEpochDays(tet.toEpochDays() + 2)), "through mùng 3")
        assertNull(AsaHomeLifeRoundJ.tetOffset(LocalDate.fromEpochDays(tet.toEpochDays() + 3)))
        assertEquals("Mùng 1", AsaHomeLifeRoundJ.lunarLabel(0))
        val l = life()
        fixture.epochMillis = at(LocalDate.fromEpochDays(tet.toEpochDays() - 12))
        assertEquals("not_season", l.localSet("u", "tet", "tray", "").reason)
        assertNull(l.snapshot("u")["tet"], "no Tết block outside the chain")
        // 7 days of fruit, one a day
        for (i in 0 until 8) {
            fixture.epochMillis = at(LocalDate.fromEpochDays(tet.toEpochDays() - 9 + i))
            val r = l.localSet("u", "tet", "tray", "")
            if (i < AsaHomeLifeRoundJ.TRAY_MAX) {
                assertEquals("tet_tray", r.kind, "day $i"); assertEquals(i + 1, r.chapter)
                assertTrue(r.line!!.startsWith(AsaHomeLifeRoundJ.FRUITS[i].line))
                assertEquals("tray_today", l.localSet("u", "tet", "tray", "").reason, "one fruit a day")
            } else assertEquals("full", r.reason)
        }
        val snap = l.snapshot("u")["tet"]!!.jsonObject
        assertTrue(snap["active"]!!.jsonPrimitive.boolean)
        assertEquals(AsaHomeLifeRoundJ.TRAY_MAX, snap["fruits"]!!.jsonPrimitive.int)
        assertTrue(snap["fruits"]!!.jsonPrimitive.int >= snap["full"]!!.jsonPrimitive.int, "a full tray")
        // the vase is placed on a cell
        assertEquals("bad_cell", l.localSet("u", "tet", "vase", "x").reason)
        assertEquals("tet_vase", l.localSet("u", "tet", "vase", "3,4").kind)
        assertEquals("3,4", l.snapshot("u")["tet"]!!.jsonObject["vase"]!!.jsonPrimitive.content)
        // lì xì waits for mùng 1
        assertEquals("not_yet", l.localSet("u", "tet", "lixi", "1").reason)
        assertEquals("not_yet", l.localSet("u", "tet", "choice", "0").reason)
        fixture.epochMillis = at(tet)
        val tetSnap = l.snapshot("u")["tet"]!!.jsonObject
        assertTrue(tetSnap["lixiOpen"]!!.jsonPrimitive.boolean)
        assertEquals(3, tetSnap["envelopes"]!!.jsonArray.size)
        val x = l.localSet("u", "tet", "lixi", "1")
        assertEquals("tet_lixi", x.kind); assertTrue(x.big, "delight")
        val bonus = AsaHomeLifeRoundK.TRAY_LIXI_BONUS   // round K: the tray is full -> the lì xì is bigger
        assertTrue(x.coins in AsaHomeLifeRoundJ.LIXI_COINS_MIN + bonus until AsaHomeLifeRoundJ.LIXI_COINS_MIN + AsaHomeLifeRoundJ.LIXI_COINS_SPAN + bonus)
        assertEquals(AsaHomeLifeRoundJ.ENVELOPES[1].line, x.line)
        assertTrue(AsaHomeLifeRoundJ.TET_KEEPSAKE.id in x.justKeepsakes || AsaHomeLifeRoundJ.TET_KEEPSAKE.id in l.snapshot("u")["keepsakes"]!!.jsonArray.filter { it.jsonObject["date"] != null }.map { it.jsonObject["id"]!!.jsonPrimitive.content })
        assertEquals("picked", l.localSet("u", "tet", "lixi", "0").reason, "once a year")
        val sentences = AsaHomeLifeRoundJ.TET_CHAPTER.split(". ", "! ", "? ").size
        assertTrue(sentences in 3..5, "a 3-5 sentence chapter ($sentences)")
        val c = l.localSet("u", "tet", "choice", "1")
        assertEquals("tet_choice", c.kind); assertEquals(AsaHomeLifeRoundJ.TET_ECHO[1], c.line)
        assertEquals("chosen", l.localSet("u", "tet", "choice", "0").reason)
        val ch = l.snapshot("u")["tet"]!!.jsonObject["chapter"]!!.jsonObject
        assertEquals(1, ch["picked"]!!.jsonPrimitive.int)
        // lines by phase
        assertTrue(AsaHomeLifeRoundJ.tetLines(-5).isNotEmpty() && AsaHomeLifeRoundJ.tetLines(-1).isNotEmpty() && AsaHomeLifeRoundJ.tetLines(1).isNotEmpty())
    }

    // ---------------------------------------------------------------- 2. Asa's project
    @Test
    fun project_rotatesMonthly_stagesFromCare_dailyCap_doneKeepsake() = runBlocking<Unit> {
        assertEquals(3, (0 until 3).map { AsaHomeLifeRoundJ.projectFor("2026-${(it + 1).toString().padStart(2, '0')}").id }.toSet().size)
        AsaHomeLifeRoundJ.PROJECTS.forEach { p -> assertTrue(p.stages.size in 4..5, "${p.id}: 4-5 stages") }
        // review round K: Asa's own work slots carry it, care is a bonus
        val l = life()
        val start = LocalDate(2026, 12, 1)
        var done = false
        var moves = 0
        for (d in 0 until 20) {   // round M: 80 points at 4 a day
            val day0 = LocalDate.fromEpochDays(start.toEpochDays() + d)
            for (h in AsaHomeLifeRoundJ.WORK_HOURS) {
                fixture.epochMillis = at(day0, h)
                val r = l.localSet("u", "project", "work", "$h")
                if (r.project?.startsWith("stage:") == true || r.project == "done") moves++
                if (r.project == "done") { done = true; assertTrue(r.big, "completion plays delight") }
            }
            fixture.epochMillis = at(day0, 21)
            val r = l.care("u", "sit")
            if (r.project?.startsWith("stage:") == true || r.project == "done") moves++
            if (r.project == "done") done = true
            val p = l.snapshot("u")["project"]!!.jsonObject
            assertTrue(p["points"]!!.jsonPrimitive.int <= (d + 1) * AsaHomeLifeRoundJ.PROJECT_PER_DAY, "capped per day")
        }
        assertTrue(done, "80 points at 4 a day (round M pace)")
        assertEquals(AsaHomeLifeRoundJ.STAGE_AT.size - 1, moves, "3 stage moves + done (stage 1 shows from the start)")
        val p = l.snapshot("u")["project"]!!.jsonObject
        assertTrue(p["done"]!!.jsonPrimitive.boolean)
        val proj = AsaHomeLifeRoundJ.projectFor("2026-12")
        assertEquals(proj.id, p["id"]!!.jsonPrimitive.content)
        assertEquals(proj.closing, p["closing"]!!.jsonPrimitive.content)
        assertTrue(l.snapshot("u")["keepsakes"]!!.jsonArray.any { it.jsonObject["id"]!!.jsonPrimitive.content == proj.keepsake.id && it.jsonObject["date"] != null })
    }

    // ---------------------------------------------------------------- 3. story cycle 2
    @Test
    fun cycle2_epilogueRemembersOwnAndCrossStoryChoices() = runBlocking<Unit> {
        val e = AsaHomeLifeRoundJ.EPILOGUES["teapot"]!!
        val st = LifeState(
            stories = AsaHomeLifeContent.STORIES.associate { it.id to LifeStory(read = AsaHomeLifeContent.QUEST_CHAPTERS, rewarded = true, doneDate = "2026-11-01", cycle = 0) } +
                ("teapot" to LifeStory(cycle = 1)),
            storyId = "teapot",
            storyChoice = mapOf("teapot" to 1),
            flags = mapOf(AsaHomeLifeRoundJ.storyFlag(e.crossFrom, 0) to true),
        )
        assertEquals(AsaHomeLifeContent.STORIES.size, AsaHomeLifeRoundJ.EPILOGUES.size, "every story has an epilogue")
        val l = life(seeded(st))
        fixture.epochMillis = monday + 10 * hour
        val q0 = l.snapshot("u")["quest"]!!.jsonObject
        assertTrue(q0["epilogue"]!!.jsonPrimitive.boolean)
        assertEquals(AsaHomeLifeRoundJ.EPILOGUE_CHAPTERS, q0["total"]!!.jsonPrimitive.int, "an epilogue, not the 7 again")
        l.care("u", "sit")   // a care earns today's chapter
        val r = l.readChapter("u")
        assertTrue(r.accepted, r.reason.toString())
        val q = l.snapshot("u")["quest"]!!.jsonObject
        val ep = q["finished"]!!.jsonArray.map { it.jsonObject }.first { it["id"]!!.jsonPrimitive.content == "teapot" }["epilogue"]!!.jsonObject
        val text = ep["text"]!!.jsonPrimitive.content
        assertTrue(ep["title"]!!.jsonPrimitive.content.endsWith(AsaHomeLifeRoundK.subject(e.title)), "round K: retitled by elapsed time")
        assertTrue(text.contains(e.own[1]), "own pick 1 remembered: $text")
        assertTrue(text.contains(e.cross[0]), "cross-story flag remembered: $text")
        assertTrue(AsaHomeLifeRoundJ.storyFlag("a#b", 1) == "story_a_b_1")
        // a story choice sets the cross flag
        val store = InMemoryAsaHomeLifeStore()
        val l2 = life(store)
        fixture.epochMillis = monday + 10 * hour
        val sid = l2.snapshot("u")["quest"]!!.jsonObject["story"]!!.jsonPrimitive.content
        l2.storyChoice("u", sid, 0)
        val saved = Json { ignoreUnknownKeys = true }.decodeFromString(LifeFile.serializer(), store.text!!).users["u"]!!
        assertEquals(true, saved.flags[AsaHomeLifeRoundJ.storyFlag(sid, 0)], "choices carry across stories as flags")
    }

    // ---------------------------------------------------------------- G1 moments
    @Test
    fun g1_momentDatesStored_oneRule_andTheirLines() = runBlocking<Unit> {
        assertEquals(6, AsaHomeLifeRoundJ.MOMENT_LINES.size)
        AsaHomeLifeRoundJ.MOMENT_LINES.values.forEach { assertEquals(3, it.size) }
        val l = life(seeded(LifeState(guestVisits = mapOf("cat" to 2), guests = mapOf("cat" to "2026-11-01"))))
        fixture.epochMillis = monday + 9 * hour
        l.localSet("u", "guests", "cat", "")
        val g = l.localSet("u", "guestPlay", "cat", "great")
        val list = l.snapshot("u")["treats"]!!.jsonArray.map { it.jsonObject }.first { it["kind"]!!.jsonPrimitive.content == "cat" }["momentList"]!!.jsonArray.map { it.jsonObject }
        assertEquals(3, list.size)
        val first = list.first()
        assertTrue(first["got"]!!.jsonPrimitive.boolean, list.toString())
        assertEquals("2026-11-30", first["date"]!!.jsonPrimitive.content, "the real date")
        assertFalse(list[1]["got"]!!.jsonPrimitive.boolean)
        assertNull(list[1]["date"], "no date before it is earned")
        assertEquals(AsaHomeLifeRoundJ.MOMENT_LINES["cat"]!![0], first["line"]!!.jsonPrimitive.content)
        assertTrue(g.accepted)
    }

    // ---------------------------------------------------------------- G2 weekly
    @Test
    fun g2_setsRotateAfterWeek4_stampsHaveNames() {
        assertEquals(AsaHomeLifeRoundJ.SETS[0].pieces[0], AsaHomeLifeRoundJ.pieceFor(0))
        assertEquals(AsaHomeLifeRoundJ.SETS[1].pieces[0], AsaHomeLifeRoundJ.pieceFor(4), "week 5: the tea corner")
        assertEquals(AsaHomeLifeRoundJ.SETS[2].pieces[3], AsaHomeLifeRoundJ.pieceFor(11), "then the rain nook")
        AsaHomeLifeRoundJ.SETS.flatMap { it.pieces }.forEach { assertNotNull(AsaHomeCatalog.default.furniture(it), "$it is real furniture") }
        assertTrue(AsaHomeLifeRoundJ.stampName("read_days", "2026-W49").startsWith("Tem "))
        assertEquals("Tem tuần", AsaHomeLifeRoundJ.stampName("nope", "2026-W49"))
    }

    // ---------------------------------------------------------------- G3 skills
    @Test
    fun g3_perfectTeasUnlock_cookStreakAddsDish_playGrowsWithVisits() = runBlocking<Unit> {
        val l = life()
        var t = monday + 8 * hour
        repeat(AsaHomeLifeRoundJ.TEA_CARD_AT) { fixture.epochMillis = t; val r = l.care("u", "tea", quality = "perfect"); assertTrue(r.big, "a perfect tea plays delight"); t += 3 * hour }
        val ks = l.snapshot("u")["keepsakes"]!!.jsonArray.filter { it.jsonObject["date"] != null }.map { it.jsonObject["id"]!!.jsonPrimitive.content }
        assertTrue("card_tea_lotus" in ks); assertFalse("tea_set_porcelain" in ks)
        assertEquals(AsaHomeLifeRoundJ.TEA_CARD_AT, l.snapshot("u")["skills"]!!.jsonObject["teaPerfect"]!!.jsonPrimitive.int)
        // 3 perfect cooks on 3 different days (round K: gaps are fine) -> a dish
        val c = life()
        var line: String? = null
        for (d in 0 until AsaHomeLifeRoundJ.COOK_STREAK_STEP) {
            fixture.epochMillis = monday + d * 2 * day + 12 * hour
            line = c.care("u", "cook", quality = "perfect").line
        }
        assertEquals(AsaHomeLifeRoundJ.DISHES[0].line, line)
        assertEquals(1, c.snapshot("u")["skills"]!!.jsonObject["dishes"]!!.jsonArray.size)
        assertEquals(listOf(0, 1, 2), listOf(4, 5, 10).map { AsaHomeLifeRoundJ.playLevel(it) })
    }

    // ---------------------------------------------------------------- G4 favourite + rain
    @Test
    fun g4_favouriteRerollsDaily_sniffPointsAtIt_rainCatAndFrog() = runBlocking<Unit> {
        val days = (0 until 14).map { LocalDate.fromEpochDays(LocalDate(2026, 11, 30).toEpochDays() + it).toString() }
        assertTrue(days.map { AsaHomeLifeRoundH.favorite("cat", it) }.toSet().size >= 2, "re-rolls by day")
        val l = life()
        fixture.epochMillis = monday + 9 * hour
        l.localSet("u", "guests", "cat", "")
        val tr = l.snapshot("u")["treats"]!!.jsonArray.map { it.jsonObject }.first { it["kind"]!!.jsonPrimitive.content == "cat" }
        val opts = AsaHomeLifeRoundH.MENU["cat"]!!
        assertEquals(AsaHomeLifeRoundH.favorite("cat", "2026-11-30"), opts[tr["sniff"]!!.jsonPrimitive.int])
        // a rainy day: cat moment + frog once
        val rainDay = (0 until 120).map { LocalDate.fromEpochDays(LocalDate(2026, 12, 1).toEpochDays() + it) }.first { AsaHomeLifeExtras.weatherFor(it.toString()) == AsaHomeLifeExtras.RAIN }
        val dry = (0 until 120).map { LocalDate.fromEpochDays(LocalDate(2026, 12, 1).toEpochDays() + it) }.first { AsaHomeLifeExtras.weatherFor(it.toString()) != AsaHomeLifeExtras.RAIN }
        val r = life()
        fixture.epochMillis = at(dry)
        assertEquals("not_raining", r.localSet("u", "rainVisit", "frog", "").reason)
        assertNull(r.snapshot("u")["rainVisitor"])
        fixture.epochMillis = at(rainDay)
        assertNotNull(r.snapshot("u")["rainVisitor"])
        val cat = r.localSet("u", "guests", "cat", "")
        assertEquals("rain_moment", cat.kind); assertEquals(AsaHomeLifeRoundJ.RAIN_CAT_LINE, cat.line)
        val f = r.localSet("u", "rainVisit", "frog", "")
        assertEquals("rain_visit", f.kind); assertEquals(AsaHomeLifeRoundJ.FROG_LINE, f.line)
        assertEquals("seen_today", r.localSet("u", "rainVisit", "frog", "").reason)
    }

    // ---------------------------------------------------------------- G5 gates
    @Test
    fun g5_activeDaysGates_legacyStreakKeepsWhatWasMet() {
        val reqs = AsaHomeCatalog.projects.flatMap { it.requirements }
        assertTrue(reqs.none { it is UnlockRequirement.StreakDays }, "no streak gates left")
        val villa = reqs.filterIsInstance<UnlockRequirement.ActiveDays>().first { it.days == io.github.tavantuan24.asalife.asahome.economy.AsaHomePrices.Gates.VILLA_POOL_DAYS }
        assertTrue(villa.days >= villa.legacyStreak * 3 / 2, "about 1.5x the old streak")
        val req = listOf(villa)
        assertFalse(UnlockRules.isUnlocked(req, ProgressionSnapshot(activeDays = 15, longestStreakDays = 10)))
        assertTrue(UnlockRules.isUnlocked(req, ProgressionSnapshot(activeDays = 15, longestStreakDays = villa.legacyStreak)), "migrated: an old streak keeps its room")
        assertTrue(UnlockRules.isUnlocked(req, ProgressionSnapshot(activeDays = villa.days, longestStreakDays = 0)), "days apart count now")
    }

    // ---------------------------------------------------------------- T3 presence
    @Test
    fun t3_presenceFollowsTheStay_acrossMidnight_visitsCappedPerDay() = runBlocking<Unit> {
        val store = InMemoryAsaHomeLifeStore()
        val l = life(store)
        fixture.epochMillis = monday - 60_000L   // Sunday 23:59
        l.localSet("u", "guests", "cat", "2026-11-29|cat-1")
        fixture.epochMillis = monday + 30 * 60_000L   // Monday 00:30, same stay
        assertTrue(l.localSet("u", "guestPlay", "cat", "good").accepted, "a 23:59 arrival is still here")
        fixture.epochMillis = monday + 5 * hour
        assertEquals("not_here", l.localSet("u", "treat", "cat", "fish").reason, "the stay ended")
        // re-sent arrivals do not inflate visits
        fixture.epochMillis = monday + 9 * hour
        repeat(6) { l.localSet("u", "guests", "puppy", "2026-11-30|p-$it") }
        repeat(3) { l.localSet("u", "guests", "puppy", "2026-11-30|p-5") }
        val s = Json { ignoreUnknownKeys = true }.decodeFromString(LifeFile.serializer(), store.text!!).users["u"]!!
        assertTrue(s.seenVisits.count { it == "2026-11-30|puppy" } <= AsaHomeLifeExtras.COUNTED_VISITS_PER_DAY)
    }

    // ---------------------------------------------------------------- T2 / T4 wire cap
    private suspend fun session(state: LifeState? = null): AsaHomeHostSession {
        val (db, uid) = fixture.seededDatabase()
        fixture.epochMillis = monday + 10 * hour
        val store = if (state == null) InMemoryAsaHomeLifeStore() else InMemoryAsaHomeLifeStore(Json.encodeToString(LifeFile.serializer(), LifeFile(users = mapOf(uid to state))))
        val feature = AsaHomeFeature.room(db, fixture.time, RoomWalletRepository(db), starterFurniture = false, lifeStore = store) { uid }
        feature.ensureReady()
        return feature.hostSession()
    }

    @Test
    fun t4_overCapLifeIsTrimmed_notAnError_andTrimIsDeterministic() = runBlocking<Unit> {
        val s = session()
        s.onEngineMessage("engine.ready", "r1", JsonObject(emptyMap()))
        val fat = buildJsonObject {
            put("keep", "x")
            put("history", JsonArray((0 until 4000).map { JsonPrimitive("entry $it ${"y".repeat(80)}") }))
        }
        val m = s.lifeMessage(fat, JsonPrimitive(5L), "rs9")
        assertEquals("scene.life", m.type, "trimmed, not life_too_big")
        assertEquals("rs9", m.replyTo)
        val life = m.payload["life"]!!.jsonObject
        assertTrue(life["trimmed"]!!.jsonPrimitive.boolean)
        assertEquals(AsaHomeLifeWire.TRIM_LIST, life["history"]!!.jsonArray.size)
        assertEquals(4000 - AsaHomeLifeWire.TRIM_LIST, life["historyTrimmed"]!!.jsonPrimitive.int)
        assertEquals(1, s.lifeTrims)
        assertEquals(AsaHomeLifeWire.trim(fat), AsaHomeLifeWire.trim(fat))
        assertTrue(AsaHomeLifeWire.wireChars(m) <= AsaHomeHostSession.MAX_WIRE_CHARS)
    }

    @Test
    fun t2_t4_maxedLifeState_lifeUpdateStaysUnderTheCap() = runBlocking<Unit> {
        val d = "2026-11-30"
        val kinds = AsaHomeLifeRoundG.SIX_KINDS
        val maxed = LifeState(
            keepsakes = AsaHomeLifeContent.KEEPSAKES.associate { it.id to d },
            stories = AsaHomeLifeContent.STORIES.associate { it.id to LifeStory(read = AsaHomeLifeContent.QUEST_CHAPTERS, rewarded = true, doneDate = d, cycle = 2) },
            storyChoice = AsaHomeLifeContent.STORIES.associate { it.id to 1 },
            flags = AsaHomeLifeContent.STORIES.flatMap { listOf(AsaHomeLifeRoundJ.storyFlag(it.id, 0), AsaHomeLifeRoundJ.storyFlag(it.id, 1)) }.associateWith { true },
            pages = AsaHomeLifeExtras.SECRET_PAGES.associate { it.id to d },
            souvenirs = AsaHomeLifeExtras.GUESTS.flatMap { g -> g.souvenirs.map { LifeSouvenir(g.kind, it.id, d) } },
            guests = kinds.associateWith { d }, guestVisits = kinds.associateWith { 500 },
            playGreats = kinds.associateWith { 300 },
            momentDates = kinds.flatMap { k -> (1..3).map { "$k|$it" } }.associateWith { d },
            seenVisits = (0 until 14).flatMap { i -> kinds.map { "2026-11-${(30 - i).toString().padStart(2, '0')}|$it" } },
            fed = kinds.map { "$d|$it" },
            tetDays = mapOf("tet|2027" to (0 until 7).map { "2027-02-0$it" }),
            dishes = AsaHomeLifeRoundJ.DISHES.map { it.id },
            perfectCount = mapOf("tea" to 999, "cook" to 999),
            weekDone = (1..52).associate { "2026-W${it.toString().padStart(2, '0')}" to "read_days" },
            photos = (0 until AsaHomeLife.MAX_PHOTOS).map { LifePhoto("moment_cat_${it}_0123456789abcdef", d, "moment") },
            ops = (0 until AsaHomeLife.MAX_OPS).map { LifeOp("op-$it-0123456789abcdef", "{\"accepted\":true,\"line\":\"${"x".repeat(200)}\"}") },
        )
        val s = session(maxed)
        s.onEngineMessage("engine.ready", "r1", JsonObject(emptyMap()))
        val full = s.lastLifeSent!!
        val chars = full.toString().length
        assertTrue(chars < AsaHomeHostSession.MAX_WIRE_CHARS, "a maxed life fits ($chars chars)")
        val out = s.onEngineMessage("event.ui", "c1", buildJsonObject { put("action", "CARE"); put("kind", "tea") })
        out.forEach { assertTrue(AsaHomeLifeWire.wireChars(it) <= AsaHomeHostSession.MAX_WIRE_CHARS, "${it.type} under the cap") }
        assertEquals(0, s.lifeTooBigUpdates)
    }

    // ---------------------------------------------------------------- TECH soak: a long life stays bounded
    @Test
    fun soak_yearOfVisitsCaresAndPlay_lifeStateStaysBounded() = runBlocking<Unit> {
        val store = InMemoryAsaHomeLifeStore()
        val l = life(store)
        val kinds = AsaHomeLifeRoundG.SIX_KINDS
        val json = Json { ignoreUnknownKeys = true }
        fun state() = json.decodeFromString(LifeFile.serializer(), store.text!!).users["u"]!!
        val marks = mutableMapOf<Int, Pair<Int, Int>>()   // day -> (state chars, seen + fed list sizes)
        val start = LocalDate(2026, 11, 30)
        for (dIdx in 0 until 400) {
            val date = LocalDate.fromEpochDays(start.toEpochDays() + dIdx)
            fixture.epochMillis = at(date, 9)
            for (v in 0 until 4) {
                val k = kinds[(dIdx + v) % kinds.size]
                fixture.epochMillis = at(date, 9 + v * 3)
                l.localSet("u", "guests", k, "$date|$k-$dIdx-$v")
                l.localSet("u", "guestPlay", k, "great")
                l.localSet("u", "treat", k, "fish")
                l.pet("u", k)
            }
            l.care("u", listOf("tea", "read", "sit", "teddy")[dIdx % 4], raining = dIdx % 3 == 0, quality = "perfect")
            l.readChapter("u")
            if (dIdx == 99 || dIdx == 199 || dIdx == 399) {
                val s = state()
                marks[dIdx] = store.text!!.length to (s.seenVisits.size + s.fed.size + s.treatTries.size)   // round M: + the riddle retries (7-day window)
            }
        }
        val (c100, l100) = marks.getValue(99)
        val (c200, l200) = marks.getValue(199)
        val (c400, l400) = marks.getValue(399)
        assertTrue(l400 <= l200 + 8 && l200 <= l100 + 8, "the per-visit lists are windowed ($l100 -> $l200 -> $l400)")
        assertTrue(c400 <= 96 * 1024, "a year of play stays under 96 KB of state ($c400 chars)")
        assertTrue(c400 - c200 <= (c200 - c100) * 2 + 4096, "no list grows faster over time ($c100 -> $c200 -> $c400)")
        val snap = l.snapshot("u")
        assertTrue(snap.toString().length <= AsaHomeHostSession.MAX_WIRE_CHARS, "the year-old life still fits one life.update")
    }
}
