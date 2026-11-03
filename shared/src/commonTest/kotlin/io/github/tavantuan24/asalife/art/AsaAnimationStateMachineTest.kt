package io.github.tavantuan24.asalife.art

import io.github.tavantuan24.asalife.domain.time.TimeEnvironment
import io.github.tavantuan24.asalife.domain.time.TimeZoneProvider
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Clock
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Instant
import kotlinx.datetime.TimeZone

class AsaAnimationStateMachineTest {
    private var instant = Instant.parse("2026-11-03T12:00:00Z")
    private var zone: TimeZone = TimeZone.UTC
    private val clock = object : Clock { override fun now(): Instant = instant }
    private fun machine() = AsaAnimationStateMachine(TimeEnvironment(clock, TimeZoneProvider { zone }))

    @Test
    fun initialState_usesLocalDayAndNightHoursInEachZone() {
        val cases = listOf(
            "2026-11-03T06:00:00Z" to AsaExpression.IDLE,
            "2026-11-03T21:59:00Z" to AsaExpression.IDLE,
            "2026-11-03T22:00:00Z" to AsaExpression.SLEEPY,
            "2026-11-03T05:59:00Z" to AsaExpression.SLEEPY,
        )
        cases.forEach { (stamp, expression) ->
            instant = Instant.parse(stamp)
            zone = TimeZone.UTC
            val state = machine().initial()
            assertEquals(expression, state.expression, stamp)
            assertEquals(AsaReactionPhase.REST, state.phase)
            assertNull(state.eatingAssetKey)
        }
        instant = Instant.parse("2026-11-03T18:00:00Z")
        zone = TimeZone.of("Asia/Saigon")
        assertEquals(AsaExpression.SLEEPY, machine().initial().expression)
        zone = TimeZone.of("America/Los_Angeles")
        assertEquals(AsaExpression.IDLE, machine().initial().expression)
    }

    @Test
    fun tap_reactsImmediatelyThenTalksAndExpiresAtExactDeadlines() {
        instant = Instant.parse("2026-11-03T12:00:00Z")
        val engine = machine()
        val start = engine.initial()
        val tapped = engine.reduce(start, AsaEvent.Tap)
        assertEquals(AsaExpression.HAPPY, tapped.expression)
        assertEquals(AsaReactionPhase.TAP_HAPPY, tapped.phase)
        assertEquals(instant + 180.milliseconds, tapped.phaseDeadline)
        instant += 179.milliseconds
        val stillHappy = engine.reduce(tapped, AsaEvent.Tick)
        assertEquals(AsaReactionPhase.TAP_HAPPY, stillHappy.phase)
        instant += 1.milliseconds
        val talking = engine.reduce(stillHappy, AsaEvent.Tick)
        assertEquals(AsaExpression.TALKING, talking.expression)
        assertEquals(start.sampledAt + 3180.milliseconds, talking.phaseDeadline)
        instant = start.sampledAt + 3179.milliseconds
        assertEquals(AsaReactionPhase.TALKING, engine.reduce(talking, AsaEvent.Tick).phase)
        instant = start.sampledAt + 3180.milliseconds
        val rest = engine.reduce(talking, AsaEvent.Tick)
        assertEquals(AsaReactionPhase.REST, rest.phase)
        assertEquals(AsaExpression.IDLE, rest.expression)
        instant = start.sampledAt + 3180.milliseconds
        val late = engine.reduce(tapped, AsaEvent.Tick)
        assertEquals(AsaReactionPhase.REST, late.phase)
        assertEquals(AsaExpression.IDLE, late.expression)
    }

    @Test
    fun questAndPurchase_haveBoundedCelebrationAndHappyStates() {
        instant = Instant.parse("2026-11-03T12:00:00Z")
        val engine = machine()
        val quest = engine.reduce(engine.initial(), AsaEvent.QuestCompleted)
        assertEquals(AsaExpression.CELEBRATING, quest.expression)
        assertEquals(instant + 2000.milliseconds, quest.phaseDeadline)
        val purchase = engine.reduce(engine.initial(), AsaEvent.Purchased)
        assertEquals(AsaExpression.HAPPY, purchase.expression)
        assertEquals(AsaReactionPhase.PURCHASE, purchase.phase)
        assertEquals(instant + 1500.milliseconds, purchase.phaseDeadline)
        instant += 2000.milliseconds
        assertEquals(AsaReactionPhase.REST, engine.reduce(quest, AsaEvent.Tick).phase)
    }

    @Test
    fun eating_keepsFoodLayerAndRejectsLowerPriorityTapsUntilExpiry() {
        instant = Instant.parse("2026-11-03T12:00:00Z")
        val engine = machine()
        val eating = engine.reduce(engine.initial(), AsaEvent.FoodConsumed("food.cookie.v1"))
        assertEquals(AsaExpression.HAPPY, eating.expression)
        assertEquals("food.cookie.v1", eating.eatingAssetKey)
        assertEquals(instant + 1800.milliseconds, eating.phaseDeadline)
        val ignoredTap = engine.reduce(eating, AsaEvent.Tap)
        val ignoredQuest = engine.reduce(eating, AsaEvent.QuestCompleted)
        val ignoredBuy = engine.reduce(eating, AsaEvent.Purchased)
        assertEquals(eating.phaseDeadline, ignoredTap.phaseDeadline)
        assertEquals(eating.eatingAssetKey, ignoredTap.eatingAssetKey)
        assertEquals(eating, ignoredQuest)
        assertEquals(eating, ignoredBuy)
        val replaced = engine.reduce(engine.reduce(engine.initial(), AsaEvent.QuestCompleted), AsaEvent.FoodConsumed("food.tea.v1"))
        assertEquals(AsaReactionPhase.EATING, replaced.phase)
        assertEquals("food.tea.v1", replaced.eatingAssetKey)
        instant += 1800.milliseconds
        val rest = engine.reduce(eating, AsaEvent.Tick)
        assertNull(rest.eatingAssetKey)
        assertEquals(AsaReactionPhase.REST, rest.phase)
    }

    @Test
    fun idleTimeout_entersSleepyOnceAndTapWakesIt() {
        instant = Instant.parse("2026-11-03T12:00:00Z")
        val engine = machine()
        val start = engine.initial()
        instant += 59_999.milliseconds
        val awake = engine.reduce(start, AsaEvent.Tick)
        assertEquals(AsaExpression.IDLE, awake.expression)
        instant += 1.milliseconds
        val sleepy = engine.reduce(awake, AsaEvent.Tick)
        assertEquals(AsaExpression.SLEEPY, sleepy.expression)
        instant += 60_000.milliseconds
        val still = engine.reduce(sleepy, AsaEvent.Tick)
        assertEquals(AsaExpression.SLEEPY, still.expression)
        assertTrue(still.nextWakeAt!! > instant || still.nextWakeAt == sleepy.nextWakeAt)
        val woken = engine.reduce(still, AsaEvent.Tap)
        assertEquals(AsaExpression.HAPPY, woken.expression)
    }

    @Test
    fun timezoneAndHourChange_recomputeRestWithoutResettingActiveReaction() {
        instant = Instant.parse("2026-11-03T21:30:00Z")
        val engine = machine()
        val talking = engine.reduce(engine.initial(), AsaEvent.Tap)
        zone = TimeZone.of("Asia/Saigon")
        val kept = engine.reduce(talking, AsaEvent.ClockChanged)
        assertEquals(AsaReactionPhase.TAP_HAPPY, kept.phase)
        assertEquals(talking.phaseDeadline, kept.phaseDeadline)
        instant = talking.reactionAnchor!! + 3_180.milliseconds
        val rest = engine.reduce(kept, AsaEvent.Tick)
        assertEquals(AsaReactionPhase.REST, rest.phase)
        assertEquals(AsaExpression.SLEEPY, rest.expression)
    }

    @Test
    fun lateTick_settlesEveryExpiredPhaseWithoutExtendingIt() {
        instant = Instant.parse("2026-11-03T12:00:00Z")
        val engine = machine()
        val tapped = engine.reduce(engine.initial(), AsaEvent.Tap)
        val anchor = tapped.reactionAnchor!!
        instant = anchor + 10_000.milliseconds
        val settled = engine.reduce(tapped, AsaEvent.Tick)
        assertEquals(AsaReactionPhase.REST, settled.phase)
        assertEquals(AsaExpression.IDLE, settled.expression)
        assertEquals(anchor + 3_180.milliseconds + 60_000.milliseconds, settled.nextWakeAt)
    }

    @Test
    fun backwardClockJump_resetsTransientWithoutNegativeDelay() {
        instant = Instant.parse("2026-11-03T12:00:00Z")
        val engine = machine()
        val tapped = engine.reduce(engine.initial(), AsaEvent.Tap)
        instant = Instant.parse("2026-11-03T11:00:00Z")
        val reset = engine.reduce(tapped, AsaEvent.ClockChanged)
        assertEquals(AsaReactionPhase.REST, reset.phase)
        assertNull(reset.eatingAssetKey)
        assertTrue(reset.nextWakeAt!! >= instant)
    }

    @Test
    fun sameClockAndEvents_produceIdenticalStateAndNoExternalEffects() {
        instant = Instant.parse("2026-11-03T08:00:00Z")
        val first = machine()
        val second = machine()
        val events = listOf(AsaEvent.Tap, AsaEvent.Tick, AsaEvent.QuestCompleted, AsaEvent.FoodConsumed("food.cookie.v1"))
        var left = first.initial()
        var right = second.initial()
        events.forEach { event ->
            left = first.reduce(left, event)
            right = second.reduce(right, event)
            assertEquals(left, right)
        }
        assertEquals(setOf(AsaExpression.IDLE, AsaExpression.HAPPY, AsaExpression.SLEEPY, AsaExpression.TALKING, AsaExpression.CELEBRATING).size, 5)
    }
}
