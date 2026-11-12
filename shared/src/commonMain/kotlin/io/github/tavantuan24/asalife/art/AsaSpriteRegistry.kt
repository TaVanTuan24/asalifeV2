package io.github.tavantuan24.asalife.art

// Generated from art/asalife_assets_v3/manifest.json by scripts/sync-assets.py.
// Do not edit by hand. Re-run the sync script when the pack changes.

enum class AsaOutfitId { DEFAULT, PAJAMA, OFFICE }

enum class AsaStripState { IDLE, BLINK, TALKING, WAVE, CELEBRATE, WALK, SLEEPY, TYPING, EATING, SLEEPING, NAP }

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
        SpriteStrip("chibi_pajama_sleepy", "chibi_pajama_sleepy_6f_384", 6, 384, 384, 8, true, 341, false, listOf(true, true, true, true, true, true)),
        SpriteStrip("chibi_pajama_sleepy_beret", "chibi_pajama_sleepy_beret_6f_384", 6, 384, 448, 8, true, 405, true, listOf(true, true, true, true, true, true)),
        SpriteStrip("chibi_pajama_sleeping", "chibi_pajama_sleeping_6f_384", 6, 384, 384, 6, true, 341, false, listOf(true, true, true, true, true, true)),
        SpriteStrip("chibi_pajama_sleeping_beret", "chibi_pajama_sleeping_beret_6f_384", 6, 384, 448, 6, true, 405, true, listOf(true, true, true, true, true, true)),
        SpriteStrip("chibi_office_typing", "chibi_office_typing_8f_384", 8, 384, 384, 8, true, 341, false, listOf(true, true, true, true, true, true, true, true)),
        SpriteStrip("chibi_office_typing_beret", "chibi_office_typing_beret_8f_384", 8, 384, 448, 8, true, 405, true, listOf(true, true, true, true, true, true, true, true)),
        SpriteStrip("chibi_office_eating", "chibi_office_eating_6f_384", 6, 384, 384, 8, true, 341, false, listOf(true, true, true, true, true, true)),
        SpriteStrip("chibi_office_eating_beret", "chibi_office_eating_beret_6f_384", 6, 384, 448, 8, true, 405, true, listOf(true, true, true, true, true, true)),
        SpriteStrip("chibi_office_nap", "chibi_office_nap_6f_384", 6, 384, 384, 6, true, 341, false, listOf(true, true, true, true, true, true)),
        SpriteStrip("chibi_office_nap_beret", "chibi_office_nap_beret_6f_384", 6, 384, 448, 6, true, 405, true, listOf(true, true, true, true, true, true)),
    )

    private val byId = strips.associateBy { it.id }

    fun strip(outfit: AsaOutfitId, state: AsaStripState, beret: Boolean): SpriteStrip {
        val id = buildString {
            append("chibi_")
            append(outfit.name.lowercase())
            append('_')
            append(state.name.lowercase())
            if (beret) append("_beret")
        }
        return byId.getValue(id)
    }

    fun glassesOverlay(outfit: AsaOutfitId, state: AsaStripState): SpriteStrip {
        val body = strip(outfit, state, beret = false)
        val resource = "overlay_glasses_${outfit.name.lowercase()}_${state.name.lowercase()}_${body.frames}f_384"
        return body.copy(id = resource, resourceName = resource, frameHeight = BODY_HEIGHT, feetBaselineY = BODY_FEET_Y, beret = false)
    }
}
