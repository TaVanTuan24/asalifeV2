package io.github.tavantuan24.asalife.asahome.bridge

import io.github.tavantuan24.asalife.domain.overlay.FloatingAsaOutfit

/**
 * vc20: which outfit Asa wears in AsaHome. Kotlin decides and sends it in `scene.load.asa.outfit`
 * (contract v1, already in the scene API); the engine only draws it. AsaHome follows the same clock /
 * schedule rule as the floating bubble ([io.github.tavantuan24.asalife.domain.overlay.FloatingAsaScheduleAppearance]):
 * pajama in the night and wake-up blocks, default otherwise. OFFICE has no AsaHome art yet, so it is
 * sent as DEFAULT until the office sheets are approved ([OFFICE_ART] flips that).
 */
object AsaHomeOutfit {
    const val DEFAULT = "DEFAULT"
    const val PAJAMA = "PAJAMA"
    const val OFFICE = "OFFICE"
    private const val OFFICE_ART = false
    private val KNOWN = setOf(DEFAULT, PAJAMA, OFFICE)

    fun fromSchedule(outfit: FloatingAsaOutfit): String = when (outfit) {
        FloatingAsaOutfit.PAJAMA -> PAJAMA
        FloatingAsaOutfit.OFFICE -> if (OFFICE_ART) OFFICE else DEFAULT
        FloatingAsaOutfit.DEFAULT -> DEFAULT
    }

    /** Anything unknown (or a provider failure upstream) is DEFAULT. */
    fun normalize(value: String?): String = value?.uppercase()?.takeIf { it in KNOWN } ?: DEFAULT
}
