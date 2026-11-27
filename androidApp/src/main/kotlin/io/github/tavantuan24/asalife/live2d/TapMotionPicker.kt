package io.github.tavantuan24.asalife.live2d

import kotlin.random.Random

/** Which motion group a tap on Asa plays: a random reaction, never the same one twice in a row. */
object TapMotionPicker {
    @JvmField
    val GROUPS: List<String> = listOf("Happy", "Shy", "Nod", "Wave")

    /** [present] are the [GROUPS] the model ships; null when it has none (fall back to TapBody). */
    @JvmStatic
    @JvmOverloads
    fun pick(present: List<String>, last: String?, random: Random = Random.Default): String? =
        present.filter { it != last }.ifEmpty { present }.randomOrNull(random)
}
