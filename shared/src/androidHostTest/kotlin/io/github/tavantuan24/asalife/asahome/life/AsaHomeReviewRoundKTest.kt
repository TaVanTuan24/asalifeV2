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

/** Review round K (game 7.5): Asa's own project slots, longevity, play depth, menus, Tết, cook days, stamps. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], manifest = Config.NONE)
class AsaHomeReviewRoundKTest {
    private val fixture = FileDatabaseFixture()
    private val hour = 3_600_000L
    private val day = 24 * hour

    @After
    fun tearDown() = fixture.close()

    private val paid = mutableMapOf<String, Long>()
    private fun life(store: InMemoryAsaHomeLifeStore = InMemoryAsaHomeLifeStore()) =
        AsaHomeLife(store, fixture.time, grant = { _, key, amount, _ -> if (key in paid) false else { paid[key] = amount; true } }, granted = { it in paid },
            grantFurniture = { _, _, _ -> true })
    private fun at(date: LocalDate, h: Int = 10): Long = date.toEpochDays().toLong() * day + h * hour
    private fun seeded(state: LifeState) = InMemoryAsaHomeLifeStore(Json.encodeToString(LifeFile.serializer(), LifeFile(users = mapOf("u" to state))))
    private fun keepsakes(l: AsaHomeLife) = runBlocking { l.snapshot("u")["keepsakes"]!!.jsonArray.filter { it.jsonObject["date"] != null }.map { it.jsonObject["id"]!!.jsonPrimitive.content } }

    @Test
    fun p1_projectIsAsasOwn_slotOncePerDay_careBonus_status() = runBlocking<Unit> {
        val l = life()
        val d0 = LocalDate(2026, 12, 2)
        fixture.epochMillis = at(d0, 10)
        assertEquals("project_work", l.localSet("u", "project", "work", "10").kind)
        assertEquals(1, l.snapshot("u")["project"]!!.jsonObject["points"]!!.jsonPrimitive.int, "a point from Asa alone (no care)")
        assertEquals("slot_done", l.localSet("u", "project", "work", "10").reason, "one point per slot per day")
        assertEquals("not_a_slot", l.localSet("u", "project", "work", "11").reason)
        assertEquals("not_yet", l.localSet("u", "project", "work", "15").reason, "round L: not before 15:00")
        fixture.epochMillis = at(d0, 15)
        l.localSet("u", "project", "work", "15")
        l.care("u", "tea"); fixture.epochMillis = at(d0, 16); l.care("u", "read")
        val p = l.snapshot("u")["project"]!!.jsonObject
        assertEquals(3, p["points"]!!.jsonPrimitive.int, "2 slots + 1 care bonus (the second care adds nothing)")
        assertEquals(listOf(10, 15), p["worked"]!!.jsonArray.map { it.jsonPrimitive.int })
        assertEquals(0, p["careLeft"]!!.jsonPrimitive.int)
        assertEquals(AsaHomeLifeRoundK.status(p["id"]!!.jsonPrimitive.content), p["status"]!!.jsonPrimitive.content)
        assertTrue(p["status"]!!.jsonPrimitive.content.startsWith("Asa đang"))
        fixture.epochMillis = at(LocalDate(2026, 12, 3), 10)
        assertEquals("project_work", l.localSet("u", "project", "work", "10").kind, "the next day the slot is open again")
    }

    @Test
    fun p1_longevity_fourthProject_sixSets_epilogueTitlesAndCycles() = runBlocking<Unit> {
        assertEquals(AsaHomeLifeRoundJ.projectFor("2026-11").id, AsaHomeLifeRoundJ.PROJECTS[(2026 * 12 + 10).mod(3)].id, "earlier months keep their project")
        assertEquals(4, (1..4).map { AsaHomeLifeRoundJ.projectFor("2027-0$it").id }.toSet().size, "from 2027 four projects rotate")
        assertTrue(AsaHomeLifeRoundJ.PROJECT_KEEPSAKES.any { it.id == "proj_cranes" })
        assertEquals(6, (0 until 24).map { AsaHomeLifeRoundJ.setFor(it).id }.toSet().size, "six sets before one repeats")
        assertEquals(24, (0 until 24).map { AsaHomeLifeRoundJ.pieceFor(it) }.toSet().size, "24 different pieces")
        AsaHomeLifeRoundJ.ALL_SETS.flatMap { it.pieces }.forEach { assertNotNull(AsaHomeCatalog.default.furniture(it), "$it is real furniture") }
        assertEquals("Ít hôm sau", AsaHomeLifeRoundK.elapsedTitle(3)); assertEquals("3 tuần sau", AsaHomeLifeRoundK.elapsedTitle(21))
        assertEquals("2 tháng sau", AsaHomeLifeRoundK.elapsedTitle(61)); assertEquals("Một năm sau", AsaHomeLifeRoundK.elapsedTitle(400))
        // the title follows the real time since the story first ended
        val st = LifeState(
            stories = AsaHomeLifeContent.STORIES.associate { it.id to LifeStory(read = AsaHomeLifeContent.QUEST_CHAPTERS, rewarded = true, doneDate = "2026-10-01", cycle = 0) } +
                ("teapot" to LifeStory(read = 1, cycle = 1)),
            storyId = "garden", storyFirst = mapOf("teapot" to "2026-10-01"), storyFinished = mapOf("teapot" to "2026-10-01"),
        )
        val l = life(seeded(st))
        fixture.epochMillis = at(LocalDate(2026, 11, 30))
        val ep = l.snapshot("u")["quest"]!!.jsonObject["finished"]!!.jsonArray.map { it.jsonObject }.first { it["id"]!!.jsonPrimitive.content == "teapot" }["epilogue"]!!.jsonObject
        assertEquals("2 tháng sau: " + AsaHomeLifeRoundK.subject(AsaHomeLifeRoundJ.EPILOGUES["teapot"]!!.title), ep["title"]!!.jsonPrimitive.content)
        // cycle 3+: never the same text twice
        val base = AsaHomeLifeRoundJ.epilogueText("teapot", 0, 1)!!
        val texts = (2..13).map { c -> AsaHomeLifeRoundK.epilogueCycleText(base, c, LocalDate(2027, 1 + (c % 12), 10), if (c % 2 == 0) "cat" else "puppy") }
        assertEquals(texts.size, texts.toSet().size, "no epilogue repeats verbatim over 12 tellings")
        assertTrue(texts.none { it == base })
        assertEquals(base, AsaHomeLifeRoundK.epilogueCycleText(base, 1, LocalDate(2027, 1, 1), "cat"), "cycle 2 is round J's epilogue")
    }

    @Test
    fun p1_playRounds_streak_levelPayoffs() = runBlocking<Unit> {
        val l = life()
        fixture.epochMillis = at(LocalDate(2026, 12, 2), 9)
        l.localSet("u", "guests", "cat", "")
        val r1 = l.localSet("u", "guestPlay", "cat", "great|1|1")
        assertEquals("guest_play_great", r1.kind)
        assertTrue("play_lv0" in keepsakes(l), "the level-0 payoff")
        assertTrue(r1.line!!.contains("bóng len"), r1.line.toString())
        l.localSet("u", "guestPlay", "cat", "good|2|2")
        val r3 = l.localSet("u", "guestPlay", "cat", "good|3|3")
        assertTrue(r3.big && r3.line!!.contains("Ba vòng"), "3 good rounds: the streak pays (${r3.line})")
        assertTrue(AsaHomeLifeRoundK.STREAK_KEEPSAKE.id in keepsakes(l))
        assertEquals("played_enough", l.localSet("u", "guestPlay", "cat", "good|4|4").reason, "rounds stay inside PLAYS_PER_DAY")
        // a higher level has its own payoff
        val st = LifeState(guestVisits = mapOf("puppy" to 10))
        val l2 = life(seeded(st))
        l2.localSet("u", "guests", "puppy", "")
        assertTrue(l2.localSet("u", "guestPlay", "puppy", "great").line!!.contains("bạn thân"))
        assertTrue("play_lv2" in keepsakes(l2))
    }

    @Test
    fun p2_menusPlausible_riddlesFromBehaviour_cookDaysNoReset() = runBlocking<Unit> {
        val cat = AsaHomeLifeRoundH.MENU["cat"]!!
        assertTrue("millet" !in cat && "bone" !in cat && "fish" in cat, "$cat")
        AsaHomeLifeRoundH.MENU.values.flatten().forEach { assertNotNull(AsaHomeLifeRoundH.treat(it), it) }
        for (k in AsaHomeLifeRoundH.MENU.keys) for (dd in 1..9) {
            val d = "2026-12-0$dd"
            val fav = AsaHomeLifeRoundH.favorite(k, d)!!
            val r = AsaHomeLifeRoundH.riddle(k, d)
            assertTrue(r.startsWith("Hôm nay ") && r.contains(AsaHomeLifeRoundH.GUEST_WORD[k]!!) && !r.contains(AsaHomeLifeRoundH.treat(fav)!!.name), "$k $fav: $r")
        }
        val c = life()
        var line: String? = null
        for (d in listOf(0, 3, 9)) { fixture.epochMillis = at(LocalDate(2026, 12, 1 + d), 12); line = c.care("u", "cook", quality = "perfect").line }
        assertEquals(AsaHomeLifeRoundJ.DISHES[0].line, line, "3 different days with gaps")
    }

    @Test
    fun p2p3_tetTrayFull_pageAfterMung1_readsChoice_soonName_stamp() = runBlocking<Unit> {
        val tet = LocalDate.parse("2027-02-06")
        val l = life()
        for (i in 0 until AsaHomeLifeRoundJ.TRAY_FULL) {
            fixture.epochMillis = at(LocalDate.fromEpochDays(tet.toEpochDays() - 8 + i))
            val r = l.localSet("u", "tet", "tray", "")
            if (i == AsaHomeLifeRoundJ.TRAY_FULL - 1) assertTrue(r.big && r.line!!.contains(AsaHomeLifeRoundK.TRAY_FULL_LINE))
            l.arrive("u", emptySet())
        }
        assertTrue(AsaHomeLifeRoundK.TRAY_KEEPSAKE.id in keepsakes(l))
        val snap = l.snapshot("u")
        assertEquals(AsaHomeLifeRoundK.TET_SOON_NAME, snap["event"]!!.jsonObject["name"]!!.jsonPrimitive.content)
        assertTrue(snap["event"]!!.jsonObject["lines"]!!.jsonArray.none { it.jsonPrimitive.content.startsWith("Tết đến rồi") })
        assertTrue(snap["pages"]!!.jsonArray.none { it.jsonObject["id"]!!.jsonPrimitive.content == "p_ev_tet" }, "no Tết page before mùng 1")
        fixture.epochMillis = at(tet)
        l.arrive("u", emptySet())
        val x = l.localSet("u", "tet", "lixi", "0")
        assertTrue(x.coins >= AsaHomeLifeRoundJ.LIXI_COINS_MIN + AsaHomeLifeRoundK.TRAY_LIXI_BONUS, "the full tray adds to the lì xì")
        l.localSet("u", "tet", "choice", "1")
        val s2 = l.snapshot("u")
        assertEquals("Tết đến rồi", s2["event"]!!.jsonObject["name"]!!.jsonPrimitive.content)
        val pg = s2["pages"]!!.jsonArray.map { it.jsonObject }.first { it["id"]!!.jsonPrimitive.content == "p_ev_tet" }
        assertTrue(pg["date"]!!.jsonPrimitive.content >= tet.toString())
        assertTrue(pg["text"]!!.jsonPrimitive.content.contains(AsaHomeLifeRoundK.TET_PAGE_ECHO[1]), "the page reads the choice back")
        val wk = s2["weekly"]!!.jsonObject
        assertEquals(wk["stampName"]!!.jsonPrimitive.content, wk["stamp"]!!.jsonPrimitive.content, "one stamp name")
    }

    // ---------------------------------------------------------------- TECH P3 5: a trimmed base
    @Test
    fun t5_trimmedLife_doesNotResyncOnEveryAction() = runBlocking<Unit> {
        val d = "2026-11-30"
        val kinds = AsaHomeLifeRoundG.SIX_KINDS
        val big = LifeState(
            seenVisits = (0 until 14).flatMap { i -> kinds.map { "2026-11-${(30 - i).toString().padStart(2, '0')}|$it" } },
            photos = (0 until AsaHomeLife.MAX_PHOTOS).map { LifePhoto("moment_cat_${it}_0123456789abcdef", d, "moment") },
            ops = (0 until AsaHomeLife.MAX_OPS).map { LifeOp("op-$it-0123456789abcdef", "{\"accepted\":true,\"line\":\"${"x".repeat(200)}\"}") },
        )
        val (db, uid) = fixture.seededDatabase()
        fixture.epochMillis = at(LocalDate(2026, 11, 30), 10)
        val store = InMemoryAsaHomeLifeStore(Json.encodeToString(LifeFile.serializer(), LifeFile(users = mapOf(uid to big))))
        val feature = AsaHomeFeature.room(db, fixture.time, RoomWalletRepository(db), starterFurniture = false, lifeStore = store) { uid }
        feature.ensureReady()
        val s = feature.hostSession()
        s.onEngineMessage("engine.ready", "r1", JsonObject(emptyMap()))
        val full = s.lastLifeSent!!
        // the engine got a trimmed life (as a scene.life over the cap would be): cap it below the full life
        s.wireCap = (full.toString().length * 0.7).toInt()
        val engineRev = s.lifeRev
        val m = s.lifeMessage(full, JsonPrimitive(engineRev), "rs1")
        assertEquals("scene.life", m.type)
        assertNotNull(s.trimmedBase, "the engine's base is now trimmed")
        var engineBase: JsonObject? = m.payload["life"]!!.jsonObject
        var rev = engineRev
        // ...then the player keeps acting: every update is a small delta on that trimmed base
        val acts = listOf("tea", "read", "sit", "teddy", "tea", "read")
        for ((i, k) in acts.withIndex()) {
            fixture.epochMillis = at(LocalDate(2026, 11, 30), 10) + (i + 1) * 3 * hour
            val out = s.onEngineMessage("event.ui", "c$i", buildJsonObject { put("action", "CARE"); put("kind", k) })
            val up = out.first { it.type == "life.update" }
            assertNull(up.payload["error"], "no life_too_big on action $i")
            assertNotNull(up.payload["delta"], "a delta, not a full life / resync on action $i")
            assertTrue(AsaHomeLifeWire.wireChars(up) <= s.wireCap, "under the cap")
            // round L tech P3 2: the base is the rev the ENGINE holds (not adopted from the update)
            assertEquals(rev, up.payload["base"]!!.jsonPrimitive.content.toLong(), "action $i is based on the engine's rev")
            val applied = AsaHomeLifeWire.apply(engineBase, rev, up.payload)
            assertNotNull(applied, "the engine applies it on its trimmed base (no resync) on action $i")
            engineBase = applied.first
            rev = applied.second
            assertEquals(true, engineBase["trimmed"]?.jsonPrimitive?.boolean, "the base stays the trimmed summary")
        }
        assertEquals(0, s.lifeTooBigUpdates, "no resync on every action")
    }
}
