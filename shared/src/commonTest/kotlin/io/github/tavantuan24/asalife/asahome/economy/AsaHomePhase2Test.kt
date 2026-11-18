package io.github.tavantuan24.asalife.asahome.economy

import io.github.tavantuan24.asalife.asahome.catalog.AsaHomeCatalog
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlinx.datetime.LocalDate

class AsaHomePhase2Test {
    @Test
    fun walk_awayForAnHourAfterTheFirstTask_thenBack() {
        val t0 = 1_000_000_000L
        assertEquals(AsaHomePhase2.WalkState.NONE, AsaHomePhase2.walkState(null, t0).first)
        assertEquals(AsaHomePhase2.WalkState.AWAY to 60, AsaHomePhase2.walkState(t0, t0))
        assertEquals(AsaHomePhase2.WalkState.AWAY to 1, AsaHomePhase2.walkState(t0, t0 + 59 * 60_000L + 1))
        assertEquals(AsaHomePhase2.WalkState.BACK, AsaHomePhase2.walkState(t0, t0 + 60 * 60_000L).first)
    }

    @Test
    fun sets_useOnlyShippedFurniture_noOverlap_noDashes() {
        val cat = AsaHomeCatalog.default
        val all = AsaHomePhase2.SETS.flatMap { it.items }
        assertTrue(all.all { cat.furniture(it) != null }, "every set item exists in the catalog")
        assertEquals(all.size, all.toSet().size, "an item belongs to one set")
        val texts = AsaHomePhase2.SETS.map { it.name } + AsaHomePhase2.SOUVENIRS.map { it.name } + AsaHomePhase2.ALBUM.flatMap { listOf(it.title, it.hint) }
        assertTrue(texts.none { it.contains("—") || it.contains("–") })
        assertEquals(AsaHomePhase2.ALBUM.size, AsaHomePhase2.ALBUM.map { it.id }.toSet().size)
    }

    @Test
    fun featured_prefersTheClosestSet_neverOwned_stablePerDay() {
        val buyable = AsaHomeCatalog.default.furniture.filter { it.price > 0L }.map { it.id }
        val owned = setOf("armchair_peach", "bookshelf_open", "lamp_round_floor") // reading nook 3/4
        val a = AsaHomePhase2.featured("u1", "2026-11-18", buyable, owned)
        assertEquals(4, a.size)
        assertTrue("books_stack" in a, "the one missing reading item is picked")
        assertTrue(a.none { it in owned })
        assertEquals(a, AsaHomePhase2.featured("u1", "2026-11-18", buyable, owned))
        assertTrue(AsaHomePhase2.featured("u1", "2026-11-18", emptyList(), owned).isEmpty())
    }

    @Test
    fun album_datesComeFromTheLedger() {
        val d1 = LocalDate(2026, 11, 10)
        val visits = (0 until 8).map { LocalDate(2026, 11, 10 + it) }.toSet()
        val m = AsaHomePhase2.albumDates(visits, setOf(d1), emptySet(), emptySet(), emptySet(), mapOf(3 to LocalDate(2026, 11, 15)), mapOf("reading" to d1))
        assertEquals(d1, m["first_day"])
        assertEquals(LocalDate(2026, 11, 16), m["week_together"])
        assertEquals(LocalDate(2026, 11, 15), m["bond_3"])
        assertEquals(d1, m["set_reading"])
        assertTrue("first_walk" !in m && "bond_5" !in m)
    }
}
