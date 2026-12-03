package io.github.tavantuan24.asalife.art

import io.github.tavantuan24.asalife.domain.overlay.FloatingAsaMotion
import io.github.tavantuan24.asalife.domain.overlay.FloatingAsaOutfit
import io.github.tavantuan24.asalife.domain.overlay.FloatingAsaScheduleAppearance
import io.github.tavantuan24.asalife.domain.overlay.FloatingAsaSlot
import io.github.tavantuan24.asalife.domain.schedule.DaySegment
import io.github.tavantuan24.asalife.domain.schedule.ScheduleCategory
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest

class FloatingAsaScheduleSpriteTest {
    private data class Approved(
        val outfit: AsaOutfitId,
        val state: AsaStripState,
        val resource: String,
        val cells: Int,
        val width: Int,
        val height: Int,
        val steps: Int,
        val loopMs: Long,
    )

    private val approved = listOf(
        Approved(AsaOutfitId.PAJAMA, AsaStripState.SLEEPY, "chibi_pajama_sleepy_17f_384", 17, 201, 392, 20, 3_490),
        Approved(AsaOutfitId.OFFICE, AsaStripState.TYPING, "chibi_office_typing_24f_384", 24, 384, 338, 24, 2_880),
        Approved(AsaOutfitId.OFFICE, AsaStripState.EATING, "chibi_office_eating_8f_384", 8, 266, 448, 11, 2_480),
        Approved(AsaOutfitId.OFFICE, AsaStripState.NAP, "chibi_office_nap_28f_384", 28, 384, 445, 28, 2_800),
        Approved(AsaOutfitId.DEFAULT, AsaStripState.DRINKING, "chibi_default_drinking_5f_384", 5, 214, 392, 16, 4_720),
        Approved(AsaOutfitId.PAJAMA, AsaStripState.SLEEPING, "chibi_pajama_sleeping_28f_384", 28, 384, 351, 28, 2_800),
    )

    @Test
    fun scheduleStrips_resolveGlassesBeretAndIgnoreShopOutfit() {
        approved.forEach { motion ->
            val plain = AsaSpriteRegistry.strip(motion.outfit, motion.state, beret = false)
            val beret = AsaSpriteRegistry.strip(motion.outfit, motion.state, beret = true)
            assertEquals(motion.resource, plain.resourceName, plain.id)
            // Approved art has no beret variant; a worn beret keeps the same strip.
            assertEquals(plain, beret, plain.id)
            assertEquals(motion.cells, plain.frames, plain.id)
            assertEquals(motion.width, plain.frameWidth, plain.id)
            assertEquals(motion.height, plain.frameHeight, plain.id)
            assertTrue(plain.frameWidth <= AsaSpriteRegistry.FRAME_WIDTH, plain.id)
            assertTrue(plain.frameHeight <= AsaSpriteRegistry.BERET_HEIGHT, plain.id)
            assertEquals(motion.steps, plain.timelineCells.size, plain.id)
            assertEquals(motion.steps, plain.timelineMs.size, plain.id)
            assertEquals(motion.loopMs, plain.timelineMs.sumOf { it.toLong() }, plain.id)
            assertEquals((0 until motion.cells).toSet(), plain.timelineCells.toSet(), plain.id)
            assertTrue(plain.columns in 1..8, plain.id)
            assertTrue(plain.loop, plain.id)
            // Glasses are baked into typing only; nothing draws the 384 overlay on these.
            assertTrue(plain.glassesVisible.none { it }, plain.id)
            val layout = AsaSpritePlayback.scheduleLayout(motion.outfit, motion.state, true, true, 0L, true)
            assertNull(layout.overlay, plain.id)
            assertFalse(layout.glassesVisible, plain.id)
        }
        val work = DaySegment("w", "Việc", ScheduleCategory.WORK, 9 * 60, 17 * 60, false)
        val appearance = FloatingAsaScheduleAppearance.resolveAppearance(
            nowMinute = 10 * 60,
            segments = listOf(work),
            wakeAlarmMinute = null,
            equippedBeret = true,
            equippedGlasses = false,
        )
        assertEquals(FloatingAsaSlot.WORK, appearance.slot)
        assertEquals(FloatingAsaOutfit.OFFICE, appearance.outfit)
        assertEquals(FloatingAsaMotion.TYPING, appearance.motion)
        val shopPajama = AssetCatalog.PAJAMA_OUTFIT
        assertEquals(AssetCatalog.OFFICE_OUTFIT, floatingBubbleOutfitAssetKey(shopPajama, appearance))
        assertNotEquals(shopPajama, floatingBubbleOutfitAssetKey(shopPajama, appearance))
        val layout = AsaSpritePlayback.scheduleLayout(
            outfit = appearance.outfit.toOutfitId(),
            state = appearance.motion.toStripState(),
            beret = appearance.wearBeret,
            glasses = appearance.wearGlasses,
            elapsedMs = 0L,
            motionAllowed = true,
        )
        assertEquals("chibi_office_typing", layout.strip.id)
        assertNull(layout.overlay)
        val nap = FloatingAsaScheduleAppearance.resolveAppearance(
            nowMinute = 12 * 60 + 30,
            segments = listOf(DaySegment("m", "Trưa", ScheduleCategory.MEAL, 12 * 60, 13 * 60, false)),
            wakeAlarmMinute = null,
            equippedBeret = true,
            equippedGlasses = false,
        )
        assertEquals(AsaStripState.NAP, nap.motion.toStripState())
        assertEquals("chibi_office_nap", AsaSpriteRegistry.strip(nap.outfit.toOutfitId(), nap.motion.toStripState(), true).id)
        val evening = FloatingAsaScheduleAppearance.resolveAppearance(19 * 60, emptyList(), null, true, true)
        assertEquals(AsaStripState.DRINKING, evening.motion.toStripState())
        assertEquals("chibi_default_drinking", AsaSpriteRegistry.strip(evening.outfit.toOutfitId(), evening.motion.toStripState(), true).id)
        val night = FloatingAsaScheduleAppearance.resolveAppearance(22 * 60, emptyList(), null, true, true)
        assertEquals("chibi_pajama_sleeping", AsaSpriteRegistry.strip(night.outfit.toOutfitId(), night.motion.toStripState(), true).id)
    }

    @Test
    fun scheduleTimeline_holdsEachCellForItsOwnDurationAndLoops() {
        val drink = AsaSpriteRegistry.strip(AsaOutfitId.DEFAULT, AsaStripState.DRINKING, beret = false)
        // evening_v7: 900 ms rest, 140, 140, 150, 750 ms sip, then back down; twice per loop.
        assertEquals(listOf(0, 1, 2, 3, 4, 3, 2, 1, 0, 1, 2, 3, 4, 3, 2, 1), drink.timelineCells)
        assertEquals(0, AsaSpritePlayback.cellAt(drink, 0L))
        assertEquals(0, AsaSpritePlayback.cellAt(drink, 899L))
        assertEquals(1, AsaSpritePlayback.cellAt(drink, 900L))
        assertEquals(4, AsaSpritePlayback.cellAt(drink, 900L + 140 + 140 + 150))
        assertEquals(4, AsaSpritePlayback.cellAt(drink, 900L + 140 + 140 + 150 + 749))
        assertEquals(3, AsaSpritePlayback.cellAt(drink, 900L + 140 + 140 + 150 + 750))
        assertEquals(1, AsaSpritePlayback.cellAt(drink, 4_719L))
        assertEquals(0, AsaSpritePlayback.cellAt(drink, 4_720L))
        assertEquals(1L, AsaSpritePlayback.millisUntilNextCell(drink, 899L))
        assertEquals(900L, AsaSpritePlayback.millisUntilNextCell(drink, 4_720L))

        val typing = AsaSpriteRegistry.strip(AsaOutfitId.OFFICE, AsaStripState.TYPING, beret = false)
        assertEquals(8, typing.columns)
        assertTrue(typing.timelineMs.all { it == 120 })
        assertEquals(0, AsaSpritePlayback.cellAt(typing, 119L))
        assertEquals(1, AsaSpritePlayback.cellAt(typing, 120L))
        assertEquals(23, AsaSpritePlayback.cellAt(typing, 2_879L))
        assertEquals(0, AsaSpritePlayback.cellAt(typing, 2_880L))
        assertEquals(120L, AsaSpritePlayback.millisUntilNextCell(typing, 2_880L))

        val sleepy = AsaSpriteRegistry.strip(AsaOutfitId.PAJAMA, AsaStripState.SLEEPY, beret = false)
        // Wide yawn holds 820 ms, then the cover runs back down the same cells.
        assertEquals(11, AsaSpritePlayback.cellAt(sleepy, sleepy.timelineMs.take(11).sum().toLong()))
        assertEquals(820, sleepy.timelineMs[11])

        // Reduced motion shows the first cell of the timeline.
        val still = AsaSpritePlayback.scheduleLayout(AsaOutfitId.DEFAULT, AsaStripState.DRINKING, false, false, 2_000L, false)
        assertEquals(0, still.frameIndex)
        // Old strips keep the fixed tick.
        val idle = AsaSpriteRegistry.strip(AsaOutfitId.DEFAULT, AsaStripState.IDLE, beret = false)
        assertEquals(AsaSpritePlayback.DEFAULT_TICK_MS, AsaSpritePlayback.millisUntilNextCell(idle, 10L))
    }

    @Test
    fun dragClips_followTheOutfit_holdTheLoop_andLandOnce() {
        val pajama = FloatingAsaScheduleAppearance.resolveAppearance(7 * 60, emptyList(), null, false, false)
        val office = FloatingAsaScheduleAppearance.resolveAppearance(10 * 60, emptyList(), null, false, false)
        val evening = FloatingAsaScheduleAppearance.resolveAppearance(19 * 60, emptyList(), null, true, true)
        val health = FloatingAsaScheduleAppearance.resolveAppearance(
            10 * 60,
            listOf(DaySegment("h", "Chạy", ScheduleCategory.HEALTH, 9 * 60, 11 * 60, false)),
            null,
            false,
            false,
        )
        assertEquals(AsaOutfitId.PAJAMA, floatingDragOutfit(pajama))
        assertEquals(AsaOutfitId.OFFICE, floatingDragOutfit(office))
        assertEquals(AsaOutfitId.DEFAULT, floatingDragOutfit(evening))
        assertEquals(AsaOutfitId.DEFAULT, floatingDragOutfit(health))
        assertEquals(AsaOutfitId.DEFAULT, floatingDragOutfit(null))
        assertNull(floatingDragStrip(office, FloatingAsaDragPhase.NONE))
        assertEquals("chibi_office_drag", floatingDragStrip(office, FloatingAsaDragPhase.HELD)?.id)
        assertEquals("chibi_office_land", floatingDragStrip(office, FloatingAsaDragPhase.LANDING)?.id)
        assertEquals("chibi_pajama_drag", floatingDragStrip(pajama, FloatingAsaDragPhase.HELD)?.id)
        assertEquals("chibi_default_land", floatingDragStrip(null, FloatingAsaDragPhase.LANDING)?.id)

        val standing = AsaSpriteRegistry.strip(AsaOutfitId.DEFAULT, AsaStripState.DRINKING, false)
        listOf(AsaOutfitId.PAJAMA, AsaOutfitId.OFFICE, AsaOutfitId.DEFAULT).forEach { outfit ->
            val held = AsaSpriteRegistry.strip(outfit, AsaStripState.DRAG, beret = true)
            val land = AsaSpriteRegistry.strip(outfit, AsaStripState.LAND, beret = true)
            // One cell size for every drag clip keeps the collar lift point still.
            assertEquals(214, held.frameWidth, held.id)
            assertEquals(448, held.frameHeight, held.id)
            assertEquals(held.frameWidth, land.frameWidth, land.id)
            assertEquals(held.frameHeight, land.frameHeight, land.id)
            // Same width as the standing evening cell: the shared scale keeps Asa's size.
            assertEquals(standing.frameWidth, held.frameWidth, held.id)
            assertTrue(held.loop, held.id)
            assertFalse(land.loop, land.id)
            assertEquals(listOf(0, 1, 2, 3, 4, 3, 2, 1, 0, 5, 6, 7, 6, 5), held.timelineCells, held.id)
            assertEquals(1_640L, AsaSpritePlayback.timelineMs(held), held.id)
            assertEquals(listOf(0, 1, 2, 3), land.timelineCells, land.id)
            assertEquals(listOf(140, 100, 200, 300), land.timelineMs, land.id)
            assertTrue(held.glassesVisible.none { it } && land.glassesVisible.none { it }, held.id)
            // The landing holds its last cell, then hands back to the schedule motion.
            assertEquals(3, AsaSpritePlayback.cellAt(land, 5_000L), land.id)
            assertEquals(AsaSpritePlayback.DEFAULT_TICK_MS, AsaSpritePlayback.millisUntilNextCell(land, 740L), land.id)
            assertEquals(1L, AsaSpritePlayback.millisUntilNextCell(land, 739L), land.id)
            // The held loop wraps.
            assertEquals(0, AsaSpritePlayback.cellAt(held, 1_640L), held.id)
        }
        assertFalse(floatingLandingDone(evening, 739L))
        assertTrue(floatingLandingDone(evening, 740L))
        assertEquals(FloatingAsaDragPhase.LANDING, floatingDragReleased(motionAllowed = true))
        assertEquals(FloatingAsaDragPhase.NONE, floatingDragReleased(motionAllowed = false))

        // Reduced motion: the held clip shows its first cell.
        val still = AsaSpritePlayback.scheduleLayout(AsaOutfitId.OFFICE, AsaStripState.DRAG, false, true, 900L, false)
        assertEquals(0, still.frameIndex)
        assertNull(still.overlay)
    }

    @Test
    fun cachedLandingTargets_fadeOnlyForSeatedAndLyingClips() = runTest {
        val office = AsaSpriteRegistry.strip(AsaOutfitId.OFFICE, AsaStripState.TYPING, false)
        val standing = AsaSpriteRegistry.strip(AsaOutfitId.DEFAULT, AsaStripState.DRINKING, false)
        val sleep = AsaSpriteRegistry.strip(AsaOutfitId.PAJAMA, AsaStripState.SLEEPING, false)
        for ((motion, strip) in listOf(FloatingAsaMotion.TYPING to office, FloatingAsaMotion.SLEEPING to sleep)) {
            assertEquals(FloatingLandingReturn.FADE, floatingLandingReturn(motion, strip, { true }) {
                error("Cached atlas should not be loaded again")
            })
        }
        assertEquals(FloatingLandingReturn.DIRECT, floatingLandingReturn(FloatingAsaMotion.DRINKING, standing, { true }) {
            error("Cached atlas should not be loaded again")
        })
    }

    @Test
    @OptIn(ExperimentalCoroutinesApi::class)
    fun uncachedLandingTarget_waitsForLoading_andReturnsDirectly() = runTest {
        val target = AsaSpriteRegistry.strip(AsaOutfitId.OFFICE, AsaStripState.TYPING, false)
        val loaded = CompletableDeferred<Unit>()
        val returning = async {
            floatingLandingReturn(FloatingAsaMotion.TYPING, target, { false }) { name ->
                assertEquals(target.resourceName, name)
                loaded.await()
            }
        }
        runCurrent()
        assertFalse(returning.isCompleted)
        loaded.complete(Unit)
        assertEquals(FloatingLandingReturn.DIRECT, returning.await())
    }

    @Test
    @OptIn(ExperimentalCoroutinesApi::class)
    fun failedLandingTarget_usesFallback_andNewGestureCanCancelAWait() = runTest {
        val target = AsaSpriteRegistry.strip(AsaOutfitId.PAJAMA, AsaStripState.SLEEPING, false)
        assertEquals(FloatingLandingReturn.FALLBACK, floatingLandingReturn(FloatingAsaMotion.SLEEPING, target, { false }) {
            error("Missing sprite")
        })
        val returning = async {
            floatingLandingReturn(FloatingAsaMotion.SLEEPING, target, { false }) { awaitCancellation() }
        }
        runCurrent()
        returning.cancel()
        returning.join()
        assertTrue(returning.isCancelled)
    }
}
