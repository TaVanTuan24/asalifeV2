package io.github.tavantuan24.asalife.wallpaper

import android.app.Application
import android.app.WallpaperManager
import android.content.ActivityNotFoundException
import android.content.ComponentName
import android.content.Intent
import io.github.tavantuan24.asalife.R
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = Application::class)
class AsaWallpaperPickerTest {
    private val component = ComponentName("io.github.tavantuan24.asalife", AsaWallpaperService::class.java.name)

    @Test
    fun opensPreviewForAsaOnly() {
        val intents = mutableListOf<Intent>()
        assertEquals(0, launchAsaWallpaperPicker(true, component) { intents.add(it) })
        val intent = intents.single()
        assertEquals(WallpaperManager.ACTION_CHANGE_LIVE_WALLPAPER, intent.action)
        assertEquals(component, intent.getParcelableExtra(WallpaperManager.EXTRA_LIVE_WALLPAPER_COMPONENT, ComponentName::class.java))
    }

    @Test
    fun opensGeneralChooserWhenDirectPreviewIsMissing() {
        val actions = mutableListOf<String?>()
        assertEquals(0, launchAsaWallpaperPicker(true, component) {
            actions.add(it.action)
            if (actions.size == 1) throw ActivityNotFoundException()
        })
        assertEquals(
            listOf(WallpaperManager.ACTION_CHANGE_LIVE_WALLPAPER, WallpaperManager.ACTION_LIVE_WALLPAPER_CHOOSER),
            actions,
        )
    }

    @Test
    fun blockedDeviceDoesNotOpenPickerAndMissingPickersReportFailure() {
        assertEquals(R.string.asa_wallpaper_unavailable, launchAsaWallpaperPicker(false, component) {
            error("Should not launch a picker")
        })
        assertEquals(R.string.asa_wallpaper_picker_unavailable, launchAsaWallpaperPicker(true, component) {
            throw SecurityException()
        })
    }
}
