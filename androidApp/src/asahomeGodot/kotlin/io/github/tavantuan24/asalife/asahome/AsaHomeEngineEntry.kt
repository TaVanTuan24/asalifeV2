package io.github.tavantuan24.asalife.asahome

import android.content.Context
import android.content.Intent
import android.util.Log
import io.github.tavantuan24.asalife.AsaLifeApplication
import io.github.tavantuan24.asalife.BuildConfig
import io.github.tavantuan24.asalife.MainActivity
import io.github.tavantuan24.asalife.asahome.bridge.AsaHomeAmbient
import io.github.tavantuan24.asalife.asahome.bridge.AsaHomeOutfit
import io.github.tavantuan24.asalife.asahome.engine.AsaHomeEngineActivity
import io.github.tavantuan24.asalife.asahome.engine.AsaHomeHostHandler
import io.github.tavantuan24.asalife.asahome.engine.AsaHomeHostService
import io.github.tavantuan24.asalife.asahome.engine.BridgeEnvelope
import io.github.tavantuan24.asalife.domain.overlay.BubbleRoutes
import io.github.tavantuan24.asalife.overlay.FloatingAsaScheduleMonitor
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.flow.first
import kotlinx.datetime.offsetAt
import kotlinx.datetime.toLocalDateTime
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
    /** Review r3: invites opt-in as last seen, so a re-allowed permission can schedule them again. */
    private val invitesOn = java.util.concurrent.atomic.AtomicBoolean(false)
    private val notifyFlip = io.github.tavantuan24.asalife.asahome.w3.NotifyFlip()
    @Volatile
    private var widgetDebouncer: io.github.tavantuan24.asalife.asahome.w3.RefreshDebouncer? = null

    private fun widgetRefresh(context: android.content.Context): io.github.tavantuan24.asalife.asahome.w3.RefreshDebouncer =
        widgetDebouncer ?: synchronized(this) {
            widgetDebouncer ?: run {
                val app = context.applicationContext
                val main = android.os.Handler(android.os.Looper.getMainLooper())
                io.github.tavantuan24.asalife.asahome.w3.RefreshDebouncer(
                    schedule = { delay, block -> main.postDelayed(block, delay) },
                    fire = { io.github.tavantuan24.asalife.asahome.w3.AsaHomeWidgetProvider.refresh(app) },
                ).also { widgetDebouncer = it }
            }
        }

    fun install(app: android.app.Application) {
        val asaApp = app as? AsaLifeApplication ?: return
        AsaHomeHostService.handlerFactory = handler@{ service ->
            val feature = asaApp.appContainer.asaHome
                ?: return@handler AsaHomeHostHandler { emptyList() }
            val appContext = service.applicationContext
            val owned = asaApp.ownedContainer
            val photoExport = io.github.tavantuan24.asalife.asahome.w3.AsaHomePhotoExport(appContext)
            // Same schedule rule as the floating bubble. scene.load reads it once; a watch then
            // pushes SET_OUTFIT if the block changes while the room is open (not persisted by the engine).
            var lastPushed: Triple<String, String, String>? = null
            val timeEnv = owned.timeEnvironment
            fun clockHour(): Int = timeEnv.clock.now().toLocalDateTime(timeEnv.timeZoneProvider.current()).hour
            val schedule = FloatingAsaScheduleMonitor(
                schedule = owned.container.scheduleRepository,
                equipment = owned.companionRepository,
                alarms = owned.alarmRepository,
                time = timeEnv,
                onAppearance = {},
                onTimedAppearance = { appearance, untilChange ->
                    val nextOutfit = AsaHomeOutfit.fromSchedule(appearance.outfit)
                    val nextSlot = AsaHomeAmbient.slotWire(appearance.slot)
                    val hour = clockHour()
                    val nextLight = AsaHomeAmbient.lighting(hour)
                    val snap = Triple(nextOutfit, nextSlot, nextLight)
                    // First tick only records what scene.load already sent, so a debug
                    // preview is not overwritten until the schedule or lighting actually changes.
                    if (lastPushed == null) {
                        lastPushed = snap
                    } else if (snap != lastPushed) {
                        val sent = service.pushToEngine(
                            BridgeEnvelope(
                                id = UUID.randomUUID().toString(),
                                type = "asa.command",
                                payload = buildJsonObject {
                                    put("command", "SET_OUTFIT")
                                    put("outfit", nextOutfit)
                                    put("scheduleSlot", nextSlot)
                                    put("clockHour", hour)
                                    put("lighting", nextLight)
                                    // Wave 1 single time source: the engine's clock follows Kotlin's.
                                    put("nowEpochMs", timeEnv.clock.now().toEpochMilliseconds())
                                    put("utcOffsetMinutes", timeEnv.timeZoneProvider.current().offsetAt(timeEnv.clock.now()).totalSeconds / 60)
                                    // A1: a fresh block countdown for the status line (engine ticks it down).
                                    AsaHomeAmbient.minutesFromMillis(untilChange)?.let { put("scheduleMinutesLeft", it) }
                                },
                            ),
                        )
                        if (sent) lastPushed = snap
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
                scheduleSlot = {
                    runCatching { AsaHomeAmbient.slotWire(schedule.current(feature.userId()).slot) }
                        .onFailure { if (it is CancellationException) throw it }
                        .getOrDefault("")
                },
                scheduleMinutesLeft = {
                    runCatching { AsaHomeAmbient.minutesFromMillis(schedule.currentWithRemaining(feature.userId()).second) }
                        .onFailure { if (it is CancellationException) throw it }
                        .getOrNull()
                },
                clockHour = { runCatching { clockHour() }.getOrNull() },
                appDebug = { BuildConfig.DEBUG },
                soundEnabled = {
                    runCatching { asaApp.ownedContainer.settingsRepository.observeSound(feature.userId()).first() ?: true }
                        .onFailure { if (it is CancellationException) throw it }
                        .getOrDefault(true)
                },
                takePendingFurnitureId = { pendingFurniture.getAndSet(null) },
                onUiAction = { action, _ ->
                    when (action) {
                        "OPEN_SHOP" -> openShop(appContext)
                        "HAPTIC" -> haptic(appContext)
                        "OPEN_NOTIFICATION_SETTINGS" -> io.github.tavantuan24.asalife.asahome.w3.AsaHomeInviteWorker.openSettings(appContext)
                    }
                },
                // Wave 3: gallery save / share (path checked in the main process), invites, widget.
                photoExport = { action, path -> photoExport.run(action, path) },
                onInvites = { on ->
                    invitesOn.set(on)
                    io.github.tavantuan24.asalife.asahome.w3.AsaHomeInviteWorker.setEnabled(appContext, on)
                },
                // Round E: widget redraws coalesce over ~2 s.
                onLifeChanged = { widgetRefresh(appContext).request() },
                notifyAllowed = {
                    // Review r3: re-allowed in system settings while invites are on: schedule again.
                    // Round E: only when the permission really flips from denied to allowed.
                    val ok = io.github.tavantuan24.asalife.asahome.w3.AsaHomeInviteWorker.canNotify(appContext)
                    if (notifyFlip.update(ok)) io.github.tavantuan24.asalife.asahome.w3.AsaHomeInviteWorker.resync(appContext, invitesOn.get())
                    ok
                },
                log = { Log.i(TAG, it) },
            )
            service.launchOnHost {
                runCatching { invitesOn.set(feature.glance()?.invites == true) }
                    .onFailure { if (it is CancellationException) throw it }
            }
            service.launchOnHost {
                runCatching { schedule.run(feature.userId()) }
                    .onFailure { if (it is CancellationException) throw it else Log.w(TAG, "outfit watch stopped", it) }
            }
            object : AsaHomeHostHandler {
                override suspend fun onEngineMessage(envelope: BridgeEnvelope): List<BridgeEnvelope> =
                    session.onEngineMessage(envelope.type, envelope.id, envelope.payload).map { message ->
                        BridgeEnvelope(UUID.randomUUID().toString(), message.type, message.payload, message.replyTo)
                    }

                // Round G TECH 4: a life message that never reached the engine: the next one is full.
                override fun onUndelivered(envelope: BridgeEnvelope) = session.onUndelivered(envelope.type)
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

    /** Wave 1 tap juice: a light 12 ms tick from the main process (the engine asks over the bridge). */
    private fun haptic(context: Context) {
        runCatching {
            val vib = if (android.os.Build.VERSION.SDK_INT >= 31) {
                context.getSystemService(android.os.VibratorManager::class.java)?.defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                context.getSystemService(Context.VIBRATOR_SERVICE) as? android.os.Vibrator
            }
            if (vib?.hasVibrator() == true) {
                vib.vibrate(android.os.VibrationEffect.createOneShot(12L, 60))
            }
        }
    }

    /** System "remove animations" (animator scale 0), the same signal the floating Asa honours. */
    private fun reducedMotion(context: Context): Boolean = runCatching {
        android.provider.Settings.Global.getFloat(context.contentResolver, android.provider.Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
    }.getOrDefault(false)
}
