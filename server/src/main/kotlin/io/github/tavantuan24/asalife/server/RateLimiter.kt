package io.github.tavantuan24.asalife.server

import java.time.Instant
import java.time.ZoneOffset

sealed interface RateDecision {
    data object Allowed : RateDecision

    data class Blocked(val scope: String) : RateDecision
}

class RateLimiter(
    private val database: ChatDatabase,
    private val installLimitPerDay: Int,
    private val ipLimitPerDay: Int,
    private val clock: () -> Long = { System.currentTimeMillis() },
) {
    fun acquire(installId: String, ip: String): RateDecision {
        val day = Instant.ofEpochMilli(clock()).atZone(ZoneOffset.UTC).toLocalDate().toString()
        val installCount = database.incrementBucket("install:$installId", day)
        val ipCount = database.incrementBucket("ip:$ip", day)
        if (installCount > installLimitPerDay) return RateDecision.Blocked("install")
        if (ipCount > ipLimitPerDay) return RateDecision.Blocked("ip")
        return RateDecision.Allowed
    }
}
