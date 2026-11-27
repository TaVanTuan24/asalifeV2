package io.github.tavantuan24.asalife.asahome.life

import io.github.tavantuan24.asalife.data.local.FileDatabaseFixture
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue
import kotlinx.coroutines.runBlocking
import kotlinx.datetime.LocalDate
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

/** Review round I (game 7.2 / tech 7.4): skill results carry, treats as riddles, the album of all species, guest acts gated. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], manifest = Config.NONE)
class AsaHomeReviewRoundITest {
    private val fixture = FileDatabaseFixture()
    private val hour = 3_600_000L
    private val monday = 1_795_996_800_000L // Monday 2026-11-30 00:00 UTC

    @After
    fun tearDown() = fixture.close()

    private val paid = mutableMapOf<String, Long>()
    private fun life() =
        AsaHomeLife(InMemoryAsaHomeLifeStore(), fixture.time, grant = { _, key, amount, _ -> if (key in paid) false else { paid[key] = amount; true } }, granted = { it in paid })

    // ---------------------------------------------------------------- G1
    @Test
    fun g1_readPerfectCarries_greatPlayCountsOnceADay_towardMoments() = runBlocking<Unit> {
        assertTrue(AsaHomeLifeRoundH.perfectCounts("read", "perfect"))
        assertFalse(AsaHomeLifeRoundH.perfectCounts("sit", "perfect"))
        val l = life()
        fixture.epochMillis = monday + 9 * hour
        l.localSet("u", "guests", "cat", "")
        val m0 = moments(l, "cat")
        val g = l.localSet("u", "guestPlay", "cat", "great")
        assertEquals("guest_play_great", g.kind)
        assertEquals(AsaHomeLifeRoundH.PLAY_GREAT_LINES["cat"], g.line, "a line only play gives")
        assertEquals(1, l.snapshot("u")["treats"]!!.jsonArray.map { it.jsonObject }.first { it["kind"]!!.jsonPrimitive.content == "cat" }["playGreats"]!!.jsonPrimitive.int)
        val g2 = l.localSet("u", "guestPlay", "cat", "great")
        assertEquals("guest_play", g2.kind, "a second great the same day is a normal play")
        assertEquals("guest_play", l.localSet("u", "guestPlay", "cat", "good").kind)
        assertTrue(moments(l, "cat") >= m0)
        // greats count toward the 3 / 10 / 25 unlocks
        assertEquals(AsaHomeLifeRoundH.momentsUnlocked(3), AsaHomeLifeRoundH.momentsUnlocked(2, 1))
    }

    private suspend fun moments(l: AsaHomeLife, kind: String): Int =
        l.snapshot("u")["treats"]!!.jsonArray.map { it.jsonObject }.first { it["kind"]!!.jsonPrimitive.content == kind }["moments"]!!.jsonPrimitive.int

    // ---------------------------------------------------------------- G2
    @Test
    fun g2_riddleNotAnswer_softerSecondClue_fnvFavourite() = runBlocking<Unit> {
        val wk = "2026-W49"
        for ((k, _) in AsaHomeLifeRoundH.MENU) {
            val fav = AsaHomeLifeRoundH.favorite(k, wk)!!
            val r = AsaHomeLifeRoundH.riddle(k, wk)
            assertTrue(r.isNotEmpty() && !r.contains(AsaHomeLifeRoundH.treat(fav)!!.name), "$k: the riddle does not name $fav: $r")
            assertTrue(AsaHomeLifeRoundH.wrongLine(k, wk).contains(AsaHomeLifeRoundH.clue2(k, wk)), "$k: a softer second clue")
            val fnv = AsaHomeLifeRoundH.MENU[k]!![(AsaHomeLifeExtras.fnv1a("$k|$wk") % AsaHomeLifeRoundH.MENU[k]!!.size).toInt()]
            assertEquals(fnv, fav, "$k favourite is fnv1a(kind|week)")
        }
        // the species do not rotate in lockstep: over 12 weeks the favourite indexes differ between species
        val pattern = { k: String -> (1..12).map { w -> AsaHomeLifeRoundH.MENU[k]!!.indexOf(AsaHomeLifeRoundH.favorite(k, "2026-W${w.toString().padStart(2, '0')}")) } }
        assertNotEquals(pattern("cat"), pattern("puppy"))
        assertNotEquals(pattern("rabbit"), pattern("hamster"))
        val l = life()
        fixture.epochMillis = monday + 9 * hour
        l.localSet("u", "guests", "puppy", "")
        val week = l.isoWeek(LocalDate(2026, 11, 30))
        val fav = AsaHomeLifeRoundH.favorite("puppy", week)!!
        val wrong = AsaHomeLifeRoundH.MENU["puppy"]!!.first { it != fav }
        val w = l.localSet("u", "treat", "puppy", wrong)
        assertTrue(w.line!!.contains(AsaHomeLifeRoundH.clue2("puppy", week)))
        val tr = l.snapshot("u")["treats"]!!.jsonArray.map { it.jsonObject }.first { it["kind"]!!.jsonPrimitive.content == "puppy" }
        assertEquals(AsaHomeLifeRoundH.riddle("puppy", week), tr["clue"]!!.jsonPrimitive.content)
    }

    // ---------------------------------------------------------------- G3
    @Test
    fun g3_albumCoversAllSpecies_withMomentStepsAndSouvenirs() = runBlocking<Unit> {
        val l = life()
        fixture.epochMillis = monday + 9 * hour
        val tr = l.snapshot("u")["treats"]!!.jsonArray.map { it.jsonObject }
        assertEquals(AsaHomeLifeExtras.ALBUM_KINDS.toSet(), tr.map { it["kind"]!!.jsonPrimitive.content }.toSet(), "every album species")
        assertTrue(AsaHomeLifeExtras.ALBUM_KINDS.size >= 6)
        for (e in tr) {
            assertEquals(listOf(3, 10, 25), e["momentAt"]!!.jsonArray.map { it.jsonPrimitive.int })
            assertTrue(e["name"]!!.jsonPrimitive.content.isNotEmpty())
            assertTrue(e["souvenirs"]!!.jsonArray.isNotEmpty(), "${e["kind"]} lists its souvenirs")
            assertTrue(e["souvenirs"]!!.jsonArray.all { !it.jsonObject["got"]!!.jsonPrimitive.boolean })
            assertTrue(e["hint"]!!.jsonPrimitive.content.isNotEmpty(), "${e["kind"]} has a hint line")
        }
    }

    // ---------------------------------------------------------------- T5
    @Test
    fun t5_guestActsNeedTheGuestHereToday_playsCapped_noTaskWithoutAPet() = runBlocking<Unit> {
        val l = life()
        fixture.epochMillis = monday + 9 * hour
        assertEquals("not_here", l.localSet("u", "treat", "cat", "fish").reason)
        assertEquals("not_here", l.localSet("u", "guestSit", "cat", "").reason)
        assertEquals("not_here", l.localSet("u", "guestPlay", "cat", "good").reason)
        l.localSet("u", "guests", "cat", "")
        val tasks0 = l.snapshot("u")["tasks"]?.toString().orEmpty()
        repeat(AsaHomeLifeRoundH.PLAYS_PER_DAY) { assertTrue(l.localSet("u", "guestPlay", "cat", "good").accepted) }
        assertEquals("played_enough", l.localSet("u", "guestPlay", "cat", "good").reason)
        assertEquals(tasks0, l.snapshot("u")["tasks"]?.toString().orEmpty(), "a play is not a pet: the daily guest task stays")
        // tomorrow the cat must be seen again
        fixture.epochMillis = monday + 33 * hour
        assertEquals("not_here", l.localSet("u", "guestPlay", "cat", "good").reason)
    }
}
