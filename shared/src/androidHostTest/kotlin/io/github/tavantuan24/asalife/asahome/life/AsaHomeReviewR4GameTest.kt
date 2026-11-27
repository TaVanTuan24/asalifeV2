package io.github.tavantuan24.asalife.asahome.life

import io.github.tavantuan24.asalife.asahome.bridge.AsaHomeAmbient
import io.github.tavantuan24.asalife.asahome.economy.AsaHomeCompanion
import io.github.tavantuan24.asalife.data.local.FileDatabaseFixture
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue
import kotlinx.coroutines.runBlocking
import kotlinx.datetime.DatePeriod
import kotlinx.datetime.LocalDate
import kotlinx.datetime.plus
import kotlinx.serialization.json.boolean
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Review round 4 GAME: weather, guest hours, guest data, visit cap, souvenirs, season pools, bond ladder. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], manifest = Config.NONE)
class AsaHomeReviewR4GameTest {
    private val fixture = FileDatabaseFixture()
    private val hour = 3_600_000L
    private val day = 86_400_000L
    private val monday = 1_795_996_800_000L // Monday 2026-11-30 00:00 UTC (a rainy date by the hash)

    @After
    fun tearDown() = fixture.close()

    private fun life(paid: MutableSet<String> = mutableSetOf(), points: () -> Int = { 0 }) =
        AsaHomeLife(InMemoryAsaHomeLifeStore(), fixture.time, grant = { _, key, _, _ -> paid.add(key) }, granted = { it in paid }, bondPoints = { _, _ -> points() })

    // ---------------------------------------------------------------- GAME 1: weather

    @Test
    fun weather_sameFnvHashAsTheEngine() {
        // the same vectors are checked in the engine's test_r4 (RoomGuests.fnv1a / weather_for)
        assertEquals(4279824600L, AsaHomeLifeExtras.fnv1a("2026-11-27"))
        assertEquals(1487828L, AsaHomeLifeExtras.fnv1a("2026-11-30"))
        assertEquals("rain", AsaHomeLifeExtras.weatherFor("2026-11-27"))
        assertEquals("clear", AsaHomeLifeExtras.weatherFor("2026-11-28"))
        assertEquals("rain", AsaHomeLifeExtras.weatherFor("2026-11-30"))
        var rainy = 0
        var d = LocalDate(2026, 1, 1)
        repeat(365) { if (AsaHomeLifeExtras.weatherFor(d.toString()) == "rain") rainy++; d = d.plus(DatePeriod(days = 1)) }
        assertTrue(rainy in 80..160, "about a third of days rain ($rainy)")
    }

    @Test
    fun rain_keepsBunnyAndBirdAway_catComesIn_tasksAndWishesFilter() = runBlocking<Unit> {
        assertTrue(AsaHomeLifeExtras.guestWeatherOk("cat", raining = true))
        assertFalse(AsaHomeLifeExtras.guestWeatherOk("rabbit", raining = true))
        assertFalse(AsaHomeLifeExtras.guestWeatherOk("bird", raining = true))
        val bunnyRoom = setOf("lure_rabbit", "plant")
        assertTrue(AsaHomeLifeExtras.taskPossible("guest", bunnyRoom, 10, raining = false))
        assertFalse(AsaHomeLifeExtras.taskPossible("guest", bunnyRoom, 10, raining = true), "no bunny task on a rainy day")
        assertTrue(AsaHomeLifeExtras.taskPossible("guest", setOf("lure_cat"), 10, raining = true), "the kitty comes in the rain")
        val l = life()
        val start = LocalDate(2026, 11, 1)
        repeat(60) { i ->
            val date = start.plus(DatePeriod(days = i))
            val rain = AsaHomeLifeExtras.weatherFor(date.toString()) == "rain"
            val tasks = l.tasksFor("u", date, bunnyRoom, 10, raining = rain).map { it.id }
            if (rain) assertFalse("guest" in tasks, "$date: rainy day, bunny-only room, no guest task")
            val w = l.wishFor("u", date, setOf("plant"), 10)
            assertTrue(w.id != "w_pet_cat", "$date: no 'pet the kitty' wish without a cat lure")
        }
        // arrive on a rainy day fixes today's wish without the kitty when there is no cat lure
        fixture.epochMillis = monday + 10 * hour
        l.arrive("u", setOf("rabbit"), "", bunnyRoom)
        val snap = l.snapshot("u")
        assertEquals("rain", snap["weather"]!!.jsonPrimitive.content, "Kotlin sends today's weather")
        assertTrue(snap["wish"]!!.jsonObject["id"]!!.jsonPrimitive.content != "w_pet_cat")
        assertFalse(snap["tasks"]!!.jsonArray.any { it.jsonObject["id"]!!.jsonPrimitive.content == "guest" })
    }

    // ---------------------------------------------------------------- GAME 2: one hour rule

    @Test
    fun rabbitHours_followAmbientLighting_dawnOrDay() {
        for (h in 0..23) {
            val l = AsaHomeAmbient.lighting(h)
            assertEquals(l == AsaHomeAmbient.DAWN || l == AsaHomeAmbient.DAY, AsaHomeLifeExtras.guestTimeOk("rabbit", l), "hour $h ($l)")
            assertTrue(AsaHomeLifeExtras.guestTimeOk("cat", l))
            assertEquals(AsaHomeLifeExtras.guestTimeOk("rabbit", l), AsaHomeLifeExtras.guestPossible(setOf("lure_rabbit"), h))
        }
    }

    // ---------------------------------------------------------------- GAME 4: guests from data

    @Test
    fun guestsFromData_newSpeciesHiddenUntilSprite_rulesSentToEngine() = runBlocking<Unit> {
        val kinds = AsaHomeLifeExtras.GUESTS.map { it.kind }
        assertTrue(kinds.containsAll(listOf("cat", "rabbit", "bird", "puppy", "hamster", "squirrel")))
        val puppyRoom = listOf("rug_doormat", "bench_cushion_butter")
        // Review round F (t286u): the puppy and the hamster are approved and shipped; then the squirrel (p8 v9).
        assertTrue("puppy" in AsaHomeLifeExtras.luresMet(puppyRoom), "shipped with its sprite")
        assertTrue("squirrel" in AsaHomeLifeExtras.luresMet(listOf("window_small_mint", "plant_small_a", "plant_small_b")), "squirrel shipped: window + 2 plants")
        assertFalse("squirrel" in AsaHomeLifeExtras.luresMet(listOf("window_small_mint", "plant_small_a")), "one plant is not enough")
        assertTrue("puppy" in AsaHomeLifeExtras.luresMet(puppyRoom, includeHidden = true), "but its lure rule works")
        assertTrue("hamster" in AsaHomeLifeExtras.luresMet(listOf("bookshelf_low", "books_stack"), includeHidden = true))
        assertTrue("squirrel" in AsaHomeLifeExtras.luresMet(listOf("window_small_mint", "plant_small_a", "plant_small_b"), includeHidden = true))
        assertEquals(listOf("cat", "rabbit", "bird", "puppy", "hamster", "squirrel"), AsaHomeLifeExtras.LURES.map { it.kind })
        assertEquals(listOf("cat", "rabbit", "bird", "puppy", "hamster", "squirrel"), AsaHomeLifeExtras.ALBUM_KINDS)
        val l = life()
        fixture.epochMillis = monday + 10 * hour
        assertFalse(l.pet("u", "fox").accepted, "an unknown species is refused")
        val rules = l.snapshot("u")["guestRules"]!!.jsonObject
        assertTrue(rules["puppy"]!!.jsonObject["sprite"]!!.jsonPrimitive.boolean)
        assertTrue(rules["squirrel"]!!.jsonObject["sprite"]!!.jsonPrimitive.boolean)
        assertEquals(false, rules["squirrel"]!!.jsonObject["rainOk"]!!.jsonPrimitive.boolean, "the squirrel stays out of the rain")
        assertTrue(rules["cat"]!!.jsonObject["rainOk"]!!.jsonPrimitive.boolean)
        assertEquals(listOf("DAWN", "DAY"), rules["rabbit"]!!.jsonObject["hours"]!!.jsonArray.map { it.jsonPrimitive.content })
        assertEquals(3, rules["rabbit"]!!.jsonObject["needs"]!!.jsonArray[0].jsonObject["min"]!!.jsonPrimitive.int)
        // a specific plant raises the bunny's rate
        assertTrue("rabbit_plant" in AsaHomeLifeExtras.capabilities(listOf("plant_potted")))
    }

    @Test
    fun visits_atMostTwoCountPerDay_specialVisitsBringSouvenirs() = runBlocking<Unit> {
        val l = life()
        fixture.epochMillis = monday + 10 * hour
        repeat(4) { l.localSet("u", "guests", "cat", "2026-11-30") }
        assertEquals(2, l.snapshot("u")["guestVisits"]!!.jsonObject["cat"]!!.jsonPrimitive.int, "only 2 visits a day count")
        fixture.epochMillis += day
        l.localSet("u", "guests", "cat", "2026-12-01")
        assertEquals(3, l.snapshot("u")["guestVisits"]!!.jsonObject["cat"]!!.jsonPrimitive.int, "a new day counts again")
        var souvenir: String? = null
        repeat(150) {
            fixture.epochMillis += day
            val r = l.localSet("u", "guests", "cat", "")
            if (r.souvenir != null && souvenir == null) souvenir = r.souvenir
        }
        assertNotNull(souvenir, "about 5% of visits are special")
        val sv = l.snapshot("u")["souvenirs"]!!.jsonArray
        assertTrue(sv.size in 1..3, "souvenirs are kept and never repeat (${sv.size})")
        assertTrue(sv.all { it.jsonObject["name"]!!.jsonPrimitive.content.isNotBlank() })
        assertEquals(sv.size, sv.map { it.jsonObject["id"]!!.jsonPrimitive.content }.toSet().size)
    }

    // ---------------------------------------------------------------- GAME 5: seasons + bond

    @Test
    fun seasons_unlockRealLinePools() = runBlocking<Unit> {
        var points = 100
        val l = life(points = { points })
        fixture.epochMillis = monday + 18 * hour
        l.care("u", "sit")
        assertTrue(l.snapshot("u")["seasonPools"]!!.jsonArray.isEmpty())
        points = 140 + 60 * 3 + 5
        fixture.epochMillis += 5 * hour
        l.care("u", "teddy")
        val pools = l.snapshot("u")["seasonPools"]!!.jsonArray
        assertEquals(3, pools.size, "every season level unlocks a line pool")
        assertTrue(pools.all { it.jsonObject["lines"]!!.jsonArray.size >= 4 })
    }

    @Test
    fun bondLadder_slowerAfterLevel4_neverLowersEarned() {
        assertEquals(listOf(0, 5, 15, 30, 55, 95, 140), AsaHomeCompanion.BOND_LEVELS.map { it.at })
        assertEquals(4, AsaHomeCompanion.bondLevel(52).level, "52 points: level 4 now")
        assertEquals(5, AsaHomeCompanion.bondLevel(52, floor = 5).level, "an earned level 5 stays")
        assertEquals(6, AsaHomeCompanion.bondLevel(85, floor = 6).level)
        assertEquals(7, AsaHomeCompanion.nextBond(85, floor = 6)?.level)
        assertEquals(AsaHomeLifeExtras.SEASON_START, AsaHomeCompanion.BOND_LEVELS.last().at)
    }
}
