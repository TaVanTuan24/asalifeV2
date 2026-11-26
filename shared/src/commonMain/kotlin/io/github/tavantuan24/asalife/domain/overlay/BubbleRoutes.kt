package io.github.tavantuan24.asalife.domain.overlay

object BubbleRoutes {
    const val EXTRA = "io.github.tavantuan24.asalife.extra.ROUTE"
    const val HOME = "Home"
    const val QUESTS = "Quests"
    const val ALARMS = "Alarms"

    /** AsaHome engine `event.ui OPEN_SHOP`: AsaHome hub on the furniture shop. */
    const val ASAHOME_SHOP = "AsaHomeShop"

    /** Wave 3: visit invite notification and home-screen widget. Opens the AsaHome hub (never auto-starts the engine). */
    const val ASAHOME = "AsaHome"
    val ALLOWED = setOf(HOME, QUESTS, ALARMS, ASAHOME_SHOP, ASAHOME)

    fun parse(raw: String?): String? = raw?.takeIf { it in ALLOWED }
}
