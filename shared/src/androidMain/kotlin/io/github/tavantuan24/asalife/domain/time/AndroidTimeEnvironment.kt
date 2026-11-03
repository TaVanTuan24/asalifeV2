package io.github.tavantuan24.asalife.domain.time

import kotlin.time.Clock
import kotlinx.datetime.TimeZone

object AndroidTimeZoneProvider : TimeZoneProvider {
    override fun current(): TimeZone = TimeZone.currentSystemDefault()
}

fun createAndroidTimeEnvironment(): TimeEnvironment =
    TimeEnvironment(
        clock = Clock.System,
        timeZoneProvider = AndroidTimeZoneProvider,
    )
