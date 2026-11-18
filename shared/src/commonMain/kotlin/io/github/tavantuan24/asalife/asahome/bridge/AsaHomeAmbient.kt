package io.github.tavantuan24.asalife.asahome.bridge

import io.github.tavantuan24.asalife.domain.overlay.FloatingAsaSlot

/**
 * In-room schedule + lighting that Kotlin sends with `host.hello` / `scene.load` / `asa.command`.
 * Lighting follows the device clock (not the schedule slot), so a late work block can still be dusk.
 */
object AsaHomeAmbient {
    const val DAWN = "DAWN"
    const val DAY = "DAY"
    const val DUSK = "DUSK"
    const val NIGHT = "NIGHT"

    val SLOTS: Set<String> = FloatingAsaSlot.entries.map { it.name }.toSet()
    val LIGHTING: Set<String> = setOf(DAWN, DAY, DUSK, NIGHT)

    fun slotWire(slot: FloatingAsaSlot): String = slot.name

    fun normalizeSlot(value: String?): String =
        value?.uppercase()?.takeIf { it in SLOTS }.orEmpty()

    fun normalizeHour(value: Int): Int = value.coerceIn(0, 23)

    /** A1: whole minutes left in the current schedule block (rounded up), only within one day. */
    fun minutesLeft(value: Int?): Int? = value?.takeIf { it in 1..MINUTES_PER_DAY }

    /** Milliseconds until the appearance changes (FloatingAsaScheduleAppearance.millisUntilChange) to whole minutes. */
    fun minutesFromMillis(millis: Long): Int? = minutesLeft(((millis + 59_999L) / 60_000L).toInt())

    const val MINUTES_PER_DAY = 1440

    /** Device-clock lighting: dawn 5–6, day 7–16, dusk 17–18, night otherwise. */
    fun lighting(hour: Int): String = when (normalizeHour(hour)) {
        in 5..6 -> DAWN
        in 7..16 -> DAY
        in 17..18 -> DUSK
        else -> NIGHT
    }

    fun normalizeLighting(value: String?, hour: Int? = null): String {
        val named = value?.uppercase()?.takeIf { it in LIGHTING }
        if (named != null) return named
        return if (hour != null) lighting(hour) else DAY
    }
}
