package io.github.tavantuan24.asalife.asahome

import android.content.Context

/** Default build: AsaHome engine PoC is not compiled in, so there is no entry. */
internal object AsaHomePocEntry {
    fun install(app: android.app.Application) = Unit

    fun launcher(context: Context): (() -> Unit)? = null
}
