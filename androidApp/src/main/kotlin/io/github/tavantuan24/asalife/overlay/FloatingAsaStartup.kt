package io.github.tavantuan24.asalife.overlay

import android.app.Activity
import io.github.tavantuan24.asalife.AsaLifeApplication

object FloatingAsaStartup {
    suspend fun sync(activity: Activity) {
        val app = activity.application as? AsaLifeApplication ?: return
        app.realContainerOrNull()?.overlayController?.restore()
    }
}
