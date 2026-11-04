package io.github.tavantuan24.asalife.art

import java.io.File
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.boolean
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Test

class AsaSpriteManifestTest {
    @Test
    fun registry_matchesCommittedManifest() {
        val file = listOf(
            File("art/asalife_assets_v3/manifest.json"),
            File("../art/asalife_assets_v3/manifest.json"),
        ).first { it.isFile }
        val animations = Json.parseToJsonElement(file.readText()).jsonObject.getValue("animations").jsonObject
        assertEquals(AsaSpriteRegistry.strips.size, animations.size)
        AsaSpriteRegistry.strips.forEach { strip ->
            val anim = animations.getValue(strip.id).jsonObject
            assertEquals(strip.frames, anim.getValue("frames").jsonPrimitive.int, strip.id)
            assertEquals(strip.fps, anim.getValue("fps_suggest").jsonPrimitive.int, strip.id)
            assertEquals(strip.loop, anim.getValue("loop").jsonPrimitive.boolean, strip.id)
            assertTrue(anim.getValue("webp").jsonPrimitive.content.endsWith(strip.resourceName + ".webp"), strip.id)
        }
    }
}
