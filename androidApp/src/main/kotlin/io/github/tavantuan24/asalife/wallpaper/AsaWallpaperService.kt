package io.github.tavantuan24.asalife.wallpaper

import android.app.KeyguardManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.PixelFormat
import android.os.Build
import android.os.FileObserver
import android.os.PowerManager
import android.service.wallpaper.WallpaperService
import android.view.SurfaceHolder
import androidx.core.content.ContextCompat

class AsaWallpaperService : WallpaperService() {
    private lateinit var rendering: WallpaperRendering
    private lateinit var modelObserver: FileObserver
    private val power by lazy { getSystemService(PowerManager::class.java) }
    private val keyguard by lazy { getSystemService(KeyguardManager::class.java) }
    private val screenReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) =
            publishScreenState(userPresent = intent.action == Intent.ACTION_USER_PRESENT)
    }

    private fun publishScreenState(userPresent: Boolean = false) {
        // USER_PRESENT arrives before the keyguard finishes hiding, so isKeyguardLocked is still true then.
        val locked = !userPresent && keyguard?.isKeyguardLocked == true
        rendering.setScreen(interactive = power?.isInteractive == true, locked = locked)
    }

    override fun onCreate() {
        super.onCreate()
        val models = WallpaperModelStore(this)
        rendering = WallpaperRendering(this, models)
        modelObserver = observeModels(models)
        modelObserver.startWatching()
        rendering.reloadModel()

        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_SCREEN_ON)
            addAction(Intent.ACTION_SCREEN_OFF)
            // Unlocking leaves Asa still behind the launcher when she is also the home wallpaper.
            addAction(Intent.ACTION_USER_PRESENT)
        }
        // SystemUI sends USER_PRESENT from its own uid, which a not-exported receiver never hears.
        // All three actions are protected broadcasts, so no other app can send them here.
        ContextCompat.registerReceiver(this, screenReceiver, filter, ContextCompat.RECEIVER_EXPORTED)
        publishScreenState()
    }

    override fun onCreateEngine(): Engine = AsaEngine()

    override fun onDestroy() {
        unregisterReceiver(screenReceiver)
        modelObserver.stopWatching()
        rendering.close()
        super.onDestroy()
    }

    @Suppress("DEPRECATION")
    private fun observeModels(models: WallpaperModelStore): FileObserver {
        // Watch the directory so an atomic replacement stays observable across outfit changes.
        val events = FileObserver.MOVED_TO or FileObserver.DELETE
        return if (Build.VERSION.SDK_INT >= 29) {
            object : FileObserver(models.directory, events) {
                override fun onEvent(event: Int, path: String?) {
                    if (path == models.fileName) rendering.reloadModel()
                }
            }
        } else {
            object : FileObserver(models.directory.absolutePath, events) {
                override fun onEvent(event: Int, path: String?) {
                    if (path == models.fileName) rendering.reloadModel()
                }
            }
        }
    }

    private inner class AsaEngine : Engine() {
        // isPreview is known only after attach, before the first surface or visibility callback.
        private val target by lazy { WallpaperTarget(preview = isPreview) }

        override fun onCreate(surfaceHolder: SurfaceHolder) {
            super.onCreate(surfaceHolder)
            surfaceHolder.setFormat(PixelFormat.RGBA_8888)
            setOffsetNotificationsEnabled(false)
        }

        override fun onVisibilityChanged(visible: Boolean) = rendering.setVisible(target, visible)

        override fun onSurfaceChanged(holder: SurfaceHolder, format: Int, width: Int, height: Int) =
            rendering.resize(target, holder.surface, width, height)

        override fun onSurfaceRedrawNeeded(holder: SurfaceHolder) = rendering.redraw(target)

        override fun onSurfaceDestroyed(holder: SurfaceHolder) = rendering.detach(target)

        override fun onDestroy() {
            rendering.detach(target)
            super.onDestroy()
        }
    }
}
