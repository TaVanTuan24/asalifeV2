package io.github.tavantuan24.asalife.platform

import java.io.File
import java.security.MessageDigest
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import org.junit.Test

class AsaLive2DAssetTest {
    @Test
    fun committedAsaModel_isSelectedWhenPreferAsa() {
        val asaDir = repoFile("androidApp/src/main/assets/live2d/asa")
        val modelJson = File(asaDir, "Asa.model3.json")
        assertTrue(modelJson.isFile)
        assertTrue(!File(asaDir, "asa.model3.json").exists())

        val model = Live2DModelJson.parse(Live2DModelRegistry.ASA_MODEL_JSON, modelJson.readText())
        assertEquals("live2d/asa/asa.moc3", model.mocPath)
        assertEquals(listOf("live2d/asa/textures/texture_0.png"), model.texturePaths)
        assertEquals("live2d/asa/asa.physics3.json", model.physicsPath)
        assertEquals(listOf("live2d/asa/motions/idle.motion3.json"), model.motionGroups["Idle"])
        assertEquals(listOf("live2d/asa/motions/tap.motion3.json"), model.motionGroups["TapBody"])
        assertEquals(listOf("Body"), model.hitAreaNames)

        val moc = File(asaDir, "asa.moc3").readBytes()
        assertEquals("MOC3", moc.copyOfRange(0, 4).decodeToString())
        assertEquals(ASA_MOC_SHA256, sha256(moc))
        assertPng2048Rgba(File(asaDir, "textures/texture_0.png").readBytes())

        listOf(
            "asa.physics3.json",
            "asa.cdi3.json",
            "motions/idle.motion3.json",
            "motions/tap.motion3.json",
            "motions/blink.motion3.json",
            "motions/greeting.motion3.json",
            "expressions/neutral.exp3.json",
            "expressions/happy.exp3.json",
            "expressions/shy.exp3.json",
        ).forEach { relative ->
            assertTrue(File(asaDir, relative).isFile, relative)
        }
        val banned = asaDir.walkTopDown().filter { file ->
            file.isDirectory && (file.name == "source" || file.name == "qa") ||
                file.isFile && file.extension.equals("cmo3", ignoreCase = true)
        }.map { it.relativeTo(asaDir).path }.toList()
        assertEquals(emptyList(), banned)

        val selected = Live2DModelRegistry.select(
            assetPaths = listOf(Live2DModelRegistry.ASA_MODEL_JSON, Live2DModelRegistry.HIYORI_MODEL_JSON),
            preferAsa = true,
        )
        assertEquals("asa", selected?.id)
        assertEquals("Asa", selected?.displayName)
        assertEquals(Live2DModelRegistry.ASA_MODEL_JSON, selected?.modelJsonAssetPath)

        val forcedSample = Live2DModelRegistry.select(
            assetPaths = listOf(Live2DModelRegistry.ASA_MODEL_JSON, Live2DModelRegistry.HIYORI_MODEL_JSON),
            preferAsa = false,
        )
        assertEquals("hiyori", forcedSample?.id)
    }

    @Test
    fun missingAsa_keepsHiyoriFallback() {
        assertTrue(repoFile("androidApp/src/main/assets/live2d/hiyori/Hiyori.model3.json").isFile)
        val selected = Live2DModelRegistry.select(
            assetPaths = listOf(Live2DModelRegistry.HIYORI_MODEL_JSON),
            preferAsa = true,
        )
        assertEquals("hiyori", selected?.id)
        assertEquals("Hiyori", selected?.displayName)
        assertEquals(Live2DModelRegistry.HIYORI_MODEL_JSON, selected?.modelJsonAssetPath)
    }

    private fun repoFile(relative: String): File =
        listOf(File(relative), File("..", relative)).first { it.exists() }

    private fun sha256(bytes: ByteArray): String =
        MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }

    private fun assertPng2048Rgba(bytes: ByteArray) {
        val signature = byteArrayOf(
            0x89.toByte(),
            0x50,
            0x4E,
            0x47,
            0x0D,
            0x0A,
            0x1A,
            0x0A,
        )
        assertTrue(bytes.size > 26)
        assertTrue(bytes.copyOfRange(0, 8).contentEquals(signature))
        assertEquals(2048, u32(bytes, 16))
        assertEquals(2048, u32(bytes, 20))
        assertEquals(8, bytes[24].toInt() and 0xFF)
        assertEquals(6, bytes[25].toInt() and 0xFF)
    }

    private fun u32(bytes: ByteArray, offset: Int): Int =
        ((bytes[offset].toInt() and 0xFF) shl 24) or
            ((bytes[offset + 1].toInt() and 0xFF) shl 16) or
            ((bytes[offset + 2].toInt() and 0xFF) shl 8) or
            (bytes[offset + 3].toInt() and 0xFF)

    private companion object {
        const val ASA_MOC_SHA256 = "3e7d6f45b0d3b4e64ec84ab1acf51bce5b23a3bbb3a95107a97fc863f741e3c8"
    }
}
