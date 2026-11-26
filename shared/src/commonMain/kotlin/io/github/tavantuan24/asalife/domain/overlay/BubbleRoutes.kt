package io.github.tavantuan24.asalife.domain.overlay

object BubbleRoutes {
    const val EXTRA = "io.github.tavantuan24.asalife.extra.ROUTE"
    const val HOME = "Home"
    const val QUESTS = "Quests"
    const val ALARMS = "Alarms"
    const val SCHEDULE = "Schedule"
    val ALLOWED = setOf(HOME, QUESTS, ALARMS, SCHEDULE)

    fun parse(raw: String?): String? = raw?.takeIf { it in ALLOWED }
}
