package io.github.tavantuan24.asalife.wallpaper

import io.github.tavantuan24.asalife.art.AssetCatalog
import io.github.tavantuan24.asalife.platform.Live2DModelRegistry
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class WallpaperModelStoreTest {
    @get:Rule val temp = TemporaryFolder()

    @Test
    fun outfitUsesItsBundledModelOrBase() {
        val path = Live2DModelRegistry.modelJsonFor("asa_pajama")
        assertEquals("asa_pajama", WallpaperModelStore.modelIdFor(AssetCatalog.PAJAMA_OUTFIT) { it == path })
        assertEquals("asa", WallpaperModelStore.modelIdFor(AssetCatalog.PAJAMA_OUTFIT) { false })
        assertEquals("asa", WallpaperModelStore.modelIdFor("unknown") { true })
        assertEquals("asa", WallpaperModelStore.modelIdFor(null) { true })
    }

    @Test
    fun replacementIsVisibleToAnotherReaderAndRejectsUnknownIds() {
        val file = temp.root.resolve("asa-wallpaper-model")
        val writer = WallpaperModelStore(file)
        val reader = WallpaperModelStore(file)
        assertEquals("asa", reader.readId())

        writer.writeId("asa_pajama")
        assertEquals("asa_pajama", reader.readId())
        writer.writeId("asa_office")
        assertEquals("asa_office", reader.readId())
        writer.writeId("asa")
        assertEquals("asa", reader.readId())
        assertEquals(listOf(file), temp.root.listFiles()?.toList())

        file.writeText("../../wrong-model")
        assertEquals("asa", reader.readId())
    }
}
