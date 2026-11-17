package io.github.tavantuan24.asalife.asahome

import android.content.Context
import android.content.Intent
import android.util.Log
import io.github.tavantuan24.asalife.AsaLifeApplication
import io.github.tavantuan24.asalife.BuildConfig
import io.github.tavantuan24.asalife.MainActivity
import io.github.tavantuan24.asalife.asahome.bridge.AsaHomeOutfit
import io.github.tavantuan24.asalife.asahome.engine.AsaHomeEngineActivity
import io.github.tavantuan24.asalife.asahome.engine.AsaHomeHostHandler
import io.github.tavantuan24.asalife.asahome.engine.AsaHomeHostService
import io.github.tavantuan24.asalife.asahome.engine.BridgeEnvelope
import io.github.tavantuan24.asalife.domain.overlay.BubbleRoutes
import io.github.tavantuan24.asalife.overlay.FloatingAsaScheduleMonitor
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import java.util.UUID
import java.util.concurrent.atomic.AtomicReference

/**
 * -Pasahome.godot=true build: the main process answers the Godot engine (":asahome" process) with the
 * real [io.github.tavantuan24.asalife.asahome.bridge.AsaHomeHostSession] on the app's Room database.
 * Kotlin stays authoritative; the engine never writes app data.
 */
internal object AsaHomeEngineEntry {
    private const val TAG = "AsaHome"
    private val pendingFurniture = AtomicReference<String?>(null)

    fun install(app: android.app.Application) {
        val asaApp = app as? AsaLifeApplication ?: return
        AsaHomeHostService.handlerFactory = handler@{ service ->
            val feature = asaApp.appContainer.asaHome
                ?: return@handler AsaHomeHostHandler { emptyList() }
            val appContext = service.applicationContext
            val owned = asaApp.ownedContainer
            // Same schedule rule as the floating bubble. scene.load reads it once; a watch then
            // pushes SET_OUTFIT if the block changes while the room is open (not persisted by the engine).
            var lastPushedOutfit: String? = null
            val schedule = FloatingAsaScheduleMonitor(
                schedule = owned.container.scheduleRepository,
                equipment = owned.companionRepository,
                alarms = owned.alarmRepository,
                time = owned.timeEnvironment,
                onAppearance = { appearance ->
                    val next = AsaHomeOutfit.fromSchedule(appearance.outfit)
                    // First tick only records the outfit already sent in scene.load, so a debug
                    // preview is not overwritten until the schedule block actually changes.
                    if (lastPushedOutfit == null) {
                        lastPushedOutfit = next
                    } else if (next != lastPushedOutfit) {
                        val sent = service.pushToEngine(
                            BridgeEnvelope(
                                id = UUID.randomUUID().toString(),
                                type = "asa.command",
                                payload = buildJsonObject {
                                    put("command", "SET_OUTFIT")
                                    put("outfit", next)
                                },
                            ),
                        )
                        if (sent) lastPushedOutfit = next
                    }
                },
            )
            val session = feature.hostSession(
                reducedMotion = { reducedMotion(appContext) },
                outfit = {
                    runCatching { AsaHomeOutfit.fromSchedule(schedule.current(feature.userId()).outfit) }
                        .onFailure { if (it is CancellationException) throw it }
                        .getOrDefault(AsaHomeOutfit.DEFAULT)
                },
                appDebug = { BuildConfig.DEBUG },
                takePendingFurnitureId = { pendingFurniture.getAndSet(null) },
                onUiAction = { action, _ -> if (action == "OPEN_SHOP") openShop(appContext) },
                log = { Log.i(TAG, it) },
            )
            service.launchOnHost {
                runCatching { schedule.run(feature.userId()) }
                    .onFailure { if (it is CancellationException) throw it else Log.w(TAG, "outfit watch stopped", it) }
            }
            AsaHomeHostHandler { envelope ->
                session.onEngineMessage(envelope.type, envelope.id, envelope.payload).map { message ->
                    BridgeEnvelope(UUID.randomUUID().toString(), message.type, message.payload, message.replyTo)
                }
            }
        }
    }

    fun launcher(context: Context): ((String?) -> Unit)? {
        val appContext = context.applicationContext
        return { pendingFurnitureId ->
            pendingFurniture.set(pendingFurnitureId)
            appContext.startActivity(AsaHomeEngineActivity.intent(appContext).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }
    }

    /** `event.ui OPEN_SHOP`: back to AsaLife on the AsaHome shop (purchases happen only in Kotlin UI). */
    private fun openShop(context: Context) {
        context.startActivity(
            Intent(context, MainActivity::class.java)
                .putExtra(BubbleRoutes.EXTRA, BubbleRoutes.ASAHOME_SHOP)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP),
        )
    }

    /** System "remove animations" (animator scale 0), the same signal the floating Asa honours. */
    private fun reducedMotion(context: Context): Boolean = runCatching {
        android.provider.Settings.Global.getFloat(context.contentResolver, android.provider.Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
    }.getOrDefault(false)
}
