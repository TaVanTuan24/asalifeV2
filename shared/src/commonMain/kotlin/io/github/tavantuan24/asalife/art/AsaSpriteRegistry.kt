package io.github.tavantuan24.asalife.art

// Generated from art/asalife_assets_v3/manifest.json by scripts/sync-assets.py.
// Do not edit by hand. Re-run the sync script when the pack changes.

enum class AsaOutfitId { DEFAULT, PAJAMA, OFFICE }

enum class AsaStripState { IDLE, BLINK, TALKING, WAVE, CELEBRATE, WALK, SLEEPY, TYPING, EATING, SLEEPING, NAP, DRINKING, DRAG, LAND }

data class SpriteStrip(
    val id: String,
    val resourceName: String,
    val frames: Int,
    val frameWidth: Int,
    val frameHeight: Int,
    val fps: Int,
    val loop: Boolean,
    val feetBaselineY: Int,
    val beret: Boolean,
    val glassesVisible: List<Boolean>,
    /** Cells per row. Strips without a timeline are one row. */
    val columns: Int = frames,
    /** Play order as cell indices, each with its own duration. Empty plays every cell at [fps]. */
    val timelineCells: List<Int> = emptyList(),
    val timelineMs: List<Int> = emptyList(),
)

object AsaSpriteRegistry {
    const val FRAME_WIDTH = 384
    const val BODY_HEIGHT = 384
    const val BERET_HEIGHT = 448
    const val BODY_FEET_Y = 341
    const val BERET_FEET_Y = 405
    const val BERET_GLASSES_OFFSET_Y = BERET_HEIGHT - BODY_HEIGHT
    // TEMP mapping (D5): talking visemes closed=0, A=1, E=2, O=3.
    val TALKING_VISEMES = mapOf("closed" to 0, "A" to 1, "E" to 2, "O" to 3)

    val strips: List<SpriteStrip> = listOf(
        SpriteStrip("chibi_default_blink", "chibi_default_blink_4f_384", 4, 384, 384, 12, false, 341, false, listOf(true, true, true, true)),
        SpriteStrip("chibi_default_celebrate", "chibi_default_celebrate_6f_384", 6, 384, 384, 8, false, 341, false, listOf(true, true, true, true, true, true)),
        SpriteStrip("chibi_default_idle", "chibi_default_idle_6f_384", 6, 384, 384, 8, true, 341, false, listOf(true, true, true, true, true, true)),
        SpriteStrip("chibi_default_talking", "chibi_default_talking_6f_384", 6, 384, 384, 8, true, 341, false, listOf(true, true, true, true, true, true)),
        SpriteStrip("chibi_default_walk", "chibi_default_walk_8f_384", 8, 384, 384, 8, true, 341, false, listOf(false, false, false, false, false, false, false, false)),
        SpriteStrip("chibi_default_wave", "chibi_default_wave_6f_384", 6, 384, 384, 8, false, 341, false, listOf(true, true, true, true, true, true)),
        SpriteStrip("chibi_office_blink", "chibi_office_blink_4f_384", 4, 384, 384, 12, false, 341, false, listOf(true, true, true, true)),
        SpriteStrip("chibi_office_celebrate", "chibi_office_celebrate_6f_384", 6, 384, 384, 8, false, 341, false, listOf(true, true, true, true, true, true)),
        SpriteStrip("chibi_office_idle", "chibi_office_idle_6f_384", 6, 384, 384, 8, true, 341, false, listOf(true, true, true, true, true, true)),
        SpriteStrip("chibi_office_talking", "chibi_office_talking_6f_384", 6, 384, 384, 8, true, 341, false, listOf(true, true, true, true, true, true)),
        SpriteStrip("chibi_office_walk", "chibi_office_walk_8f_384", 8, 384, 384, 8, true, 341, false, listOf(false, false, false, false, false, false, false, false)),
        SpriteStrip("chibi_office_wave", "chibi_office_wave_6f_384", 6, 384, 384, 8, false, 341, false, listOf(true, true, true, true, true, true)),
        SpriteStrip("chibi_pajama_blink", "chibi_pajama_blink_4f_384", 4, 384, 384, 12, false, 341, false, listOf(true, true, true, true)),
        SpriteStrip("chibi_pajama_celebrate", "chibi_pajama_celebrate_6f_384", 6, 384, 384, 8, false, 341, false, listOf(true, true, true, true, true, true)),
        SpriteStrip("chibi_pajama_idle", "chibi_pajama_idle_6f_384", 6, 384, 384, 8, true, 341, false, listOf(true, true, true, true, true, true)),
        SpriteStrip("chibi_pajama_talking", "chibi_pajama_talking_6f_384", 6, 384, 384, 8, true, 341, false, listOf(true, true, true, true, true, true)),
        SpriteStrip("chibi_pajama_walk", "chibi_pajama_walk_8f_384", 8, 384, 384, 8, true, 341, false, listOf(false, false, false, false, false, false, false, false)),
        SpriteStrip("chibi_pajama_wave", "chibi_pajama_wave_6f_384", 6, 384, 384, 8, false, 341, false, listOf(true, true, true, true, true, true)),
        SpriteStrip("chibi_default_idle_beret", "chibi_default_idle_beret_6f_384", 6, 384, 448, 8, true, 405, true, listOf(true, true, true, true, true, true)),
        SpriteStrip("chibi_default_blink_beret", "chibi_default_blink_beret_4f_384", 4, 384, 448, 12, false, 405, true, listOf(true, true, true, true)),
        SpriteStrip("chibi_default_talking_beret", "chibi_default_talking_beret_6f_384", 6, 384, 448, 8, true, 405, true, listOf(true, true, true, true, true, true)),
        SpriteStrip("chibi_default_wave_beret", "chibi_default_wave_beret_6f_384", 6, 384, 448, 8, false, 405, true, listOf(true, true, true, true, true, true)),
        SpriteStrip("chibi_default_celebrate_beret", "chibi_default_celebrate_beret_6f_384", 6, 384, 448, 8, false, 405, true, listOf(true, true, true, true, true, true)),
        SpriteStrip("chibi_default_walk_beret", "chibi_default_walk_beret_8f_384", 8, 384, 448, 8, true, 405, true, listOf(false, false, false, false, false, false, false, false)),
        SpriteStrip("chibi_pajama_idle_beret", "chibi_pajama_idle_beret_6f_384", 6, 384, 448, 8, true, 405, true, listOf(true, true, true, true, true, true)),
        SpriteStrip("chibi_pajama_blink_beret", "chibi_pajama_blink_beret_4f_384", 4, 384, 448, 12, false, 405, true, listOf(true, true, true, true)),
        SpriteStrip("chibi_pajama_talking_beret", "chibi_pajama_talking_beret_6f_384", 6, 384, 448, 8, true, 405, true, listOf(true, true, true, true, true, true)),
        SpriteStrip("chibi_pajama_wave_beret", "chibi_pajama_wave_beret_6f_384", 6, 384, 448, 8, false, 405, true, listOf(true, true, true, true, true, true)),
        SpriteStrip("chibi_pajama_celebrate_beret", "chibi_pajama_celebrate_beret_6f_384", 6, 384, 448, 8, false, 405, true, listOf(true, true, true, true, true, true)),
        SpriteStrip("chibi_pajama_walk_beret", "chibi_pajama_walk_beret_8f_384", 8, 384, 448, 8, true, 405, true, listOf(false, false, false, false, false, false, false, false)),
        SpriteStrip("chibi_office_idle_beret", "chibi_office_idle_beret_6f_384", 6, 384, 448, 8, true, 405, true, listOf(true, true, true, true, true, true)),
        SpriteStrip("chibi_office_blink_beret", "chibi_office_blink_beret_4f_384", 4, 384, 448, 12, false, 405, true, listOf(true, true, true, true)),
        SpriteStrip("chibi_office_talking_beret", "chibi_office_talking_beret_6f_384", 6, 384, 448, 8, true, 405, true, listOf(true, true, true, true, true, true)),
        SpriteStrip("chibi_office_wave_beret", "chibi_office_wave_beret_6f_384", 6, 384, 448, 8, false, 405, true, listOf(true, true, true, true, true, true)),
        SpriteStrip("chibi_office_celebrate_beret", "chibi_office_celebrate_beret_6f_384", 6, 384, 448, 8, false, 405, true, listOf(true, true, true, true, true, true)),
        SpriteStrip("chibi_office_walk_beret", "chibi_office_walk_beret_8f_384", 8, 384, 448, 8, true, 405, true, listOf(false, false, false, false, false, false, false, false)),
        SpriteStrip("chibi_pajama_sleepy", "chibi_pajama_sleepy_17f_384", 17, 201, 392, 10, true, 392, false, listOf(false, false, false, false, false, false, false, false, false, false, false, false, false, false, false, false, false), 8, listOf(0, 1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 11, 10, 9, 8, 12, 13, 14, 15, 16), listOf(520, 130, 620, 80, 80, 90, 90, 80, 90, 100, 110, 820, 100, 90, 80, 80, 80, 80, 80, 90)),
        SpriteStrip("chibi_office_typing", "chibi_office_typing_72f_384", 72, 384, 338, 10, true, 338, false, listOf(false, false, false, false, false, false, false, false, false, false, false, false, false, false, false, false, false, false, false, false, false, false, false, false, false, false, false, false, false, false, false, false, false, false, false, false, false, false, false, false, false, false, false, false, false, false, false, false, false, false, false, false, false, false, false, false, false, false, false, false, false, false, false, false, false, false, false, false, false, false, false, false), 8, listOf(0, 1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 11, 12, 13, 14, 15, 16, 17, 18, 19, 20, 21, 22, 23, 24, 25, 26, 27, 28, 29, 30, 31, 32, 33, 34, 35, 36, 37, 38, 39, 40, 41, 42, 43, 44, 45, 46, 47, 48, 49, 50, 51, 52, 53, 54, 55, 56, 57, 58, 59, 60, 61, 62, 63, 64, 65, 66, 67, 68, 69, 70, 71), listOf(40, 40, 40, 40, 40, 40, 40, 40, 40, 40, 40, 40, 40, 40, 40, 40, 40, 40, 40, 40, 40, 40, 40, 40, 40, 40, 40, 40, 40, 40, 40, 40, 40, 40, 40, 40, 40, 40, 40, 40, 40, 40, 40, 40, 40, 40, 40, 40, 40, 40, 40, 40, 40, 40, 40, 40, 40, 40, 40, 40, 40, 40, 40, 40, 40, 40, 40, 40, 40, 40, 40, 40)),
        SpriteStrip("chibi_office_eating", "chibi_office_eating_8f_384", 8, 266, 448, 10, true, 448, false, listOf(false, false, false, false, false, false, false, false), 8, listOf(0, 1, 2, 3, 4, 5, 6, 5, 6, 5, 7), listOf(340, 120, 110, 130, 420, 220, 180, 220, 180, 300, 260)),
        SpriteStrip("chibi_office_nap", "chibi_office_nap_28f_384", 28, 384, 445, 10, true, 445, false, listOf(false, false, false, false, false, false, false, false, false, false, false, false, false, false, false, false, false, false, false, false, false, false, false, false, false, false, false, false), 8, listOf(0, 1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 11, 12, 13, 14, 15, 16, 17, 18, 19, 20, 21, 22, 23, 24, 25, 26, 27), listOf(100, 100, 100, 100, 100, 100, 100, 100, 100, 100, 100, 100, 100, 100, 100, 100, 100, 100, 100, 100, 100, 100, 100, 100, 100, 100, 100, 100)),
        SpriteStrip("chibi_default_drinking", "chibi_default_drinking_5f_384", 5, 214, 392, 10, true, 392, false, listOf(false, false, false, false, false), 5, listOf(0, 1, 2, 3, 4, 3, 2, 1, 0, 1, 2, 3, 4, 3, 2, 1), listOf(900, 140, 140, 150, 750, 150, 140, 140, 650, 140, 140, 150, 700, 150, 140, 140)),
        SpriteStrip("chibi_pajama_sleeping", "chibi_pajama_sleeping_28f_384", 28, 384, 351, 10, true, 351, false, listOf(false, false, false, false, false, false, false, false, false, false, false, false, false, false, false, false, false, false, false, false, false, false, false, false, false, false, false, false), 8, listOf(0, 1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 11, 12, 13, 14, 15, 16, 17, 18, 19, 20, 21, 22, 23, 24, 25, 26, 27), listOf(100, 100, 100, 100, 100, 100, 100, 100, 100, 100, 100, 100, 100, 100, 100, 100, 100, 100, 100, 100, 100, 100, 100, 100, 100, 100, 100, 100)),
        SpriteStrip("chibi_pajama_drag", "chibi_pajama_drag_8f_384", 8, 214, 448, 10, true, 448, false, listOf(false, false, false, false, false, false, false, false), 8, listOf(0, 1, 2, 3, 4, 3, 2, 1, 0, 5, 6, 7, 6, 5), listOf(120, 100, 100, 100, 200, 100, 100, 100, 120, 100, 100, 200, 100, 100)),
        SpriteStrip("chibi_pajama_land", "chibi_pajama_land_4f_384", 4, 214, 448, 10, false, 448, false, listOf(false, false, false, false), 4, listOf(0, 1, 2, 3), listOf(140, 100, 200, 700)),
        SpriteStrip("chibi_office_drag", "chibi_office_drag_8f_384", 8, 214, 448, 10, true, 448, false, listOf(false, false, false, false, false, false, false, false), 8, listOf(0, 1, 2, 3, 4, 3, 2, 1, 0, 5, 6, 7, 6, 5), listOf(120, 100, 100, 100, 200, 100, 100, 100, 120, 100, 100, 200, 100, 100)),
        SpriteStrip("chibi_office_land", "chibi_office_land_4f_384", 4, 214, 448, 10, false, 448, false, listOf(false, false, false, false), 4, listOf(0, 1, 2, 3), listOf(140, 100, 200, 700)),
        SpriteStrip("chibi_default_drag", "chibi_default_drag_8f_384", 8, 214, 448, 10, true, 448, false, listOf(false, false, false, false, false, false, false, false), 8, listOf(0, 1, 2, 3, 4, 3, 2, 1, 0, 5, 6, 7, 6, 5), listOf(120, 100, 100, 100, 200, 100, 100, 100, 120, 100, 100, 200, 100, 100)),
        SpriteStrip("chibi_default_land", "chibi_default_land_4f_384", 4, 214, 448, 10, false, 448, false, listOf(false, false, false, false), 4, listOf(0, 1, 2, 3), listOf(140, 100, 200, 700)),
    )

    private val byId = strips.associateBy { it.id }

    /**
     * A beret request falls back to the plain strip when the pack has no beret
     * variant (the approved floating schedule motions are drawn without one).
     */
    fun strip(outfit: AsaOutfitId, state: AsaStripState, beret: Boolean): SpriteStrip {
        val id = buildString {
            append("chibi_")
            append(outfit.name.lowercase())
            append('_')
            append(state.name.lowercase())
        }
        if (beret) byId[id + "_beret"]?.let { return it }
        return byId.getValue(id)
    }

    fun glassesOverlay(outfit: AsaOutfitId, state: AsaStripState): SpriteStrip {
        val body = strip(outfit, state, beret = false)
        val resource = "overlay_glasses_${outfit.name.lowercase()}_${state.name.lowercase()}_${body.frames}f_384"
        return body.copy(id = resource, resourceName = resource, frameHeight = BODY_HEIGHT, feetBaselineY = BODY_FEET_Y, beret = false)
    }
}
