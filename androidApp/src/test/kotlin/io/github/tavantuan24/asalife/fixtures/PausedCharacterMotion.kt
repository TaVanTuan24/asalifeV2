package io.github.tavantuan24.asalife.fixtures

import android.content.Context
import android.provider.Settings
import androidx.test.core.app.ApplicationProvider
import org.junit.rules.TestWatcher
import org.junit.runner.Description

/**
 * Home motion posts another frame from each frame. Robolectric's unbounded
 * idle then never returns once a frame overruns its vsync, and Espresso
 * reports AppNotIdleException. Zero the animator scale before the activity
 * starts, and put the previous value back so later tests keep their own scale.
 */
class PausedCharacterMotion : TestWatcher() {
    private var previousScale: Float = 1f
    private var hadScale: Boolean = false

    override fun starting(description: Description) {
        val resolver = ApplicationProvider.getApplicationContext<Context>().contentResolver
        hadScale = runCatching {
            previousScale = Settings.Global.getFloat(resolver, Settings.Global.ANIMATOR_DURATION_SCALE)
        }.isSuccess
        Settings.Global.putFloat(resolver, Settings.Global.ANIMATOR_DURATION_SCALE, 0f)
    }

    override fun finished(description: Description) {
        val resolver = ApplicationProvider.getApplicationContext<Context>().contentResolver
        val scale = if (hadScale) previousScale else 1f
        Settings.Global.putFloat(resolver, Settings.Global.ANIMATOR_DURATION_SCALE, scale)
    }
}
