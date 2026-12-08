package io.github.tavantuan24.asalife.platform

import java.io.File
import java.security.MessageDigest
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.double
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import org.junit.Test

class AsaLive2DAssetTest {
    @Test
    fun committedAsaModel_isSelectedWhenPreferAsa() {
        val asaDir = repoFile("androidApp/src/main/assets/live2d/asa")
        val modelJson = File(asaDir, "Asa.model3.json")
        assertTrue(modelJson.isFile)
        // Compare listed names: a case-insensitive file system would match Asa.model3.json itself.
        assertTrue("asa.model3.json" !in asaDir.list().orEmpty())

        val model = Live2DModelJson.parse(Live2DModelRegistry.ASA_MODEL_JSON, modelJson.readText())
        assertEquals("live2d/asa/asa.moc3", model.mocPath)
        assertEquals(listOf("live2d/asa/asa.2048/texture_00.png"), model.texturePaths)
        assertEquals("live2d/asa/asa.physics3.json", model.physicsPath)
        assertEquals(
            listOf(
                "Agree",
                "Blink",
                "Cheer",
                "Disagree",
                "Greeting",
                "Happy",
                "HappyBody",
                "Idle",
                "Laugh",
                "LookLeft",
                "LookRight",
                "Love",
                "Nod",
                "Pout",
                "Proud",
                "Sad",
                "Shy",
                "ShyBody",
                "Sleepy",
                "Sorry",
                "Surprised",
                "Talk",
                "TapBody",
                "Think",
                "Wave",
            ),
            model.motionGroups.keys.sorted(),
        )
        assertEquals(
            listOf(
                "live2d/asa/motions/idle_01.motion3.json",
                "live2d/asa/motions/idle_02.motion3.json",
            ),
            model.motionGroups["Idle"],
        )
        assertEquals(listOf("live2d/asa/motions/tap.motion3.json"), model.motionGroups["TapBody"])
        assertEquals(listOf("Body", "Head"), model.hitAreaNames)

        val moc = File(asaDir, "asa.moc3").readBytes()
        assertEquals("MOC3", moc.copyOfRange(0, 4).decodeToString())
        assertEquals(ASA_MOC_SHA256, sha256(moc))
        val texture = File(asaDir, "asa.2048/texture_00.png").readBytes()
        assertEquals(ASA_TEXTURE_SHA256, sha256(texture))
        assertPng2048Rgba(texture)

        val runtimeFiles = listOf(
            "asa.physics3.json",
            "asa.cdi3.json",
            "motions/idle_01.motion3.json",
            "motions/idle_02.motion3.json",
            "motions/tap.motion3.json",
            "motions/blink.motion3.json",
            "motions/greeting.motion3.json",
            "motions/wave.motion3.json",
            "motions/nod.motion3.json",
            "motions/look_L.motion3.json",
            "motions/look_R.motion3.json",
            "motions/happy.motion3.json",
            "motions/shy.motion3.json",
            "expressions/exp_neutral.exp3.json",
            "expressions/exp_smile.exp3.json",
            "expressions/exp_happy.exp3.json",
            "expressions/exp_shy.exp3.json",
            "expressions/exp_think.exp3.json",
            "expressions/exp_sad.exp3.json",
            "expressions/exp_surprised.exp3.json",
            "motions/talk.motion3.json",
            "motions/happy_body.motion3.json",
            "motions/laugh.motion3.json",
            "motions/shy_body.motion3.json",
            "motions/love.motion3.json",
            "motions/think.motion3.json",
            "motions/surprised.motion3.json",
            "motions/sad.motion3.json",
            "motions/sorry.motion3.json",
            "motions/pout.motion3.json",
            "motions/proud.motion3.json",
            "motions/cheer.motion3.json",
            "motions/sleepy.motion3.json",
            "motions/agree.motion3.json",
            "motions/disagree.motion3.json",
            "expressions/exp_laugh.exp3.json",
            "expressions/exp_love.exp3.json",
            "expressions/exp_sorry.exp3.json",
            "expressions/exp_pout.exp3.json",
            "expressions/exp_proud.exp3.json",
            "expressions/exp_sleepy.exp3.json",
            "expressions/exp_disagree.exp3.json",
        )
        runtimeFiles.forEach { relative ->
            assertTrue(File(asaDir, relative).isFile, relative)
        }
        model.motionGroups.values.flatten().forEach { assetPath ->
            val relative = assetPath.removePrefix("live2d/asa/")
            assertTrue(File(asaDir, relative).isFile, relative)
        }
        listOf(
            "motions/idle.motion3.json",
            "expressions/neutral.exp3.json",
            "expressions/happy.exp3.json",
            "expressions/shy.exp3.json",
        ).forEach { relative ->
            assertTrue(!File(asaDir, relative).exists(), relative)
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

    @Test
    fun everyOutfitModel_shipsAWorkingExport_withTheSameRigAsAsa() {
        assertEquals(10, Live2DModelRegistry.OUTFIT_MODELS.size)
        Live2DModelRegistry.OUTFIT_MODELS.values.forEach { id ->
            val dir = repoFile("androidApp/src/main/assets/live2d/$id")
            val model = Live2DModelJson.parse(Live2DModelRegistry.modelJsonFor(id), File(dir, "Asa.model3.json").readText())
            val root = dir.parentFile.parentFile
            (listOf(model.mocPath) + model.texturePaths + listOfNotNull(model.physicsPath) + model.motionGroups.values.flatten()).forEach { path ->
                assertTrue(File(root, path).isFile, "$id: $path")
            }
            assertEquals("MOC3", File(root, model.mocPath).readBytes().copyOfRange(0, 4).decodeToString(), id)
            assertPng2048Rgba(File(root, model.texturePaths.single()).readBytes())
            assertTrue(model.motionGroups.keys.containsAll(listOf("Idle", "TapBody", "Talk", "WakeUp") + EMOTION_GROUPS), id)
            // Same rig: physics is byte-identical to the default Asa, only the outfit differs.
            // Yukata adds its own hem and sleeve physics.
            if (id != "asa_yukata") {
                val asa = repoFile("androidApp/src/main/assets/live2d/asa")
                assertEquals(sha256(File(asa, "asa.physics3.json").readBytes()), sha256(File(dir, "asa.physics3.json").readBytes()), id)
            }
            assertTrue(dir.walk().none { it.extension in setOf("cmo3", "can3") || it.name == "source" }, "$id: no editor files in the runtime folder")
        }
    }

    @Test
    fun everyAsaModel_resolvesEveryChatEmotion_withinTheArmLimits() {
        // The app plays ChatEmotion; it must be exactly the table checked against the assets below.
        assertEquals(
            EMOTIONS.map { (expression, group, _) -> expression to group },
            io.github.tavantuan24.asalife.domain.chat.ChatEmotion.entries.map { it.expression to (it.motionGroup ?: "Idle") },
        )
        (listOf("asa") + Live2DModelRegistry.OUTFIT_MODELS.values).forEach { id ->
            val dir = repoFile("androidApp/src/main/assets/live2d/$id")
            val refs = Json.parseToJsonElement(File(dir, "Asa.model3.json").readText())
                .jsonObject.getValue("FileReferences").jsonObject
            val expressions = refs.getValue("Expressions").jsonArray.associate {
                it.jsonObject.getValue("Name").jsonPrimitive.content to it.jsonObject.getValue("File").jsonPrimitive.content
            }
            val motions = refs.getValue("Motions").jsonObject
            EMOTIONS.forEach { (expression, group, motion) ->
                assertEquals("expressions/exp_$expression.exp3.json", expressions[expression], "$id: expression $expression")
                assertTrue(File(dir, expressions.getValue(expression)).isFile, "$id: expression $expression")
                val files = motions[group]?.jsonArray.orEmpty().map { it.jsonObject.getValue("File").jsonPrimitive.content }
                assertTrue(files.isNotEmpty() && files.all { File(dir, it).isFile }, "$id: motion group $group")
                if (motion == null) return@forEach // neutral keeps the shipped idle loop
                assertEquals(listOf("motions/$motion.motion3.json"), files, "$id: motion group $group")
                files.forEach { file ->
                    val curves = Json.parseToJsonElement(File(dir, file).readText()).jsonObject.getValue("Curves").jsonArray
                    // Elbow bends fold the forearm and wide arms read as a T-pose on this rig.
                    for (side in listOf("L", "R")) {
                        assertTrue(curveValues(curves, "ParamElbow$side").max() <= 0.121, "$id: $file elbow $side")
                        val arm = curveValues(curves, "ParamArm$side")
                        // Love keeps its arms near the body (build_emotions.py ARM_CAPS).
                        val cap = if (group == "Love") 0.151 else 0.401
                        assertTrue(arm.max() <= cap && arm.min() >= -1.001, "$id: $file arm $side")
                    }
                }
            }
        }
    }

    /** Every value in a motion3 curve, Bezier control points included (a Bezier stays inside its hull). */
    private fun curveValues(curves: List<JsonElement>, id: String): List<Double> {
        val curve = curves.map { it.jsonObject }.firstOrNull { it.getValue("Id").jsonPrimitive.content == id }
            ?: return listOf(0.0)
        val segments = curve.getValue("Segments").jsonArray.map { it.jsonPrimitive.double }
        val values = mutableListOf(segments[1])
        var i = 2
        while (i < segments.size) {
            val points = if (segments[i] == 1.0) 3 else 1
            for (p in 0 until points) values += segments[i + 2 + 2 * p]
            i += 1 + 2 * points
        }
        return values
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
        const val ASA_MOC_SHA256 = "9c1b05d7d1b4f8d66f48266e01dcda1fff65e528a7be4f3cc4bab53b235429c0"
        const val ASA_TEXTURE_SHA256 = "acb6143a33934251ee73f2821b5ab71875d9cc771041c0f25da24ecac1c39794"
    }
}

// Chat emotion -> (expression, motion group, motion file), as in output/asa_emotions/staging/emotions.json.
private val EMOTIONS = listOf(
    Triple("neutral", "Idle", null), Triple("happy", "HappyBody", "happy_body"), Triple("laugh", "Laugh", "laugh"),
    Triple("shy", "ShyBody", "shy_body"), Triple("love", "Love", "love"), Triple("think", "Think", "think"),
    Triple("surprised", "Surprised", "surprised"), Triple("sad", "Sad", "sad"), Triple("sorry", "Sorry", "sorry"),
    Triple("pout", "Pout", "pout"), Triple("proud", "Proud", "proud"), Triple("happy", "Cheer", "cheer"),
    Triple("sleepy", "Sleepy", "sleepy"), Triple("smile", "Agree", "agree"), Triple("disagree", "Disagree", "disagree"),
)

// The motion groups the chat emotions play; every Asa model must ship all of them.
private val EMOTION_GROUPS = listOf(
    "HappyBody", "Laugh", "ShyBody", "Love", "Think", "Surprised", "Sad",
    "Sorry", "Pout", "Proud", "Cheer", "Sleepy", "Agree", "Disagree",
)
