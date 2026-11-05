package io.github.tavantuan24.asalife.domain.overlay

object BubbleRoutes {
    const val EXTRA = "io.github.tavantuan24.asalife.extra.ROUTE"
    const val HOME = "Home"
    const val QUESTS = "Quests"
    const val ALARMS = "Alarms"
    val ALLOWED = setOf(HOME, QUESTS, ALARMS)

    fun parse(raw: String?): String? = raw?.takeIf { it in ALLOWED }
}
