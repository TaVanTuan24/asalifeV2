package io.github.tavantuan24.asalife.tts.ami

import kotlin.math.abs
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import org.junit.Test

class C4FinalProcessorTest {
    @Test
    fun matchesPythonFixture() {
        val bytes = javaClass.classLoader.getResourceAsStream("ami/c4_fixture.npz")!!.readBytes()
        val npz = Npy.readNpz(bytes)
        val input = npz.getValue("x").floats
        val expected = npz.getValue("y").floats
        val actual = C4FinalProcessor.process(input, 48_000)
        assertEquals(expected.size, actual.size)
        var max = 0f
        for (i in actual.indices) {
            val delta = abs(actual[i] - expected[i])
            if (delta > max) max = delta
        }
        assertTrue(max < 1.0e-3f, "max abs error $max")
    }
}
