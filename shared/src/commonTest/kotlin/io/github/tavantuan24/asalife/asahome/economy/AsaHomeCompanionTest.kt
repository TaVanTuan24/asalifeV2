package io.github.tavantuan24.asalife.asahome.economy

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlinx.datetime.LocalDate

class AsaHomeCompanionTest {
    private val today = LocalDate(2026, 11, 18)
    private fun d(day: Int) = LocalDate(2026, 11, day)

    @Test
    fun giftBox_isStablePerUserAndDay_andAveragesAboutTheOldFixedGift() {
        assertEquals(AsaHomeCompanion.giftAmount("u1", "2026-11-18"), AsaHomeCompanion.giftAmount("u1", "2026-11-18"))
        val amounts = (1..2000).map { AsaHomeCompanion.giftAmount("user-$it", "2026-11-18") }
        val allowed = setOf(AsaHomePrices.GIFT_BOX_SMALL, AsaHomePrices.GIFT_BOX_MEDIUM, AsaHomePrices.GIFT_BOX_LARGE, AsaHomePrices.GIFT_BOX_JACKPOT)
        assertTrue(amounts.all { it in allowed })
        val mean = amounts.average()
        assertTrue(mean in 18.5..22.5, "expected value close to 20.5: $mean")
        assertTrue(amounts.any { it == AsaHomePrices.GIFT_BOX_JACKPOT }, "jackpots happen")
        assertEquals("jackpot", AsaHomeCompanion.giftRarity(AsaHomePrices.GIFT_BOX_JACKPOT))
        assertEquals("small", AsaHomeCompanion.giftRarity(AsaHomePrices.GIFT_BOX_SMALL))
    }

    @Test
    fun stableHash_isFnv1a() {
        assertEquals(0x811c9dc5u, AsaHomeCompanion.stableHash(""))
        assertEquals(0xe40c292cu, AsaHomeCompanion.stableHash("a"))
    }

    @Test
    fun softStreak_singleMissDoesNotBreak_twoMissesRestart_noPenalty() {
        assertEquals(AsaHomeCompanion.Streak(0, 0, false), AsaHomeCompanion.streak(emptySet(), today))
        assertEquals(3, AsaHomeCompanion.streak(setOf(d(16), d(17), d(18)), today).days)
        assertEquals(3, AsaHomeCompanion.streak(setOf(d(15), d(16), d(18)), today).days, "missed the 17th only")
        assertEquals(1, AsaHomeCompanion.streak(setOf(d(14), d(15), d(18)), today).days, "two missed days: fresh start")
        val notYet = AsaHomeCompanion.streak(setOf(d(16), d(17)), today)
        assertEquals(2, notYet.days, "not visited yet today keeps yesterday's chain")
        assertFalse(notYet.visitedToday)
        assertEquals(0, notYet.daysAway)
        assertEquals(4, AsaHomeCompanion.streak(setOf(d(13)), today).daysAway)
    }

    @Test
    fun bondLevels_areOrdered_andNextIsTheFollowingThreshold() {
        val lv = AsaHomeCompanion.BOND_LEVELS
        assertTrue(lv.zipWithNext().all { (a, b) -> a.at < b.at && a.level + 1 == b.level })
        assertEquals(1, AsaHomeCompanion.bondLevel(0).level)
        assertEquals(2, AsaHomeCompanion.bondLevel(5).level)
        assertEquals(15, AsaHomeCompanion.nextBond(5)?.at)
        assertEquals(null, AsaHomeCompanion.nextBond(1_000))
        assertEquals(9, AsaHomeCompanion.bondPoints(dayTasks = 3, wishes = 2, gifts = 2))
        assertEquals(1, AsaHomeCompanion.wishSlots(2))
        assertEquals(2, AsaHomeCompanion.wishSlots(3))
    }

    @Test
    fun wishes_areStablePerDay_varyAcrossDays_andCheckTodaysActions() {
        val a = AsaHomeCompanion.todaysWishIds("u", "2026-11-18", 2)
        assertEquals(a, AsaHomeCompanion.todaysWishIds("u", "2026-11-18", 2))
        assertEquals(2, a.toSet().size)
        val days = (1..20).map { AsaHomeCompanion.todaysWishIds("u", "2026-11-%02d".format(it), 1).single() }.toSet()
        assertTrue(days.size >= 4, "different wishes over the month: $days")
        val none = AsaHomeCompanion.WishContext(emptyMap(), talkedToday = false, lifeDoneToday = 0)
        assertTrue(AsaHomeCompanion.WISHES.none { it.check(none) }, "nothing done today: no wish is satisfied")
        val plant = AsaHomeCompanion.WishContext(mapOf("PLANT" to 1), talkedToday = false, lifeDoneToday = 0)
        assertTrue(AsaHomeCompanion.wish("add_plant")!!.check(plant))
        assertTrue(AsaHomeCompanion.wish("life_step")!!.check(none.copy(lifeDoneToday = 2)))
        assertTrue(AsaHomeCompanion.wish("chat")!!.check(none.copy(talkedToday = true)))
        assertTrue(AsaHomeCompanion.wish("add_decor")!!.check(none.copy(placedToday = mapOf("WALL" to 1))))
    }

    @Test
    fun diary_isWarm_neverScolds_andHasNoDashes() {
        val lines = AsaHomeCompanion.diaryLines(
            AsaHomeCompanion.DayFacts(today, visited = true, talked = true, placed = true, giftAmount = 30, wishIds = listOf("add_plant"), lifeDone = 3, boughtFurniture = 2, bondLevel = 3),
        )
        assertTrue(lines.size >= 7)
        assertTrue(lines.any { it.vi.contains("3 việc") })
        assertTrue(lines.any { it.vi.contains("30 xu") })
        assertTrue(lines.any { it.vi.contains("Thân thiện") })
        assertTrue(lines.none { it.vi.contains("—") || it.vi.contains("–") })
        assertTrue(AsaHomeCompanion.diaryLines(AsaHomeCompanion.DayFacts(today)).isEmpty(), "an empty day writes nothing (no guilt)")
        val back = AsaHomeCompanion.diaryLines(AsaHomeCompanion.DayFacts(today, visited = true, welcomeBack = true))
        assertEquals(1, back.size)
        assertTrue(back.single().vi.startsWith("Bạn về nhà rồi"))
    }

    @Test
    fun bond4_addsOnePersonalNote_perWrittenDay_neverOnAnEmptyDay() {
        val base = AsaHomeCompanion.DayFacts(today, visited = true)
        assertEquals(1, AsaHomeCompanion.diaryLines(base.copy(bondNow = 3)).size)
        val close = AsaHomeCompanion.diaryLines(base.copy(bondNow = 4))
        assertEquals(2, close.size)
        assertTrue(close.last() in AsaHomeCompanion.CONFIDENCES)
        assertEquals(close, AsaHomeCompanion.diaryLines(base.copy(bondNow = 4)), "stable for the same day")
        assertTrue(AsaHomeCompanion.diaryLines(AsaHomeCompanion.DayFacts(today, bondNow = 7)).isEmpty())
        assertTrue(AsaHomeCompanion.CONFIDENCES.none { it.vi.contains("—") || it.vi.contains("–") })
    }
}
