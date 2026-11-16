package io.github.tavantuan24.asalife.art

data class CharacterLayout(
    val strip: SpriteStrip,
    val overlay: SpriteStrip?,
    val overlayOffsetY: Int,
    val frameHeight: Int,
    val frameIndex: Int,
    val glassesVisible: Boolean,
)

enum class AsaFx {
    NONE,
    COINS,
    HEARTS,
    SPARKLE,
}

object AsaSpritePlayback {
    const val IDLE_CYCLE_MS = 4_500L

    fun frameIndex(elapsedMs: Long, frames: Int, fps: Int, loop: Boolean): Int {
        if (frames <= 1 || elapsedMs <= 0L || fps <= 0) return 0
        val frameMs = (1000L / fps).coerceAtLeast(1L)
        val raw = (elapsedMs / frameMs).toInt()
        return if (loop) {
            raw.mod(frames)
        } else {
            raw.coerceAtMost(frames - 1)
        }
    }

    /**
     * Cell shown at [elapsedMs] for a strip with a timeline: each step holds its
     * own duration, then the loop starts again at step 0. No blending between cells.
     * A strip without a timeline uses [frameIndex].
     */
    fun cellAt(strip: SpriteStrip, elapsedMs: Long): Int {
        val cells = strip.timelineCells
        val durations = strip.timelineMs
        if (cells.isEmpty() || cells.size != durations.size) {
            return frameIndex(elapsedMs, strip.frames, strip.fps, strip.loop)
        }
        val total = durations.sumOf { it.toLong().coerceAtLeast(1L) }
        val safe = elapsedMs.coerceAtLeast(0L)
        var position = if (strip.loop) safe % total else safe.coerceAtMost(total - 1)
        for (step in cells.indices) {
            val hold = durations[step].toLong().coerceAtLeast(1L)
            if (position < hold) return cells[step]
            position -= hold
        }
        return cells.last()
    }

    /**
     * How long the current cell stays up, so the bubble redraws on each cell change
     * instead of a fixed tick (a 125 ms tick would drop 40 ms typing cells).
     * Strips without a timeline, and a one-shot strip that has finished, keep [DEFAULT_TICK_MS].
     */
    fun millisUntilNextCell(strip: SpriteStrip, elapsedMs: Long): Long {
        val durations = strip.timelineMs
        if (strip.timelineCells.isEmpty() || strip.timelineCells.size != durations.size) return DEFAULT_TICK_MS
        val total = timelineMs(strip)
        val safe = elapsedMs.coerceAtLeast(0L)
        if (!strip.loop && safe >= total) return DEFAULT_TICK_MS
        var position = if (strip.loop) safe % total else safe
        for (duration in durations) {
            val hold = duration.toLong().coerceAtLeast(1L)
            if (position < hold) return (hold - position).coerceAtLeast(1L)
            position -= hold
        }
        return 1L
    }

    const val DEFAULT_TICK_MS = 125L

    /** Length of one pass through a timeline strip, 0 when it has none. */
    fun timelineMs(strip: SpriteStrip): Long = strip.timelineMs.sumOf { it.toLong().coerceAtLeast(1L) }

    /**
     * Home and shop reactions. The schedule bubble does not use this mapping;
     * it plays [scheduleLayout] (sleepy, sleep, typing, eating, nap, evening drink).
     * - idle rest: idle, with blink interleaved
     * - sleepy expression: blink, held on the closed-eye frame
     * - happy and tap: wave
     * - talking: talking
     * - celebrating and purchase: celebrate
     * - eating reaction: the talking strip, but only the chew visemes (closed and O).
     *   Talking's still pose is the E smile, so eating must not hold that frame.
     *   Hearts play on top.
     * A frozen frame uses a pose that is visibly that strip (open mouth, raised arm, jump),
     * not the neutral first frame. Eating holds the round O mouth.
     */
    fun stripState(expression: AsaExpression, phase: AsaReactionPhase): AsaStripState = when (phase) {
        AsaReactionPhase.EATING -> AsaStripState.TALKING
        AsaReactionPhase.PURCHASE, AsaReactionPhase.CELEBRATING -> AsaStripState.CELEBRATE
        AsaReactionPhase.TAP_HAPPY -> AsaStripState.WAVE
        AsaReactionPhase.TALKING -> AsaStripState.TALKING
        AsaReactionPhase.REST -> when (expression) {
            AsaExpression.HAPPY -> AsaStripState.WAVE
            AsaExpression.TALKING -> AsaStripState.TALKING
            AsaExpression.CELEBRATING -> AsaStripState.CELEBRATE
            AsaExpression.SLEEPY -> AsaStripState.BLINK
            AsaExpression.IDLE -> AsaStripState.IDLE
        }
    }

    fun fxFor(phase: AsaReactionPhase): AsaFx = when (phase) {
        AsaReactionPhase.PURCHASE -> AsaFx.COINS
        AsaReactionPhase.CELEBRATING -> AsaFx.SPARKLE
        AsaReactionPhase.EATING -> AsaFx.HEARTS
        else -> AsaFx.NONE
    }

    fun layout(
        outfitAssetKey: String,
        headwearAssetKey: String?,
        eyewearAssetKey: String?,
        expression: AsaExpression,
        phase: AsaReactionPhase,
        elapsedMs: Long,
        motionAllowed: Boolean,
    ): CharacterLayout {
        val outfit = AssetCatalog.outfitId(outfitAssetKey)
        val beret = AssetCatalog.resolveHeadwearKey(headwearAssetKey) != null
        val glasses = AssetCatalog.resolveEyewearKey(eyewearAssetKey) != null
        val played = playedState(expression, phase, elapsedMs, motionAllowed)
        val strip = AsaSpriteRegistry.strip(outfit, played.state, beret)
        val index = when {
            played.holdFrame != null -> played.holdFrame
            !motionAllowed -> stillFrame(played.state, strip.frames)
            else -> frameIndex(played.elapsedMs, strip.frames, strip.fps, strip.loop)
        }.coerceIn(0, strip.frames - 1)
        val visible = glasses && strip.glassesVisible.getOrElse(index) { false }
        val overlay = if (visible) AsaSpriteRegistry.glassesOverlay(outfit, played.state) else null
        return CharacterLayout(
            strip = strip,
            overlay = overlay,
            overlayOffsetY = if (beret) AsaSpriteRegistry.BERET_GLASSES_OFFSET_Y else 0,
            frameHeight = strip.frameHeight,
            frameIndex = index,
            glassesVisible = visible,
        )
    }

    /**
     * Floating-bubble schedule pose. One looping strip, glasses when [glasses] is set
     * and the frame keeps them visible. Beret uses the baked beret strip when the pack
     * has one. The approved schedule motions play their own timeline (per-cell holds),
     * bake glasses only into typing, and show the first cell when motion is off.
     */
    fun scheduleLayout(
        outfit: AsaOutfitId,
        state: AsaStripState,
        beret: Boolean,
        glasses: Boolean,
        elapsedMs: Long,
        motionAllowed: Boolean,
    ): CharacterLayout {
        val strip = AsaSpriteRegistry.strip(outfit, state, beret)
        val index = if (motionAllowed) {
            cellAt(strip, elapsedMs.coerceAtLeast(0L))
        } else if (strip.timelineCells.isNotEmpty()) {
            strip.timelineCells.first()
        } else {
            stillFrame(state, strip.frames)
        }.coerceIn(0, strip.frames - 1)
        val visible = glasses && strip.glassesVisible.getOrElse(index) { false }
        val overlay = if (visible) AsaSpriteRegistry.glassesOverlay(outfit, state) else null
        return CharacterLayout(
            strip = strip,
            overlay = overlay,
            overlayOffsetY = if (beret) AsaSpriteRegistry.BERET_GLASSES_OFFSET_Y else 0,
            frameHeight = strip.frameHeight,
            frameIndex = index,
            glassesVisible = visible,
        )
    }

    fun stillFrame(state: AsaStripState, frames: Int): Int {
        val preferred = when (state) {
            AsaStripState.TALKING -> 2
            AsaStripState.WAVE -> 2
            AsaStripState.CELEBRATE -> 2
            AsaStripState.BLINK -> 2
            AsaStripState.SLEEPY -> 2
            AsaStripState.EATING -> 2
            AsaStripState.IDLE, AsaStripState.WALK, AsaStripState.TYPING, AsaStripState.SLEEPING, AsaStripState.NAP, AsaStripState.DRINKING,
            AsaStripState.DRAG, AsaStripState.LAND -> 0
        }
        return preferred.coerceIn(0, (frames - 1).coerceAtLeast(0))
    }

    private data class Played(val state: AsaStripState, val elapsedMs: Long, val holdFrame: Int?)

    private fun playedState(
        expression: AsaExpression,
        phase: AsaReactionPhase,
        elapsedMs: Long,
        motionAllowed: Boolean,
    ): Played {
        val safeElapsed = elapsedMs.coerceAtLeast(0L)
        if (phase == AsaReactionPhase.EATING) {
            return Played(AsaStripState.TALKING, safeElapsed, holdFrame = chewFrame(safeElapsed, motionAllowed))
        }
        if (phase == AsaReactionPhase.REST && expression == AsaExpression.SLEEPY) {
            // TEMP mapping (D5): hold the closed-eye frame of blink.
            return Played(AsaStripState.BLINK, safeElapsed, holdFrame = 2)
        }
        if (phase == AsaReactionPhase.REST && expression == AsaExpression.IDLE && motionAllowed) {
            val blink = AsaSpriteRegistry.strip(AsaOutfitId.DEFAULT, AsaStripState.BLINK, beret = false)
            val blinkMs = blink.frames * (1000L / blink.fps).coerceAtLeast(1L)
            val position = safeElapsed % IDLE_CYCLE_MS
            val blinkStart = IDLE_CYCLE_MS - blinkMs
            if (position >= blinkStart) {
                return Played(AsaStripState.BLINK, position - blinkStart, holdFrame = null)
            }
        }
        return Played(stripState(expression, phase), safeElapsed, holdFrame = null)
    }

    /**
     * Chew cycle on the talking strip. Visemes: closed = 0, E smile = 2, O = 3.
     * A still eat holds O so it is not the same smile talking freezes on.
     */
    private fun chewFrame(elapsedMs: Long, motionAllowed: Boolean): Int {
        val closed = AsaSpriteRegistry.TALKING_VISEMES.getValue("closed")
        val round = AsaSpriteRegistry.TALKING_VISEMES.getValue("O")
        if (!motionAllowed) return round
        val frameMs = (1000L / 8).coerceAtLeast(1L)
        val step = (elapsedMs / frameMs).toInt()
        return if (step % 2 == 0) closed else round
    }
}
