package io.github.tavantuan24.asalife.wallpaper

import android.app.Application
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertNotNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = Application::class)
class WallpaperBackdropTest {
    @Test
    fun roomAssetShipsWhereTheWallpaperReadsIt() {
        assertNotNull(WallpaperBackdrop.loadRoom(RuntimeEnvironment.getApplication().assets))
    }

    @Test
    fun cropKeepsTheCentreOfTheRoom() {
        // A 1:2 image on a 1:4 phone loses half its width; on a square it loses half its height.
        assertArrayEquals(floatArrayOf(0.25f, 0f, 0.75f, 1f), WallpaperBackdrop.cropUv(100, 200, 100, 400), 1e-4f)
        assertArrayEquals(floatArrayOf(0f, 0.25f, 1f, 0.75f), WallpaperBackdrop.cropUv(100, 200, 100, 100), 1e-4f)
    }
}
