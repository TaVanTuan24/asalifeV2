package io.github.tavantuan24.asalife.platform

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull

class Live2DModelLoaderTest {
    @Test
    fun relativePaths_stayInsideTheModelDirectory() {
        val text = checkNotNull(
            Live2DModelLoaderTest::class.java.classLoader?.getResourceAsStream("live2d/sample.model3.json"),
        ).bufferedReader().use { it.readText() }
        val model = Live2DModelJson.parse("live2d/sample/Sample.model3.json", text)
        assertEquals("live2d/sample/Sample.moc3", model.mocPath)
        assertEquals(listOf("live2d/sample/Sample.2048/texture_00.png"), model.texturePaths)
        assertEquals("live2d/sample/Sample.physics3.json", model.physicsPath)
        assertNull(model.posePath)
        assertEquals(listOf("live2d/sample/motions/idle.motion3.json"), model.motionGroups["Idle"])
        assertEquals(listOf("live2d/sample/motions/tap.motion3.json"), model.motionGroups["TapBody"])
        assertEquals(listOf("Body"), model.hitAreaNames)
    }

    @Test
    fun parentSegments_areRejected() {
        val json = """
            {"FileReferences":{"Moc":"../secret.moc3","Textures":[]}}
        """.trimIndent()
        assertFailsWith<IllegalStateException> {
            Live2DModelJson.parse("live2d/sample/Sample.model3.json", json)
        }
    }
}
