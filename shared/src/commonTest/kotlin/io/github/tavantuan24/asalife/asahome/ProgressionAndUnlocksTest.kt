package io.github.tavantuan24.asalife.asahome

import io.github.tavantuan24.asalife.asahome.catalog.AsaHomeCatalog
import io.github.tavantuan24.asalife.asahome.catalog.StyleSurface
import io.github.tavantuan24.asalife.asahome.projects.HomeUnlocks
import io.github.tavantuan24.asalife.asahome.projects.ProgressionCalculator
import io.github.tavantuan24.asalife.asahome.projects.ProgressionSnapshot
import io.github.tavantuan24.asalife.asahome.projects.UnlockRequirement
import io.github.tavantuan24.asalife.asahome.projects.UnlockRules
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ProgressionAndUnlocksTest {
    private val catalog = AsaHomeCatalog.default

    private fun ledger(build: FakeAsaHomeBackend.() -> Unit) = FakeAsaHomeBackend().apply(build).ledger

    @Test
    fun progression_readsOnlyQuestRewardsFromTheExistingLedger() {
        val tx = ledger {
            credit(50, type = "GIFT", source = "NEW_USER") // newbie gift: not earned through activity
            credit(30, "wake", "2026-11-01")
            credit(20, "start_day", "2026-11-01")
            credit(30, "wake", "2026-11-02")
            credit(50, "personal_goal", "2026-11-03")
            credit(30, "wake", "2026-11-05")
            credit(-100, type = "PURCHASE", source = "SHOP_ITEM")
        }
        val p = ProgressionCalculator.fromLedger(tx, setOf("x"))
        assertEquals(160L, p.lifetimeEarned)
        assertEquals(mapOf("wake" to 3, "start_day" to 1, "personal_goal" to 1), p.questCompletions)
        assertEquals(4, p.activeDays)
        assertEquals(3, p.longestStreakDays) // 01, 02, 03 consecutive; 05 starts a new run
        assertEquals(setOf("x"), p.completedProjectIds)
    }

    @Test
    fun progression_emptyLedgerAndMalformedDates() {
        assertEquals(ProgressionSnapshot(), ProgressionCalculator.fromLedger(emptyList()))
        val p = ProgressionCalculator.fromLedger(ledger { credit(30, "wake", "not-a-date") })
        assertEquals(30L, p.lifetimeEarned)
        assertEquals(0, p.activeDays)
        assertEquals(1, p.completions("wake"))
    }

    @Test
    fun streak_acrossMonthBoundary() {
        val tx = ledger {
            listOf("2026-10-30", "2026-10-31", "2026-11-01", "2026-11-02").forEach { credit(20, "start_day", it) }
        }
        assertEquals(4, ProgressionCalculator.fromLedger(tx).longestStreakDays)
    }

    @Test
    fun unlockRules_reportProgressPerRequirement() {
        val snap = ProgressionSnapshot(
            lifetimeEarned = 900, questCompletions = mapOf("wake" to 2), activeDays = 3, longestStreakDays = 2,
            completedProjectIds = setOf("p1"),
        )
        val reqs = listOf(
            UnlockRequirement.LifetimeEarned(1_000),
            UnlockRequirement.QuestCompletions("wake", 2),
            UnlockRequirement.ActiveDays(3),
            UnlockRequirement.StreakDays(3),
            UnlockRequirement.ProjectCompleted("p1"),
            UnlockRequirement.ProjectCompleted("p2"),
        )
        val unmet = UnlockRules.unmet(reqs, snap)
        assertEquals(listOf(reqs[0], reqs[3], reqs[5]), unmet.map { it.requirement })
        assertEquals(900L to 1_000L, unmet[0].current to unmet[0].target)
        assertFalse(UnlockRules.isUnlocked(reqs, snap))
        assertTrue(UnlockRules.isUnlocked(emptyList(), snap))
    }

    @Test
    fun homeUnlocks_deriveRoomsSizesStylesAndFurnitureFromCompletedProjects() {
        val none = HomeUnlocks(catalog, emptySet())
        val starter = catalog.room("starter_room", "starter_main")!!
        assertEquals(6 to 6, none.roomGrid(starter).let { it.width to it.height })
        assertEquals(listOf("studio_main"), none.unlockedRooms("cozy_studio").map { it.roomId })
        assertEquals(listOf("wall_plain_cream", "wall_dots_pink"), none.unlockedStyles("starter_room", StyleSurface.WALL).map { it.id })
        assertTrue(none.unlockedFurnitureIds().isEmpty())

        val done = HomeUnlocks(
            catalog,
            setOf("expand_room:starter_main", "unlock_room:studio_balcony", "wallpaper:starter_room:stripe_mint", AsaHomeCatalog.UPGRADE_STARTER_BED, "unknown"),
        )
        val grid = done.roomGrid(starter)
        assertEquals(8 to 8, grid.width to grid.height)
        assertEquals(starter.doorTiles, grid.doors) // doors on x = 0 stay valid after +x/+y growth
        assertEquals(listOf("studio_main", "studio_balcony"), done.unlockedRooms("cozy_studio").map { it.roomId })
        assertTrue(done.isStyleUnlocked("starter_room", "wall_stripe_mint"))
        assertFalse(done.isStyleUnlocked("cozy_studio", "wall_stripe_mint"), "styles are unlocked per house")
        assertFalse(done.isStyleUnlocked("starter_room", "nope"))
        assertEquals(setOf("bed_bunk_sky"), done.unlockedFurnitureIds())
    }
}
