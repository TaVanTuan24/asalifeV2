package io.github.tavantuan24.asalife.fixtures

import android.provider.Settings

class ReducedMotionFreshInstallApplication : FreshInstallApplication() {
    override fun onCreate() {
        super.onCreate()
        Settings.Global.putFloat(contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 0f)
    }
}
