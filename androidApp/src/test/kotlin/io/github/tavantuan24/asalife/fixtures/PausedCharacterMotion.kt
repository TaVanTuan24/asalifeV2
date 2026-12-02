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
 *
 * FIX3 harness only. [io.github.tavantuan24.asalife.ScheduleNavigationTest],
 * [io.github.tavantuan24.asalife.alarm.AlarmRingingNowTest],
 * [io.github.tavantuan24.asalife.Wp8RestoreUiTest], and
 * [io.github.tavantuan24.asalife.nudge.NudgeChatIntentTest], and
 * [io.github.tavantuan24.asalife.OptionalProfileUiTest], and the ringing-activity suites
 * ([io.github.tavantuan24.asalife.alarm.AlarmBootTest], [io.github.tavantuan24.asalife.alarm.AlarmOnboardingPriorityTest],
 * [io.github.tavantuan24.asalife.alarm.MorningCardFlowTest]: the ringing glow breathes forever) run with animator
 * scale 0, so those suites cover reduced motion. Motion-enabled
 * navigation stays in [io.github.tavantuan24.asalife.NavigationTest] and
 * [io.github.tavantuan24.asalife.Wp3NavigationUiTest], which do not use this rule.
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
