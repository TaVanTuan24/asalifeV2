package io.github.tavantuan24.asalife.nudge

import io.github.tavantuan24.asalife.domain.nudge.NudgeRandom
import java.security.SecureRandom

class SecureNudgeRandom : NudgeRandom {
    private val random = SecureRandom()

    override fun nextLong(origin: Long, bound: Long): Long {
        val span = bound - origin
        if (span <= 0L) error("empty range")
        val mask = span - 1L
        if (span and mask == 0L) {
            return origin + (random.nextLong() and mask)
        }
        var bits = random.nextLong() ushr 1
        var candidate = bits % span
        while (bits + mask - candidate < 0L) {
            bits = random.nextLong() ushr 1
            candidate = bits % span
        }
        return origin + candidate
    }

    override fun nextInt(bound: Int): Int = random.nextInt(bound)
}
