package io.github.tavantuan24.asalife.platform

import kotlin.random.Random

object ChatIds {
    private val alphabet = "0123456789abcdef"

    fun new(random: Random = Random): String = buildString(32) {
        repeat(32) { append(alphabet[random.nextInt(alphabet.length)]) }
    }
}
