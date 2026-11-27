package io.github.tavantuan24.asalife.asahome.life

import io.github.tavantuan24.asalife.asahome.AsaHomeFeature
import io.github.tavantuan24.asalife.data.local.FileDatabaseFixture
import io.github.tavantuan24.asalife.data.repository.RoomWalletRepository
import io.github.tavantuan24.asalife.data.repository.seededDatabase
import java.io.File
import java.io.IOException
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.runBlocking
import kotlinx.datetime.LocalDate
import kotlinx.datetime.DatePeriod
import kotlinx.datetime.plus
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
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

/** Review round 3: one save per op, storage recovery, room-aware tasks, care quality, story finale, content, IPC size. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], manifest = Config.NONE)
class AsaHomeReviewR3Test {
    private val fixture = FileDatabaseFixture()
    private val minute = 60_000L
    private val hour = 3_600_000L
    private val day = 86_400_000L
    private val monday = 1_795_996_800_000L // Monday 2026-11-30 00:00 UTC

    @After
    fun tearDown() = fixture.close()

    private class FlakyStore : AsaHomeLifeStore {
        var text: String? = null
        var writes = 0
        var failFrom = Int.MAX_VALUE
        var readFails = 0
        var reads = 0
        override fun read(): String? {
            reads++
            if (readFails > 0) {
                readFails--
                throw IOException("busy")
            }
            return text
        }
        override fun write(text: String) {
            writes++
            if (writes >= failFrom) throw IOException("disk full")
            this.text = text
        }
    }

    private fun life(store: AsaHomeLifeStore = InMemoryAsaHomeLifeStore(), paid: MutableSet<String> = mutableSetOf()) =
        AsaHomeLife(store, fixture.time, grant = { _, key, _, _ -> paid.add(key) }, granted = { it in paid })

    private suspend fun AsaHomeLife.count(care: String) =
        snapshot("u")["care"]!!.jsonArray.first { it.jsonObject["id"]!!.jsonPrimitive.content == care }.jsonObject["count"]!!.jsonPrimitive.int

    // ---------------------------------------------------------------- TECH 2: one save per op

    @Test
    fun applyOnce_oneWritePerTap_failedWriteRollsBack_resendAppliesOnce() = runBlocking<Unit> {
        fixture.epochMillis = monday + 10 * hour
        val store = FlakyStore()
        val l = life(store)
        val a = l.applyOnce("u", "op1") { l.care("u", "teddy") }
        assertTrue(a.accepted)
        assertEquals(1, store.writes, "the action and its op id are one write")
        store.failFrom = 2
        val b = l.applyOnce("u", "op2") { l.care("u", "tea") }
        assertFalse(b.accepted)
        assertEquals("io", b.reason)
        assertEquals(0, l.count("tea"), "nothing kept in memory after the failed write")
        assertNull(l.replay("u", "op2"), "the op is not recorded")
        store.failFrom = Int.MAX_VALUE
        val c = l.applyOnce("u", "op2") { l.care("u", "tea") }
        assertTrue(c.accepted, "the resend applies cleanly")
        assertEquals(3, store.writes)
        val d = l.applyOnce("u", "op2") { l.care("u", "tea") }
        assertTrue(d.replayed && d.accepted, "a second resend gets the cached answer")
        assertEquals(1, l.count("tea"))
        assertEquals(3, store.writes, "a replay writes nothing")
        // a fresh life on the same text sees both ops
        val again = life(InMemoryAsaHomeLifeStore(store.text))
        assertNotNull(again.replay("u", "op1"))
        assertNotNull(again.replay("u", "op2"))
    }

    @Test
    fun fileStore_oneFsyncPerSave_missingMainFallsBackToBackup() = runBlocking<Unit> {
        fixture.epochMillis = monday + 10 * hour
        val dir = File(fixture.directory, "life_r3").apply { mkdirs() }
        val file = File(dir, "life.json")
        val store = FileAsaHomeLifeStore(file)
        val l = life(store)
        l.applyOnce("u", "op1") { l.care("u", "teddy") }
        assertEquals(1, store.syncs, "one fsync per tap (the r2 path did 4)")
        l.localSet("u", "flags", "kept", "true")
        assertEquals(2, store.syncs)
        assertTrue(file.delete())
        assertTrue(File(dir, "life.json.bak").exists())
        val restored = life(FileAsaHomeLifeStore(file))
        assertTrue(restored.snapshot("u")["flags"]!!.jsonObject["kept"]!!.jsonPrimitive.boolean, "a missing main file loads the backup")
        assertEquals(1, restored.count("teddy"))
    }

    // ---------------------------------------------------------------- TECH 3: transient read errors

    @Test
    fun transientReadError_retriesBounded_blockedStoreRecovers_andIsReported() = runBlocking<Unit> {
        fixture.epochMillis = monday + 10 * hour
        val store = FlakyStore().apply { text = """{"version":1,"users":{"u":{"flags":{"old":true}}}}""" }
        store.readFails = AsaHomeLife.READ_TRIES - 1
        val l = life(store)
        assertTrue(l.snapshot("u")["flags"]!!.jsonObject["old"]!!.jsonPrimitive.boolean, "a transient error is retried")
        assertFalse(l.writesBlocked)
        assertEquals("ok", l.snapshot("u")["storage"]!!.jsonPrimitive.content)

        val bad = FlakyStore().apply { text = """{"version":1,"users":{"u":{"flags":{"old":true}}}}"""; readFails = 100 }
        val b = life(bad)
        b.localSet("u", "flags", "x", "true")
        assertTrue(b.writesBlocked)
        assertEquals(AsaHomeLife.READ_TRIES, bad.reads, "bounded retries")
        assertEquals(0, bad.writes, "never writes over a file it could not read")
        assertEquals("blocked", b.snapshot("u")["storage"]!!.jsonPrimitive.content, "the engine is told")
        bad.readFails = 0
        b.localSet("u", "flags", "y", "true")
        assertTrue(b.writesBlocked, "rate limited: no retry before READ_RETRY_MS")
        fixture.epochMillis += AsaHomeLife.READ_RETRY_MS + 1
        b.localSet("u", "flags", "z", "true")
        assertFalse(b.writesBlocked, "a later good read unblocks")
        assertEquals(1, bad.writes)
        val flags = Json.parseToJsonElement(bad.text!!).jsonObject["users"]!!.jsonObject["u"]!!.jsonObject["flags"]!!.jsonObject
        assertTrue("old" in flags && "z" in flags, "the disk copy was reloaded before writing: $flags")
    }

    // ---------------------------------------------------------------- GAME 2: tasks fit the room

    @Test
    fun tasks_filteredByRoomCapability_beforeShuffle_doneTasksKept() = runBlocking<Unit> {
        val l = life()
        val needy = setOf("cook", "teddy", "read", "sit", "water", "guest")
        var start = LocalDate(2026, 12, 1)
        repeat(60) {
            val ids = l.tasksFor("u", start, caps = emptySet(), hour = 12).map { it.id }
            assertEquals(3, ids.size)
            assertTrue(ids.none { it in needy }, "an empty room never asks for $ids")
            start = start.plus(DatePeriod(days = 1))
        }
        val cat = AsaHomeLifeExtras.capabilities(listOf("rug_round_pink", "sofa_pink"))
        assertTrue(AsaHomeLifeExtras.taskPossible("guest", cat, 23), "the kitty may come at night")
        val bunny = AsaHomeLifeExtras.capabilities(listOf("plant_potted", "plant_small_a", "plant_small_b"))
        assertTrue(AsaHomeLifeExtras.taskPossible("guest", bunny, 10))
        assertFalse(AsaHomeLifeExtras.taskPossible("guest", bunny, 22), "the bunny only by day")
        assertTrue("stove" in AsaHomeLifeExtras.capabilities(listOf("kitchen_stove")))
        // a day whose plain set has cook: cook done before the room filter keeps it
        var d = LocalDate(2026, 12, 1)
        while ("cook" !in l.tasksFor("u", d).map { it.id }) d = d.plus(DatePeriod(days = 1))
        fixture.epochMillis = d.toEpochDays().toLong() * day + 10 * hour
        assertTrue("cook" in l.care("u", "cook").justTasks)
        l.arrive("u", emptySet(), "", caps = emptySet())
        val ids = l.snapshot("u")["tasks"]!!.jsonArray.map { it.jsonObject["id"]!!.jsonPrimitive.content }
        assertTrue("cook" in ids, "a task already done today stays: $ids")
        assertTrue(ids.none { it in needy - "cook" }, "the rest fit the room: $ids")
        assertEquals(ids, l.tasksToday("u", d).map { it.id }, "presence uses the same set")
    }

    @Test
    fun questAllowance_derivedEventsDoNotDoubleCount() = runBlocking<Unit> {
        fixture.epochMillis = monday + 5 * day + 18 * hour   // Saturday evening (2 chapters): sit also fires care_sit_evening
        val l = life()
        l.care("u", "sit")
        assertTrue(l.readChapter("u").accepted)
        assertFalse(l.readChapter("u").accepted, "sit + sit_evening opens one chapter, not two")
        l.localSet("u", "guests", "cat", "")
        l.pet("u", "cat")                           // guest + pet_cat
        assertTrue(l.readChapter("u").accepted)
        assertEquals(2, l.snapshot("u")["quest"]!!.jsonObject["readToday"]!!.jsonPrimitive.int)
    }

    // ---------------------------------------------------------------- GAME 4: care

    @Test
    fun care_specialNoCareCount_proposalOnlyOnCooldown_perfectBonus_noRepeatLines_bookPools() = runBlocking<Unit> {
        fixture.epochMillis = monday + 9 * hour
        val l = life()
        var accepted = 0
        var specials = 0
        repeat(40) {
            val r = l.care("u", "teddy")
            if (r.accepted) accepted++
            if (r.moment == "special") specials++
            fixture.epochMillis += 61 * minute
        }
        assertTrue(specials > 0)
        assertEquals(accepted, l.count("teddy"), "a special moment no longer adds to careCount")

        val fresh = life()
        fixture.epochMillis = monday + 2 * day + 9 * hour
        assertTrue(fresh.care("u", "tea", proposed = true).accepted)
        assertEquals(2, fresh.snapshot("u")["proposalsLeft"]!!.jsonPrimitive.int, "no proposal used when nothing was waiting")
        assertTrue(fresh.care("u", "tea", proposed = true).accepted, "on cooldown the proposal skips it")
        assertEquals(1, fresh.snapshot("u")["proposalsLeft"]!!.jsonPrimitive.int)

        // perfect vs ok on the same rolls: perfect only ever turns normal into special/secret
        val ok = life()
        val perfect = life()
        var okRare = 0
        var perfectRare = 0
        fixture.epochMillis = monday + 3 * day + 6 * hour
        // review round H: perfect only counts on a skill care (tea / cook / teddy), never on sit
        var sitOk = 0
        var sitPerfect = 0
        val okSit = life()
        val perfectSit = life()
        repeat(120) {
            if (ok.care("u", "teddy", quality = "ok").moment != "normal") okRare++
            if (perfect.care("u", "teddy", quality = "perfect").moment != "normal") perfectRare++
            if (okSit.care("u", "sit", quality = "ok").moment != "normal") sitOk++
            if (perfectSit.care("u", "sit", quality = "perfect").moment != "normal") sitPerfect++
            fixture.epochMillis += 61 * minute
        }
        assertTrue(perfectRare > okRare, "a perfect moment raises the odds ($perfectRare vs $okRare)")
        assertEquals(sitOk, sitPerfect, "sit has no tier: 'perfect' changes nothing")

        // no-repeat bag: the first lines said are all different
        val bag = life()
        val said = mutableListOf<String>()
        fixture.epochMillis = monday + 7 * day + 6 * hour
        var guard = 0
        while (said.size < 5 && guard++ < 400) {
            bag.care("u", "sit").line?.let { said += it }
            fixture.epochMillis += 46 * minute
        }
        assertEquals(5, said.size)
        assertEquals(5, said.toSet().size, "no repeats until the pool is used up: $said")
        assertTrue(AsaHomeLifeExtras.SPECIAL_LINES.filterKeys { ':' !in it }.values.all { it.size >= 5 })
        assertEquals(AsaHomeLifeContent.CARE.map { it.id }.toSet(), AsaHomeLifeExtras.SPECIAL_LINES.keys.filter { ':' !in it }.toSet())

        // the picked book chooses the pool and the first secret page
        val reader = life()
        fixture.epochMillis = monday + 14 * day + 9 * hour
        var line: String? = null
        var page: String? = null
        guard = 0
        while ((line == null || page == null) && guard++ < 600) {
            val r = reader.care("u", "read", choice = "poem")
            if (r.moment == "special" && line == null) line = r.line
            if (r.moment == "secret" && page == null) page = r.page
            fixture.epochMillis += 121 * minute
        }
        assertTrue(line in AsaHomeLifeExtras.SPECIAL_LINES.getValue("read:poem"), "poem book, poem line: $line")
        val first = AsaHomeLifeExtras.secretOrder("read", "poem", night = false)
        assertTrue(page == first.first() || page == "p_night_secret", "poem book, poem page first: $page")
        assertEquals(listOf("p_night_secret", "p_sit_secret"), AsaHomeLifeExtras.secretOrder("sit", "", night = true), "the night page is reachable")
        assertTrue(AsaHomeLifeExtras.SECRET_PAGES.map { it.id }.containsAll(first))
    }

    // ---------------------------------------------------------------- GAME 1 + 5: story and content

    @Test
    fun story_eightStories_finaleStaysToday_rereadList_weekPaidMeansNoPromise() = runBlocking<Unit> {
        assertEquals(8, AsaHomeLifeContent.STORIES.size)
        AsaHomeLifeContent.STORIES.forEach { st ->
            assertEquals(7, st.chapters.size, st.id)
            assertTrue(AsaHomeLifeContent.KEEPSAKES.any { it.id == st.keepsake }, "keepsake for ${st.id}")
            st.chapters.forEach { ch ->
                assertTrue(ch.text.isNotBlank() && ch.textEn.isNotBlank() && ch.title.isNotBlank())
                assertFalse('\u2014' in ch.text || '\u2013' in ch.text, "no dashes: ${ch.text}")
            }
        }
        val paid = mutableSetOf<String>()
        val l = life(paid = paid)
        fixture.epochMillis = monday + 4 * day + 9 * hour   // Friday: 3 a day
        var reads = 0
        while (reads < 7) {
            for (k in listOf("tea", "read", "sit", "teddy")) l.care("u", k)
            repeat(3) { if (l.readChapter("u").accepted) reads++ }
            if (reads < 7) fixture.epochMillis += day
        }
        val q = l.snapshot("u")["quest"]!!.jsonObject
        assertEquals("teapot", q["finishedToday"]!!.jsonPrimitive.content, "the finished story stays readable today")
        assertTrue(q["weekPaid"]!!.jsonPrimitive.boolean, "this week's 60 xu is paid: no second promise")
        val fin = q["finished"]!!.jsonArray
        assertEquals(1, fin.size)
        assertEquals(7, fin.first().jsonObject["chapters"]!!.jsonArray.size, "the reread list has every chapter")
        fixture.epochMillis += day
        assertNull(l.snapshot("u")["quest"]!!.jsonObject["finishedToday"], "until the next day")
        fixture.epochMillis += 7 * day
        assertFalse(l.snapshot("u")["quest"]!!.jsonObject["weekPaid"]!!.jsonPrimitive.boolean, "a new week can pay again")
    }

    @Test
    fun returnCard_fitsTheRoomAndWeather_fourPerBucket_memoryBookNotFree_milestones() = runBlocking<Unit> {
        for (b in AsaHomeLifeExtras.DID.keys) {
            for (rain in listOf(false, true)) {
                assertTrue(AsaHomeLifeExtras.didPool(b, emptySet(), rain).size >= 4, "$b rain=$rain")
            }
        }
        val l = life()
        fixture.epochMillis = monday + 6 * hour
        l.localSet("u", "flags", "seen", "true")
        fixture.epochMillis += 14 * hour
        l.arrive("u", emptySet(), "", caps = emptySet())
        val items = l.snapshot("u")["returnCards"]!!.jsonArray.first().jsonObject["items"]!!.jsonArray
        assertTrue(items.isNotEmpty())
        val all = AsaHomeLifeExtras.DID.values.flatten().associateBy { it.id }
        for (it in items) {
            val o = it.jsonObject
            assertEquals("", all.getValue(o["id"]!!.jsonPrimitive.content).needs, "an empty room gets no furniture lines")
            assertTrue(all.getValue(o["id"]!!.jsonPrimitive.content).weather != "rain", "the main line is the clear one")
            o["rain"]?.jsonObject?.let { r -> assertTrue(all.getValue(r["id"]!!.jsonPrimitive.content).weather != "clear") }
        }
        // memory book keepsake: only for a month that is over
        val m = life()
        fixture.epochMillis = monday + 2 * day + 10 * hour         // 2026-12-02
        m.care("u", "tea")
        assertTrue(m.openMemory("u", "2026-12").justKeepsakes.isEmpty(), "this month is not over yet")
        fixture.epochMillis += 31 * day
        assertTrue("memory_book" in m.openMemory("u", "2026-12").justKeepsakes)
        assertEquals(listOf(10L, 15L, 25L), AsaHomeLifeExtras.GUEST_MILESTONES.map { AsaHomeLifeExtras.milestoneCoins(it) })
    }

    // ---------------------------------------------------------------- TECH 4: worst-case scene.load

    @Test
    fun sceneLoad_worstCaseLife_staysUnder200KB() = runBlocking<Unit> {
        fixture.epochMillis = monday + 10 * hour
        val (db, userId) = fixture.seededDatabase()
        val today = "2026-11-30"
        val heavy = LifeState(
            photos = (0 until AsaHomeLife.MAX_PHOTOS).map { LifePhoto("photo_${it}_0123456789abcdef0123456789", today, "window") },
            stories = AsaHomeLifeContent.STORIES.associate { it.id to LifeStory(read = 7, rewarded = true, doneDate = today, cycle = 3) },
            storyId = AsaHomeLifeContent.STORIES.first().id,
            keepsakes = AsaHomeLifeContent.KEEPSAKES.associate { it.id to today },
            pages = AsaHomeLifeExtras.SECRET_PAGES.associate { it.id to today } + (1..40).associate { "season_$it" to today },
            seasonLines = (1..40).associate { it.toString() to AsaHomeLifeExtras.SEASON_LINES.first() },
            gifts = listOf("cat", "rabbit", "bird").flatMap { k -> AsaHomeLifeExtras.GUEST_MILESTONES.map { LifeGift(k, it, 25) } },
            returnCards = (0 until 14).associate { "2026-11-${(30 - it).toString().padStart(2, '0')}" to listOf("d_window/d_rain_window", "d_nap", "d_tea") },
            ops = (0 until AsaHomeLife.MAX_OPS).map { LifeOp("op-$it-0123456789abcdef", "{\"accepted\":true,\"line\":\"${"x".repeat(200)}\"}") },
            months = (1..12).associate { "2026-${it.toString().padStart(2, '0')}" to LifeMonth(visits = 30, care = 90, photos = 25) },
            guests = mapOf("cat" to today, "rabbit" to today, "bird" to today),
            mood = (0 until 14).associate { "2026-11-${(30 - it).toString().padStart(2, '0')}" to "happy" },
        )
        val text = Json.encodeToString(LifeFile.serializer(), LifeFile(users = mapOf(userId to heavy)))
        val feature = AsaHomeFeature.room(db, fixture.time, RoomWalletRepository(db), starterFurniture = true, lifeStore = InMemoryAsaHomeLifeStore(text)) { userId }
        feature.ensureReady()
        val session = feature.hostSession()
        val out = session.onEngineMessage("engine.ready", "e1", buildJsonObject { put("engine", "godot") })
        val load = out.first { it.type == "scene.load" }
        val bytes = load.payload.toString().encodeToByteArray().size
        val hello = out.first { it.type == "host.hello" }.payload.toString().encodeToByteArray().size
        println("worst-case scene.load = $bytes B, host.hello = $hello B")
        assertTrue(bytes < 200 * 1024, "scene.load $bytes B must stay under 200 KB")
        assertTrue(hello < 200 * 1024, "host.hello $hello B")
        assertEquals(8, load.payload["life"]!!.jsonObject["quest"]!!.jsonObject["finished"]!!.jsonArray.size)
    }
}
