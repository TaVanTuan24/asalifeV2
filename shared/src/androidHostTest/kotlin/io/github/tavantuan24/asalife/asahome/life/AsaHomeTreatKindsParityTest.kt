package io.github.tavantuan24.asalife.asahome.life

import java.io.File
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import org.junit.Test

/**
 * Round K addendum 3: the engine's TreatProp (asahome/engine/room/treat_prop.gd) must know every
 * treat Kotlin offers. Its make() maps an unknown kind to "seed", so a menu kind missing from
 * TreatProp.KINDS put sunflower seeds on the floor (the cat's shrimp / chicken at 0d104b08).
 * JVM test: reads the repo file, like HomeGridParityTest.
 */
class AsaHomeTreatKindsParityTest {
    private val src: String by lazy {
        var dir: File? = File("").absoluteFile
        var file: File? = null
        while (dir != null && file == null) {
            val f = File(dir, "asahome/engine/room/treat_prop.gd")
            if (f.isFile) file = f
            dir = dir.parentFile
        }
        checkNotNull(file) { "treat_prop.gd not found" }.readText()
    }

    private fun constLine(name: String) = src.lines().first { it.startsWith("const $name := ") }
    private val quoted = Regex("\"([a-z_]+)\"")

    @Test
    fun everyMenuKind_isAnEngineTreatKind() {
        val kinds = quoted.findAll(constLine("KINDS")).map { it.groupValues[1] }.toSet()
        val missing = AsaHomeLifeRoundH.MENU.values.flatten().toSet() - kinds
        assertTrue(missing.isEmpty(), "TreatProp.KINDS lacks $missing (make() would draw seeds)")
        val files = quoted.findAll(constLine("SPRITE_FILE")).map { it.groupValues[1] }.chunked(2).associate { it[0] to it[1] }
        assertTrue((AsaHomeLifeRoundH.MENU.values.flatten().toSet() - files.keys).isEmpty(), "every menu kind has a SPRITE_FILE name: $files")
        assertEquals("sunflower_seeds", files["seed"])
    }

    @Test
    fun engineSpeciesMenu_mirrorsKotlinMenu() {
        val line = constLine("SPECIES_MENU")
        val engine = Regex("\"([a-z]+)\": \\[([^\\]]*)\\]").findAll(line).associate { m ->
            m.groupValues[1] to quoted.findAll(m.groupValues[2]).map { it.groupValues[1] }.toList()
        }
        assertEquals(AsaHomeLifeRoundH.MENU, engine)
    }

    /** Addendum 4: the painted chicken is a peach drumstick with a bone knob, so the words say so. */
    @Test
    fun chickenWords_matchTheDrumstickArt() {
        val c = checkNotNull(AsaHomeLifeRoundH.treat("chicken"))
        assertEquals("đùi gà luộc", c.name)
        assertEquals("boiled chicken drumstick", c.nameEn)
        assertTrue(AsaHomeLifeRoundK.BEHAVIOUR.getValue("chicken").second.contains("mềm, nhạt màu"))
        assertTrue(!AsaHomeLifeRoundK.BEHAVIOUR.getValue("chicken").second.contains("trắng"))
    }
}
