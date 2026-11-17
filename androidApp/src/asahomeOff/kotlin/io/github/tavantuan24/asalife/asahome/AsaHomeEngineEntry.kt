package io.github.tavantuan24.asalife.asahome

import android.content.Context

/** Default build: the Godot engine is not compiled in, so there is no room launcher (hub/shop still work). */
internal object AsaHomeEngineEntry {
    fun install(app: android.app.Application) = Unit

    fun launcher(context: Context): ((String?) -> Unit)? = null
}
