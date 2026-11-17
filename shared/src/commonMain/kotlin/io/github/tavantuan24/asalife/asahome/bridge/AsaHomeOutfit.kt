package io.github.tavantuan24.asalife.asahome.bridge

import io.github.tavantuan24.asalife.domain.overlay.FloatingAsaOutfit

/**
 * Which outfit Asa wears in AsaHome. Kotlin decides and sends it in `scene.load.asa.outfit`
 * (contract v1, already in the scene API); the engine only draws it. AsaHome follows the same clock /
 * schedule rule as the floating bubble ([io.github.tavantuan24.asalife.domain.overlay.FloatingAsaScheduleAppearance]):
 * pajama in the night and wake-up blocks, office in the work and meal blocks, default otherwise.
 * Pajama has its own sit/read/sleep clips; office has its own sit/read clips. Office sleep still uses the default sleep clip. Desk-work falls back to the office sit clip until work art is approved.
 */
object AsaHomeOutfit {
    const val DEFAULT = "DEFAULT"
    const val PAJAMA = "PAJAMA"
    const val OFFICE = "OFFICE"
    private val KNOWN = setOf(DEFAULT, PAJAMA, OFFICE)

    fun fromSchedule(outfit: FloatingAsaOutfit): String = when (outfit) {
        FloatingAsaOutfit.PAJAMA -> PAJAMA
        FloatingAsaOutfit.OFFICE -> OFFICE
        FloatingAsaOutfit.DEFAULT -> DEFAULT
    }

    /** Anything unknown (or a provider failure upstream) is DEFAULT. */
    fun normalize(value: String?): String = value?.uppercase()?.takeIf { it in KNOWN } ?: DEFAULT
}
