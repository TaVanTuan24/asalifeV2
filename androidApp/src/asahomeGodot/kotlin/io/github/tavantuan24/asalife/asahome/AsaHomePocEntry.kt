package io.github.tavantuan24.asalife.asahome

import android.content.Context
import android.content.Intent
import io.github.tavantuan24.asalife.AsaLifeApplication
import io.github.tavantuan24.asalife.asahome.engine.AsaHomeEngineActivity
import io.github.tavantuan24.asalife.asahome.engine.AsaHomeHostService
import io.github.tavantuan24.asalife.asahome.engine.PocHostHandler
import kotlinx.coroutines.flow.first
import java.util.UUID

/** -Pasahome.godot=true build: wires the Godot PoC into the main process. */
internal object AsaHomePocEntry {
    fun install(app: android.app.Application) {
        val asaApp = app as? AsaLifeApplication ?: return
        AsaHomeHostService.handlerFactory = { service ->
            PocHostHandler(
                // Read-only: the PoC only shows the balance, it never writes the wallet.
                coinBalance = { asaApp.realContainerOrNull()?.container?.profileRepository?.observeHome()?.first()?.coinBalance },
                onResult = service::report,
                newId = { UUID.randomUUID().toString() },
            )
        }
    }

    fun launcher(context: Context): (() -> Unit)? {
        val appContext = context.applicationContext
        return {
            appContext.startActivity(AsaHomeEngineActivity.intent(appContext).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }
    }
}
