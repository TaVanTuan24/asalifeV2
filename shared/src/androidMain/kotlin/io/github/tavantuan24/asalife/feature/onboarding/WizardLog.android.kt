package io.github.tavantuan24.asalife.feature.onboarding

import android.util.Log

internal actual fun logWizardFailure(stage: String) {
    runCatching { Log.w("AsaLife", "wizard $stage failed") }
}
