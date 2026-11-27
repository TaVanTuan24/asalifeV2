package io.github.tavantuan24.asalife.live2d

import kotlin.random.Random
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertNull
import org.junit.Test

class TapMotionPickerTest {
    @Test
    fun picksAReactionThatIsNeverTheLastOne() {
        val random = Random(7)
        var last: String? = null
        val seen = mutableSetOf<String>()
        repeat(200) {
            val next = TapMotionPicker.pick(TapMotionPicker.GROUPS, last, random)!!
            assertNotEquals(last, next)
            seen += next
            last = next
        }
        assertEquals(TapMotionPicker.GROUPS.toSet(), seen)
    }

    @Test
    fun aSingleGroupRepeats_andNoGroupFallsBackToTapBody() {
        assertEquals("Nod", TapMotionPicker.pick(listOf("Nod"), "Nod"))
        assertNull(TapMotionPicker.pick(emptyList(), "Nod"))
    }
}
