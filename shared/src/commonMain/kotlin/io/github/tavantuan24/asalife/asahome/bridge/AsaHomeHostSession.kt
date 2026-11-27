package io.github.tavantuan24.asalife.asahome.bridge

import io.github.tavantuan24.asalife.asahome.catalog.AsaHomeCatalog
import io.github.tavantuan24.asalife.asahome.catalog.FurnitureDef
import io.github.tavantuan24.asalife.asahome.catalog.HomeCatalog
import io.github.tavantuan24.asalife.asahome.data.FurnitureInventoryRecord
import io.github.tavantuan24.asalife.asahome.economy.AsaHomeDailyRewards
import io.github.tavantuan24.asalife.asahome.economy.AsaHomePresence
import io.github.tavantuan24.asalife.asahome.economy.HomePurchaseResult
import io.github.tavantuan24.asalife.asahome.economy.Offer
import io.github.tavantuan24.asalife.asahome.economy.OfferStatus
import io.github.tavantuan24.asalife.asahome.data.FurnitureRecord
import io.github.tavantuan24.asalife.asahome.data.HomeProjectStatus
import io.github.tavantuan24.asalife.asahome.data.FurnitureRepository
import io.github.tavantuan24.asalife.asahome.data.HomeRepository
import io.github.tavantuan24.asalife.asahome.data.HomeSceneRecord
import io.github.tavantuan24.asalife.asahome.data.LayoutChange
import io.github.tavantuan24.asalife.asahome.data.LayoutRejectReason
import io.github.tavantuan24.asalife.asahome.data.LayoutResult
import io.github.tavantuan24.asalife.asahome.data.PlacementRecord
import io.github.tavantuan24.asalife.asahome.data.RoomGeometryProvider
import io.github.tavantuan24.asalife.asahome.data.RoomRecord
import io.github.tavantuan24.asalife.asahome.projects.HomeUnlocks
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.sync.withLock
import kotlinx.datetime.offsetAt
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.longOrNull
import kotlinx.serialization.json.put

/** One host → engine message (contract v1 §4). The transport adds `v` and `id`. */
data class HostMessage(val type: String, val payload: JsonObject, val replyTo: String? = null)

/**
 * Host side of the AsaHome bridge (docs/asahome/ASAHOME_API_CONTRACT.md v1 + ADR-015), renderer-agnostic.
 * Kotlin stays authoritative: every layout change goes through [FurnitureRepository.applyLayoutRequest]
 * with the effective room geometry ([geometry], ADR-013); the engine only ever receives
 * `request.result` + `scene.patch` / `scene.load` built from Room. Nothing here writes the wallet (`coins` is a read-only display value, ADR-016).
 *
 * One instance per engine connection (it remembers whether the engine's inventory tray is open).
 */
class AsaHomeHostSession(
    private val userId: suspend () -> String,
    private val home: HomeRepository,
    private val furniture: FurnitureRepository,
    private val geometry: RoomGeometryProvider,
    /** Seeds catalog + starter home if needed (idempotent). Called before the first `scene.load`. */
    private val prepare: suspend () -> Unit = {},
    /** ADR-016: read-only coin balance for the in-room HUD (display only; the engine can never spend). */
    private val coins: suspend () -> Long? = { null },
    private val locale: String = "vi",
    private val reducedMotion: suspend () -> Boolean = { false },
    /** Asa's outfit for `scene.load.asa.outfit` (DEFAULT | PAJAMA | OFFICE), read on every scene.load. */
    private val outfit: suspend () -> String = { AsaHomeOutfit.DEFAULT },
    /** App schedule slot (FloatingAsaSlot name) so Asa can follow the day autonomously. */
    private val scheduleSlot: suspend () -> String = { "" },
    /** A1: minutes until the current schedule block changes (null or <= 0 = unknown); the engine counts down. */
    private val scheduleMinutesLeft: suspend () -> Int? = { null },
    /** Device-clock hour in the user's zone (0–23), used for day/night lighting. */
    private val clockHour: suspend () -> Int? = { null },
    /**
     * vc21: whether the in-room debug HUD (FPS + "Đổi đồ") should show. Comes from the app's
     * `BuildConfig.DEBUG`, not from Godot's `OS.is_debug_build()` (the embedded pack is a release
     * export even inside an app debug APK, so that flag stays false on device).
     */
    private val appDebug: suspend () -> Boolean = { false },
    /** App settings `soundEnabled`; engine SFX honour this (default true). */
    private val soundEnabled: suspend () -> Boolean = { true },
    /** Inventory item to show as a ghost right after the first `scene.load` (Compose "Đặt vào phòng"); consumed once. */
    private val takePendingFurnitureId: () -> String? = { null },
    /** `event.ui` actions the engine cannot handle itself (`OPEN_SHOP`, `EXIT`). */
    private val onUiAction: (action: String, category: String?) -> Unit = { _, _ -> },
    /**
     * Debug-only "+coins" grant. Invoked only when [appDebug] is true; must be a no-op / null
     * otherwise. Returns the new balance (or null if the grant was not wired).
     */
    private val grantDebugCoins: suspend () -> Long? = { null },
    /** Switch the active room of the current house; returns false when locked or unknown. */
    private val selectRoom: suspend (roomId: String) -> Boolean = { false },
    /** Apply an unlocked wall/floor style to the active room; returns false when refused. */
    private val applyRoomStyle: suspend (styleId: String) -> Boolean = { false },
    /**
     * In-room shop purchase. Must be the existing wallet/purchase use case; the engine never
     * spends coins itself. Defaults to a refusal so tests can omit it.
     */
    private val buyFurniture: suspend (furnitureId: String, quantity: Long, operationId: String) -> HomePurchaseResult =
        { _, _, _ -> HomePurchaseResult.InvalidOperation },
    /** Furniture shop rows for `scene.load.shop` (name, price, lock, owned/stored). */
    private val shopCatalog: suspend () -> JsonArray = { JsonArray(emptyList()) },
    private val catalog: HomeCatalog = AsaHomeCatalog.default,
    private val dailyRewards: AsaHomeDailyRewards? = null,
    /** Wave 1: the single time source. The engine's dates and clocks follow this, not its own system clock. */
    private val now: (() -> io.github.tavantuan24.asalife.domain.time.TimeSnapshot)? = null,
    /**
     * Wave 3: save (`PHOTO_SAVE`) or share (`PHOTO_SHARE`) a photo the engine took. Runs in the main
     * process and checks the path itself; returns null when done or a short reason
     * (`permission`, `path`, `io`, `unsupported`).
     */
    private val photoExport: suspend (action: String, path: String) -> String? = { _, _ -> "unsupported" },
    /** Wave 3: the user turned visit invites on or off (schedule or cancel the worker). */
    private val onInvites: (enabled: Boolean) -> Unit = {},
    /** Wave 3: life or coins changed (refresh the home-screen widget). */
    private val onLifeChanged: () -> Unit = {},
    /** r2: false when the system blocks notifications, so the settings show it and invites stay off. */
    private val notifyAllowed: () -> Boolean = { true },
    private val log: (String) -> Unit = {},
) {
    private var trayActive = false
    private var lastAsa: Triple<String?, Pair<Int, Int>?, String?>? = null

    private val readyLock = kotlinx.coroutines.sync.Mutex()
    private var readyDone = false
    private var cachedHello: HostMessage? = null

    /** Review round E: engine.ready runs that did the full arrive (one per session) and coalesced repeats. */
    var readyRuns = 0
        private set
    var readyCoalesced = 0
        private set

    /** Review r4: true once a host.hello went out in this session (request.resync adds one otherwise). */
    var helloSent = false
        private set

    suspend fun onEngineMessage(type: String, id: String, payload: JsonObject): List<HostMessage> = try {
        handle(type, id, payload)
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (error: Exception) {
        log("host error on $type: ${error.message ?: error::class.simpleName}")
        when (type) {
            "engine.ready" -> readyFailed(id, error)
            // Round I TECH 4: a resync is always answered, so the engine clears its in-flight flag.
            "request.resync" -> listOf(lifeError("life_io", (error.message ?: error::class.simpleName ?: "").take(120), id))
            else -> emptyList()
        }
    }

    /**
     * Review r4: a failing engine.ready must not leave the engine waiting forever: retry once, and
     * if that fails too reply with engine.error so the engine shows its retry card at once.
     */
    private suspend fun readyFailed(id: String, first: Exception): List<HostMessage> = try {
        handle("engine.ready", id, JsonObject(emptyMap()))
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (error: Exception) {
        log("engine.ready failed twice: ${error.message ?: error::class.simpleName}")
        listOf(
            HostMessage(
                "engine.error",
                buildJsonObject {
                    put("code", "host_ready_failed")
                    put("detail", (first.message ?: first::class.simpleName ?: "").take(120))
                },
                id,
            ),
        )
    }

    private suspend fun handle(type: String, id: String, payload: JsonObject): List<HostMessage> = when (type) {
        "engine.ready" -> readyLock.withLock {
            // Review round E (tech 2): a second engine.ready (timed resend, or two in flight) is answered
            // from the cached hello and a fresh scene read, without onEnter/arrive/tray side effects again.
            // Round F TECH 3: the repeat gets a freshly built hello (coins, ambient, locale may have
            // moved since), never the stale cached one; still no onEnter / arrive / tray side effects.
            if (readyDone && cachedHello != null) {
                readyCoalesced++
                return@withLock listOf(hello(replyTo = id)) + sceneLoads()
            }
            readyRuns++
            prepare()
            trayActive = false
            // Review r2: offline guest visits + the return card, computed in Kotlin before the visit is recorded.
            arriveLife()
            val presence = dailyRewards?.onEnter(userId())
            runCatching { onLifeChanged() }
            val out = mutableListOf(hello(replyTo = id))
            val load = sceneLoad(presence)
            if (load != null) {
                out += splitOverCap(load)
                val pending = takePendingFurnitureId()
                if (pending != null) {
                    trayActive = true
                    out += editMode(enabled = true, pendingFurnitureId = pending)
                }
            } else {
                log("scene.load unavailable (AsaHome not seeded)")
            }
            cachedHello = out.first()
            readyDone = true
            out
        }
        "request.place", "request.move", "request.remove" -> layoutRequest(type, payload)
        "request.resync" -> {
            log("resync: ${payload.str("reason")}")
            // Review r4: an engine that never got host.hello (lost while the host was down) gets it now.
            // The engine says whether it has one ("hello"); without the flag, whether this session sent one.
            val flag = payload["hello"]?.toString()?.trim('"')
            val needHello = if (flag != null) flag == "false" else !helloSent
            // Round G TECH 3: a life revision mismatch asks for the life only: scene.life (a full
            // life, new base), never a scene.load + room rebuild. Real resyncs keep scene.load.
            if (payload["lifeOnly"]?.toString()?.trim('"') == "true" && !needHello) {
                lifeOnlyResyncs++
                // Round H TECH 1: always answered. No life (no user / store not ready): engine.error, so the
                // engine clears its in-flight flag at once instead of waiting for its timeout.
                // Round I TECH 4: a throwing snapshot (store I/O) answers engine.error life_io, and an
                // over-cap life answers life_too_big, never silence (the engine would wait for its timeout).
                val snap = try {
                    Result.success(lifeJson())
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (error: Exception) {
                    log("lifeOnly resync: life snapshot failed: ${error.message ?: error::class.simpleName}")
                    Result.failure(error)
                }
                when {
                    snap.isFailure -> listOf(lifeError("life_io", (snap.exceptionOrNull()?.message ?: "snapshot").take(120), id))
                    snap.getOrNull() == null -> listOf(lifeError("life_unavailable", "request.resync lifeOnly", id))
                    else -> { val (l, rev) = lifeFull(snap.getOrThrow()!!); listOf(lifeMessage(l, JsonPrimitive(rev), id)) }
                }
            } else {
                (if (needHello) listOf(hello()) else emptyList()) + sceneLoads()
            }
        }
        "event.ui" -> when (val action = payload.str("action")) {
            // Round F TECH 2: the host answers EXIT after everything queued before it was handled
            // (the service runs engine messages one at a time, in order), so the engine can quit.
            "EXIT" -> listOf(HostMessage("host.exit_ok", buildJsonObject { put("ok", true) }, id))
            "OPEN_INVENTORY" -> {
                trayActive = true
                listOf(editMode(enabled = true, pendingFurnitureId = null))
            }
            "PLACE_FURNITURE" -> {
                val fid = payload.str("furnitureId").orEmpty()
                if (fid.isBlank()) {
                    log("PLACE_FURNITURE missing furnitureId")
                    emptyList()
                } else {
                    trayActive = true
                    listOf(editMode(enabled = true, pendingFurnitureId = fid))
                }
            }
            "DEBUG_GRANT_COINS" -> {
                if (!appDebug()) {
                    log("DEBUG_GRANT_COINS ignored (appDebug=false)")
                    emptyList()
                } else {
                    grantDebugCoins()
                    sceneLoads()
                }
            }
            "SWITCH_ROOM" -> {
                val roomId = payload.str("roomId")
                if (roomId.isNullOrBlank()) {
                    log("SWITCH_ROOM missing roomId")
                    emptyList()
                } else if (!selectRoom(roomId)) {
                    log("SWITCH_ROOM refused ($roomId)")
                    emptyList()
                } else {
                    sceneLoads()
                }
            }
            "APPLY_STYLE" -> {
                val styleId = payload.str("styleId")
                if (styleId.isNullOrBlank()) {
                    log("APPLY_STYLE missing styleId")
                    emptyList()
                } else if (!applyRoomStyle(styleId)) {
                    log("APPLY_STYLE refused ($styleId)")
                    emptyList()
                } else {
                    sceneLoads()
                }
            }
            "BUY_FURNITURE" -> buyFurnitureEvent(payload)
            // Phase 1 gift box (R1): Kotlin rolls and grants; the engine only animates the result.
            "OPEN_GIFT" -> listOfNotNull(dailyRewards?.openGift(userId())?.let { presenceMessage(it) })
            // Phase 2 walk (C4): the engine's "back in N minutes" countdown ran out; Kotlin decides and grants.
            "WALK_CHECK" -> listOfNotNull(dailyRewards?.snapshot(userId())?.let { presenceMessage(it) })
            // Wave 2 life (Kotlin-owned): care menu, weekly story, engine-local data, keepsake shelf, memory book.
            "CARE" -> withLife(payload.str("op")) { life, uid ->
                life.care(
                    uid, payload.str("kind").orEmpty(), payload["raining"]?.toString() == "true",
                    proposed = payload["proposed"]?.toString() == "true",
                    // Review r3: the micro-moment's result (perfect | ok) and the picked book.
                    quality = payload.str("quality").orEmpty(), choice = payload.str("choice").orEmpty(),
                )
            }
            "STORY_READ" -> withLife(payload.str("op")) { life, uid -> life.readChapter(uid) }
            // Review r2: guests (pet = the guest task), milestone gifts, the offline-visit message.
            "GUEST_PET" -> withLife(payload.str("op")) { life, uid -> life.pet(uid, payload.str("kind").orEmpty()) }
            "GUEST_GIFT_OPEN" -> withLife(payload.str("op")) { life, uid ->
                life.openGift(uid, payload.str("kind").orEmpty(), payload.str("milestone")?.toIntOrNull() ?: -1)
            }
            "AWAY_SEEN" -> withLife { life, uid -> life.awaySeen(uid) }
            // Review r4: op ids on LOCAL_SET (photo index), SHELF_SET, MEMORY_OPEN, LIFE_EVENT, INVITES_SET.
            "LOCAL_SET" -> withLife(payload.str("op")) { life, uid ->
                life.localSet(uid, payload.str("section").orEmpty(), payload.str("key").orEmpty(), payload.str("value").orEmpty())
            }
            "SHELF_SET" -> withLife(payload.str("op")) { life, uid ->
                val ids = (payload["ids"] as? JsonArray)?.mapNotNull { (it as? JsonPrimitive)?.content } ?: emptyList()
                life.setShelf(uid, ids)
            }
            "MEMORY_OPEN" -> withLife(payload.str("op")) { life, uid -> life.openMemory(uid, payload.str("month").orEmpty()) }
            // Small in-room moments that count for today's tasks (whitelist; nothing else is accepted).
            "LIFE_EVENT" -> {
                val ev = payload.str("event").orEmpty()
                if (ev in LIFE_EVENTS) withLife(payload.str("op")) { life, uid -> life.event(uid, ev) } else emptyList()
            }
            "PHOTO_SAVE", "PHOTO_SHARE" -> {
                val path = payload.str("path").orEmpty()
                val reason = if (path.isBlank()) "path" else photoExport(action, path)
                listOf(
                    HostMessage(
                        "photo.result",
                        buildJsonObject {
                            put("action", action)
                            put("ok", reason == null)
                            put("reason", reason ?: "")
                        },
                    ),
                )
            }
            "INVITES_SET" -> {
                val on = payload["on"]?.toString()?.trim('"') == "true"
                val out = withLife(payload.str("op")) { life, uid -> life.localSet(uid, "flags", "invites", if (on) "true" else "false") }
                // Round E: the worker follows only a choice Kotlin really saved (not a blocked store
                // or a refused op), so the app and the room never disagree.
                if (lastLifeAccepted) onInvites(on) else invitesSkipped++
                out
            }
            null -> emptyList()
            else -> {
                onUiAction(action, payload.str("category"))
                emptyList()
            }
        }
        "event.asa_state" -> {
            saveAsa(payload)
            emptyList()
        }
        "event.interaction" -> {
            log("$type ${payload}")
            val kind = payload.str("kind").orEmpty().uppercase()
            if (kind in setOf("TALK", "GREET", "TAP", "WAVE")) {
                listOfNotNull(dailyRewards?.onTalk(userId())?.let { if (it.hasNews()) presenceMessage(it) else null })
            } else {
                emptyList()
            }
        }
        "engine.scene_loaded", "engine.pong", "event.perf", "engine.error" -> {
            log("$type ${payload}")
            emptyList()
        }
        else -> {
            log("unknown engine message $type")
            emptyList()
        }
    }

    /** Round E: whether the last life action was accepted (INVITES_SET gates onInvites on it). */
    var lastLifeAccepted = false
        private set
    var invitesSkipped = 0
        private set

    /**
     * Review r2: [op] makes a resend after a reconnect idempotent: the cached result comes back
     * (no second grant, no second cooldown), with `op` echoed so the engine can drop its pending copy.
     */
    private suspend fun withLife(
        op: String? = null,
        block: suspend (io.github.tavantuan24.asalife.asahome.life.AsaHomeLife, String) -> io.github.tavantuan24.asalife.asahome.life.LifeResult,
    ): List<HostMessage> {
        lastLifeAccepted = false
        val rewards = dailyRewards ?: return emptyList()
        val life = rewards.life ?: return emptyList()
        val uid = userId()
        // Review r3: action + op id in one locked save (a resend gets the cached answer).
        val r = life.applyOnce(uid, op) { block(life, uid) }
        lastLifeAccepted = r.accepted
        val resultJson = io.github.tavantuan24.asalife.asahome.life.AsaHomeLife.resultJson(r)
        var update = HostMessage(
            "life.update",
            buildJsonObject {
                put("result", resultJson)
                // Round F TECH 3: a revisioned delta against the last life the engine got.
                lifeWire(withNotify(life.snapshot(uid))).forEach { (k, v) -> put(k, v) }
                if (!op.isNullOrBlank()) put("op", op)
            },
        )
        // Review round J T2: life.update goes through the wire cap too. Over it, the result still
        // goes (rewards are never lost) without the life, flagged life_too_big; the engine's base is
        // forgotten, so it asks a life-only resync (answered with a trimmed life, T4).
        val n = AsaHomeLifeWire.wireChars(update)
        if (n > wireCap) {
            log("life.update over the cap ($n chars): result only, life_too_big")
            lastLife = null
            lifeTooBigUpdates++
            update = HostMessage(
                "life.update",
                buildJsonObject {
                    put("result", resultJson)
                    put("error", "life_too_big")
                    if (!op.isNullOrBlank()) put("op", op)
                },
            )
        }
        val out = mutableListOf(update)
        if (r.justTasks.isNotEmpty() || r.hasCoins) out += presenceMessage(rewards.snapshot(uid, justTasks = r.justTasks))
        runCatching { onLifeChanged() }
        return out
    }

    private suspend fun lifeJson(): JsonObject? = dailyRewards?.life?.snapshot(userId())?.let(::withNotify)

    // ------------------------------------------------------------------ round F TECH 3: life revisions
    /** Revision of the last full or delta life sent; the engine applies a delta only on its base. */
    var lifeRev = 0L
        private set
    private var lastLife: JsonObject? = null
    /** The full life the engine holds after the last scene.load / life.update (tests, tools). */
    val lastLifeSent: JsonObject? get() = lastLife
    /** Round G TECH 3: life-only resyncs answered with scene.life. */
    var lifeOnlyResyncs = 0
        private set
    /** Round G TECH 4: life messages the service could not deliver. */
    var lifeUndelivered = 0
        private set

    /**
     * Round G TECH 4: a message the service could not deliver (not SENT). For a life carrier the
     * engine's base is unknown now, so forget it: the next life.update is full (with a new lifeRev).
     */
    fun onUndelivered(type: String) {
        if (type in LIFE_CARRIERS) {
            lifeUndelivered++
            lastLife = null
        }
    }

    /** A full life (scene.load / scene.life): resets the base. */
    private fun lifeFull(snapshot: JsonObject): Pair<JsonObject, Long> {
        lifeRev++
        lastLife = snapshot
        return snapshot to lifeRev
    }

    /**
     * Round K TECH 5: the engine's base is a TRIMMED life (scene.life over the cap): later updates
     * are diffed trimmed-against-trimmed at the same [trimKeep], so only what changed goes (a
     * trimmed list that moved, a counter), never the full lists against the trimmed base, which
     * went over the cap and forced a resync on every action. Cleared once a full life fits again.
     */
    private var trimKeep: Int? = null
    /** Tests: the engine's base is trimmed at this list length (null: a full life). */
    val trimmedBase: Int? get() = trimKeep
    /** Tests (round K TECH 5): the wire cap the session checks against (the engine's is fixed). */
    internal var wireCap: Int = MAX_WIRE_CHARS

    /** life.update fields: {rev, base, delta, removed} when the engine has a base, else {life, lifeRev}. */
    private fun lifeWire(full: JsonObject): Map<String, kotlinx.serialization.json.JsonElement> {
        val old = lastLife
        val keep = trimKeep
        if (old == null) {
            // a full life: untrimmed when it fits again, else trimmed like the engine's last base
            val snap = if (keep != null && !fitsFull(full)) AsaHomeLifeWire.trim(full, keep) else full.also { trimKeep = null }
            val (l, rev) = lifeFull(snap)
            return mapOf("life" to l, "lifeRev" to JsonPrimitive(rev))
        }
        // round L tech P3 2: once the full life fits again the trimmed base is left behind (the delta
        // carries the full lists once, then it is a full life like any other)
        if (keep != null && fitsFull(full)) trimKeep = null
        val snapshot = if (trimKeep != null) AsaHomeLifeWire.trim(full, trimKeep!!) else full
        val (delta, removed) = AsaHomeLifeWire.diff(old, snapshot)
        val base = lifeRev
        lifeRev++
        lastLife = snapshot
        return mapOf(
            "rev" to JsonPrimitive(lifeRev),
            "base" to JsonPrimitive(base),
            "delta" to delta,
            "removed" to JsonArray(removed.map { JsonPrimitive(it) }),
        )
    }

    /**
     * Round L tech P3 2: the ONE size check for "does a full life fit": the wire size of a life.update
     * carrying it ([AsaHomeLifeWire.wireChars], as every cap check), with 4 KB left for the result.
     */
    internal fun fitsFull(life: JsonObject): Boolean =
        AsaHomeLifeWire.wireChars(HostMessage("life.update", buildJsonObject { put("life", life); put("lifeRev", JsonPrimitive(lifeRev)) })) <= wireCap - 4096

    /** Scene loads for the engine: one message, or scene.load + scene.life when over [MAX_WIRE_CHARS]. */
    suspend fun sceneLoads(presence: AsaHomePresence? = null): List<HostMessage> = sceneLoad(presence)?.let(::splitOverCap) ?: emptyList()

    /**
     * Round F TECH 3: a scene.load over the wire cap is split instead of dropped: the scene (without
     * life) first, then `scene.life` with the life snapshot (and its revision).
     */
    fun splitOverCap(load: HostMessage): List<HostMessage> {
        if (AsaHomeLifeWire.wireChars(load) <= wireCap) return listOf(load)   // round L tech P3 2: the session's cap
        val life = load.payload["life"] ?: return listOf(load)
        val rev = load.payload["lifeRev"] ?: JsonPrimitive(lifeRev)
        splits++
        log("scene.load over the cap (${AsaHomeLifeWire.wireChars(load)} chars): split into scene.load + scene.life")
        return listOf(
            load.copy(payload = JsonObject(load.payload - "life" - "lifeRev")),
            lifeMessage(life, rev, load.replyTo),
        )
    }

    /** Review round J T2: life.updates sent without their life (over the cap). */
    var lifeTooBigUpdates = 0
        private set
    /** Review round J T4: lives sent trimmed to fit the cap. */
    var lifeTrims = 0
        private set

    /** Round I TECH 4: life-only resync answers that could not carry a life. */
    var lifeErrors = 0
        private set

    private fun lifeError(code: String, detail: String, replyTo: String?): HostMessage {
        lifeErrors++
        return HostMessage("engine.error", buildJsonObject { put("code", code); put("detail", detail) }, replyTo)
    }

    /**
     * Round I TECH 4: scene.life checked against the wire cap. A life that alone is over the cap cannot
     * be split further: the engine would drop it, so it gets engine.error life_too_big and the next
     * life.update (with a fresh base) carries it as a delta-free full life again.
     */
    fun lifeMessage(life: kotlinx.serialization.json.JsonElement, rev: kotlinx.serialization.json.JsonElement, replyTo: String?): HostMessage {
        val msg = HostMessage("scene.life", buildJsonObject { put("life", life); put("lifeRev", rev) }, replyTo)
        val n = AsaHomeLifeWire.wireChars(msg)
        if (n <= wireCap) {
            if (life is JsonObject && life["trimmed"] == null) trimKeep = null
            return msg
        }
        // Review round J T4: summarise before giving up (a full-but-trimmed life breaks the too-big loop).
        if (life is JsonObject) {
            for (keep in intArrayOf(AsaHomeLifeWire.TRIM_LIST, 8, 2)) {
                val t = AsaHomeLifeWire.trim(life, keep)
                val tm = HostMessage("scene.life", buildJsonObject { put("life", t); put("lifeRev", rev) }, replyTo)
                if (AsaHomeLifeWire.wireChars(tm) <= wireCap) {
                    log("scene.life over the cap ($n chars): sent trimmed (keep $keep)")
                    lifeTrims++
                    lastLife = t
                    trimKeep = keep
                    return tm
                }
            }
        }
        log("scene.life over the cap ($n chars): engine.error life_too_big")
        lastLife = null
        return lifeError("life_too_big", "scene.life $n chars", replyTo)
    }

    var splits = 0
        private set

    private fun withNotify(snapshot: JsonObject): JsonObject =
        JsonObject(snapshot + ("notifyAllowed" to kotlinx.serialization.json.JsonPrimitive(runCatching { notifyAllowed() }.getOrDefault(true))))

    private suspend fun arriveLife() {
        val life = dailyRewards?.life ?: return
        val uid = userId()
        val ids = runCatching {
            val scene = home.loadScene(uid, geometry)
            val room = scene?.state?.activeRoomId
            scene?.placements?.filter { room == null || it.roomId == room }?.map { it.furnitureId }
        }.getOrNull() ?: emptyList()
        val lures = io.github.tavantuan24.asalife.asahome.life.AsaHomeLifeExtras.luresMet(ids)
        // Review r3: what the room can do filters today's tasks and the return card.
        val caps = io.github.tavantuan24.asalife.asahome.life.AsaHomeLifeExtras.capabilities(ids)
        runCatching { life.arrive(uid, lures, scheduleSlot(), caps, ids) }.onFailure { if (it is CancellationException) throw it }
    }

    // ------------------------------------------------------------------ outgoing builders

    suspend fun hello(replyTo: String? = null): HostMessage = helloMessage(replyTo).also { helloSent = true }

    private suspend fun helloMessage(replyTo: String? = null): HostMessage = HostMessage(
        "host.hello",
        buildJsonObject {
            put("protocol", PROTOCOL_VERSION)
            put("locale", locale)
            put("reducedMotion", reducedMotion())
            put("appDebug", appDebug())
            put("soundEnabled", soundEnabled())
            put("authoritative", "kotlin")
            coins()?.let { put("coins", it) }
            putAmbient(this)
            // Round F TECH 3: no life in host.hello (scene.load right after carries it, once).
        },
        replyTo,
    )

    /** Full authoritative snapshot of the active house; null when AsaHome is not seeded for this user. */
    suspend fun sceneLoad(presence: AsaHomePresence? = null): HostMessage? {
        val uid = userId()
        val scene = home.loadScene(uid, geometry) ?: return null
        val unlocked = scene.rooms.filter { home.isRoomUnlocked(uid, it.houseId, it.roomId) }
        val rooms = unlocked.ifEmpty { scene.rooms }
        val payload = scenePayload(scene, rooms, AsaHomeOutfit.normalize(outfit()))
        val styles = stylePayload(uid, scene.state.activeHouseId, scene.state.activeRoomId)
        val extra = buildMap {
            put("styles", styles)
            put("shop", shopCatalog())
            coins()?.let { put("coins", JsonPrimitive(it)) }
            putAmbientInto(this)
            lifeJson()?.let { val (l, rev) = lifeFull(it); put("life", l); put("lifeRev", JsonPrimitive(rev)) }
            val pres = presence ?: dailyRewards?.snapshot(uid)
            if (pres != null) put("presence", pres.toJson())
        }
        return HostMessage("scene.load", JsonObject(payload + extra))
    }

    suspend fun editMode(enabled: Boolean, pendingFurnitureId: String?): HostMessage {
        val inventory = furniture.inventory(userId()).filter { it.quantity > 0L }.sortedBy { it.furnitureId }
        return HostMessage(
            "edit.mode",
            buildJsonObject {
                put("enabled", enabled)
                if (pendingFurnitureId != null) put("pendingFurnitureId", pendingFurnitureId)
                put(
                    "inventory",
                    buildJsonArray {
                        inventory.forEach { item ->
                            add(buildJsonObject {
                                put("furnitureId", item.furnitureId)
                                put("available", item.stored)
                            })
                        }
                    },
                )
            },
        )
    }

    // ------------------------------------------------------------------ requests

    private suspend fun layoutRequest(type: String, p: JsonObject): List<HostMessage> {
        val uid = userId()
        val operationId = p.str("operationId")
        val change = decodeChange(type, p)
        if (change == null) {
            val revision = home.state(uid)?.layoutRevision ?: 0L
            return listOf(rejected(operationId.orEmpty(), revision, LayoutRejectReason.INVALID_OPERATION.wire, "malformed_request"))
        }
        val result = furniture.applyLayoutRequest(uid, change, geometry)
        val out = mutableListOf(resultMessage(result))
        if (result.accepted && (result.upserts.isNotEmpty() || result.removals.isNotEmpty())) {
            out += HostMessage("scene.patch", patchPayload(result))
            if (trayActive && type != "request.move") out += editMode(enabled = true, pendingFurnitureId = null)
            // review round I G5: placing or moving counts toward the decorate goal
            if (type != "request.remove") dailyRewards?.life?.let { l -> runCatching { l.noteDecorate(uid) } }
            if (type == "request.place") {
                val cat = result.upserts.firstOrNull()?.furnitureId?.let { catalog.furniture(it)?.category?.name }
                dailyRewards?.onPlace(uid, cat)?.let { if (it.hasNews()) out += presenceMessage(it) }
            }
        }
        return out
    }

    private fun resultMessage(result: LayoutResult) = HostMessage(
        "request.result",
        buildJsonObject {
            put("operationId", result.operationId)
            put("accepted", result.accepted)
            result.rejection?.let { rejection ->
                put("reason", rejection.reason.wire)
                rejection.detail?.let { put("detail", it) }
            }
            put("revision", result.revision)
            if (result.warnings.isNotEmpty()) put("warnings", JsonArray(result.warnings.map(::JsonPrimitive)))
        },
    )

    private fun rejected(operationId: String, revision: Long, reason: String, detail: String) = HostMessage(
        "request.result",
        buildJsonObject {
            put("operationId", operationId)
            put("accepted", false)
            put("reason", reason)
            put("detail", detail)
            put("revision", revision)
        },
    )

    private suspend fun saveAsa(p: JsonObject) {
        val roomId = p.str("roomId")
        val pos = p["pos"] as? JsonObject
        val x = pos?.int("x")
        val y = pos?.int("y")
        val facing = p.str("facing")?.takeIf { it in FACINGS }
        val key = Triple(roomId, if (x != null && y != null) x to y else null, facing)
        if (key == lastAsa) return
        lastAsa = key
        home.saveAsaPosition(userId(), roomId, x, y, facing)
    }

    private suspend fun buyFurnitureEvent(payload: JsonObject): List<HostMessage> {
        val furnitureId = payload.str("furnitureId").orEmpty()
        val operationId = payload.str("operationId").orEmpty()
        val quantity = (payload["quantity"] as? JsonPrimitive)?.longOrNull ?: 1L
        if (furnitureId.isBlank() || operationId.isBlank() || quantity <= 0L) {
            return listOf(shopResult(operationId, furnitureId, HomePurchaseResult.InvalidOperation))
        }
        val result = buyFurniture(furnitureId, quantity, operationId)
        val accepted = result is HomePurchaseResult.Purchased || result is HomePurchaseResult.AlreadyPurchased
        val out = mutableListOf(shopResult(operationId, furnitureId, result))
        if (result is HomePurchaseResult.Purchased) {
            // Review round E memory: Asa remembers the last thing bought (and a reached saving goal).
            dailyRewards?.life?.let { l -> runCatching { l.notePurchase(userId(), furnitureId, catalog.furniture(furnitureId)?.name ?: furnitureId) } }
        }
        if (accepted) {
            trayActive = true
            out += sceneLoads()
            out += editMode(enabled = true, pendingFurnitureId = furnitureId)
        }
        return out
    }

    private suspend fun shopResult(operationId: String, furnitureId: String, result: HomePurchaseResult): HostMessage =
        HostMessage(
            "shop.result",
            buildJsonObject {
                put("operationId", operationId)
                put("furnitureId", furnitureId)
                put("accepted", result is HomePurchaseResult.Purchased || result is HomePurchaseResult.AlreadyPurchased)
                val reason = shopReason(result)
                if (reason != null) put("reason", reason)
                coins()?.let { put("coins", it) }
            },
        )

    private suspend fun presenceMessage(presence: AsaHomePresence): HostMessage {
        val json = presence.toJson()
        val balance = coins()
        return HostMessage("host.presence", if (balance == null) json else JsonObject(json + ("coins" to JsonPrimitive(balance))))
    }

    /** Wave 1 time source: epoch millis + the user's UTC offset (minutes) at that instant. */
    fun clockFields(): Map<String, JsonPrimitive> {
        val snap = now?.invoke() ?: return emptyMap()
        val offset = snap.zone.offsetAt(snap.instant).totalSeconds / 60
        return mapOf(
            "nowEpochMs" to JsonPrimitive(snap.instant.toEpochMilliseconds()),
            "utcOffsetMinutes" to JsonPrimitive(offset),
        )
    }

    private suspend fun putAmbient(builder: kotlinx.serialization.json.JsonObjectBuilder) {
        clockFields().forEach { (k, v) -> builder.put(k, v) }
        val slot = AsaHomeAmbient.normalizeSlot(scheduleSlot())
        if (slot.isNotEmpty()) builder.put("scheduleSlot", slot)
        AsaHomeAmbient.minutesLeft(scheduleMinutesLeft())?.let { builder.put("scheduleMinutesLeft", it) }
        val hour = clockHour()
        if (hour != null) {
            val h = AsaHomeAmbient.normalizeHour(hour)
            builder.put("clockHour", h)
            builder.put("lighting", AsaHomeAmbient.lighting(h))
        }
    }

    private suspend fun putAmbientInto(map: MutableMap<String, kotlinx.serialization.json.JsonElement>) {
        map.putAll(clockFields())
        val slot = AsaHomeAmbient.normalizeSlot(scheduleSlot())
        if (slot.isNotEmpty()) map["scheduleSlot"] = JsonPrimitive(slot)
        AsaHomeAmbient.minutesLeft(scheduleMinutesLeft())?.let { map["scheduleMinutesLeft"] = JsonPrimitive(it) }
        val hour = clockHour()
        if (hour != null) {
            val h = AsaHomeAmbient.normalizeHour(hour)
            map["clockHour"] = JsonPrimitive(h)
            map["lighting"] = JsonPrimitive(AsaHomeAmbient.lighting(h))
        }
    }

    private suspend fun stylePayload(userId: String, houseId: String, roomId: String?): JsonArray {
        val completed = home.projects(userId).filter { it.status == HomeProjectStatus.COMPLETED }.map { it.projectDefId }.toSet()
        val unlocks = HomeUnlocks(catalog, completed)
        val look = home.appearances(userId, houseId).firstOrNull { it.roomId == roomId }
        val room = catalog.room(houseId, roomId ?: "")
        val wall = look?.wallStyleId ?: room?.defaultWallStyleId
        val floor = look?.floorStyleId ?: room?.defaultFloorStyleId
        return buildJsonArray {
            catalog.styles.forEach { style ->
                add(buildJsonObject {
                    put("id", style.id)
                    put("name", style.name)
                    put("surface", style.surface.name)
                    put("unlocked", unlocks.isStyleUnlocked(houseId, style.id))
                    put("applied", style.id == wall || style.id == floor)
                })
            }
        }
    }

    companion object {
        /** Wave 2: engine moments accepted by `LIFE_EVENT` (care, story, photo, guests have their own actions). */
        val LIFE_EVENTS = setOf("water", "notice", "treat")   // round F: "notice" = a guest trace tapped or Asa's note read
        /** Round G TECH 4: host messages that carry a life (full or delta). */
        val LIFE_CARRIERS = setOf("life.update", "scene.load", "scene.life")
        const val PROTOCOL_VERSION = 1
        /** Round F TECH 3: the one wire cap (chars) shared with the engine side (BridgeEnvelope.MAX_WIRE_CHARS). */
        const val MAX_WIRE_CHARS = 256 * 1024
        private val FACINGS = setOf("N", "E", "S", "W")

        /** `request.place|move|remove` payload → [LayoutChange]; null when a required field is missing. */
        fun decodeChange(type: String, p: JsonObject): LayoutChange? {
            val operationId = p.str("operationId") ?: return null
            val baseRevision = (p["baseRevision"] as? JsonPrimitive)?.longOrNull ?: return null
            return when (type) {
                "request.place" -> {
                    val pos = p["pos"] as? JsonObject ?: return null
                    LayoutChange.Place(
                        operationId = operationId,
                        baseRevision = baseRevision,
                        furnitureId = p.str("furnitureId") ?: return null,
                        roomId = p.str("roomId") ?: return null,
                        x = pos.int("x") ?: return null,
                        y = pos.int("y") ?: return null,
                        rotation = p.int("rotation") ?: 0,
                        // ADR-015: optional SURFACE parent; MUST map to parentPlacementId.
                        parentPlacementId = p.str("parentId")?.takeIf { it.isNotBlank() },
                    )
                }
                "request.move" -> {
                    val pos = p["pos"] as? JsonObject ?: return null
                    LayoutChange.Move(
                        operationId = operationId,
                        baseRevision = baseRevision,
                        placementId = p.str("placementId") ?: return null,
                        x = pos.int("x") ?: return null,
                        y = pos.int("y") ?: return null,
                        rotation = p.int("rotation") ?: 0,
                    )
                }
                "request.remove" -> LayoutChange.Remove(operationId, baseRevision, p.str("placementId") ?: return null)
                else -> null
            }
        }

        fun scenePayload(scene: HomeSceneRecord, rooms: List<RoomRecord> = scene.rooms, outfit: String = AsaHomeOutfit.DEFAULT): JsonObject {
            val appearance = scene.appearances.associateBy { it.roomId }
            val roomIds = rooms.map { it.roomId }.toSet()
            val activeRoom = scene.state.activeRoomId.takeIf { it in roomIds } ?: rooms.firstOrNull()?.roomId.orEmpty()
            val state = scene.state
            return buildJsonObject {
                put("houseId", state.activeHouseId)
                put("revision", state.layoutRevision)
                put("activeRoomId", activeRoom)
                put(
                    "rooms",
                    buildJsonArray {
                        rooms.sortedBy { it.sortOrder }.forEach { room ->
                            val look = appearance[room.roomId]
                            add(roomDef(room, look?.wallStyleId ?: room.defaultWallStyleId, look?.floorStyleId ?: room.defaultFloorStyleId))
                        }
                    },
                )
                put("catalog", buildJsonArray { scene.furniture.sortedBy { it.id }.forEach { add(furnitureDef(it)) } })
                put("placements", buildJsonArray { scene.placements.filter { it.roomId in roomIds }.forEach { add(placementDto(it)) } })
                put(
                    "asa",
                    buildJsonObject {
                        put("outfit", outfit)
                        val asaRoom = state.asaRoomId?.takeIf { it in roomIds } ?: activeRoom
                        put("roomId", asaRoom)
                        if (state.asaRoomId == asaRoom && state.asaX != null && state.asaY != null) {
                            put("pos", grid(state.asaX, state.asaY))
                        }
                        state.asaFacing?.takeIf { it in FACINGS }?.let { put("facing", it) }
                    },
                )
            }
        }

        fun patchPayload(result: LayoutResult): JsonObject = buildJsonObject {
            put("revision", result.revision)
            put("upserts", buildJsonArray { result.upserts.forEach { add(placementDto(it)) } })
            put("removals", JsonArray(result.removals.map(::JsonPrimitive)))
        }

        fun roomDef(room: RoomRecord, wallStyleId: String, floorStyleId: String): JsonObject = buildJsonObject {
            put("roomId", room.roomId)
            put("name", room.name)
            put("size", buildJsonObject { put("w", room.gridWidth); put("h", room.gridHeight) })
            put("wallStyleId", wallStyleId)
            put("floorStyleId", floorStyleId)
            put("doors", JsonArray(room.doorTiles.map { grid(it.x, it.y) }))
            put("blocked", JsonArray(room.blockedTiles.map { grid(it.x, it.y) }))
        }

        fun furnitureDef(f: FurnitureRecord): JsonObject = buildJsonObject {
            put("furnitureId", f.id)
            put("footprint", buildJsonObject { put("w", f.footprintW); put("h", f.footprintH) })
            put("rotations", JsonArray((0..3).filter { f.allowsRotation(it) }.map(::JsonPrimitive)))
            put("layer", f.layer)
            put("spriteKey", f.spriteKey)
            put("anchor", buildJsonObject { put("x", 0); put("y", 0) }) // engine draws with manifest anchors (ADR-014)
            put("walkable", f.walkable)
            put("hasSurface", f.hasSurface) // ADR-015
            f.interaction?.let { put("interaction", it) }
            put(
                "interactionSpots",
                buildJsonArray {
                    f.interactionSpots.forEach { s -> add(buildJsonObject { put("dx", s.dx); put("dy", s.dy); put("facing", s.facing) }) }
                },
            )
        }

        fun placementDto(p: PlacementRecord): JsonObject = buildJsonObject {
            put("placementId", p.id)
            put("furnitureId", p.furnitureId)
            put("roomId", p.roomId)
            put("pos", grid(p.gridX, p.gridY))
            put("rotation", p.rotation)
            put("layer", p.layer)
            p.parentPlacementId?.let { put("parentId", it) }
        }

        fun shopPayload(offers: List<Offer<FurnitureDef>>, inventory: List<FurnitureInventoryRecord>): JsonArray {
            val stored = inventory.associate { it.furnitureId to it.stored }
            return buildJsonArray {
                offers.forEach { offer ->
                    add(shopItem(offer, stored[offer.item.id] ?: 0L))
                }
            }
        }

        fun shopItem(offer: Offer<FurnitureDef>, stored: Long): JsonObject {
            val status = offer.status
            val unlocked = status !is OfferStatus.Locked
            val canBuy = status is OfferStatus.Available
            return buildJsonObject {
                put("furnitureId", offer.item.id)
                put("name", offer.item.name)
                put("category", offer.item.category.name)
                put("price", offer.price)
                put("owned", offer.owned)
                put("stored", stored)
                put("unlocked", unlocked)
                put("canBuy", canBuy)
                offerReason(status)?.let { put("reason", it) }
            }
        }

        fun shopReason(result: HomePurchaseResult): String? = when (result) {
            is HomePurchaseResult.Purchased, is HomePurchaseResult.AlreadyPurchased -> null
            is HomePurchaseResult.InsufficientFunds -> "insufficient_funds"
            HomePurchaseResult.AlreadyOwned -> "already_owned"
            is HomePurchaseResult.QuantityCapReached -> "quantity_cap"
            is HomePurchaseResult.TierTooLow -> "tier_too_low"
            is HomePurchaseResult.NeedsProject -> "needs_project"
            is HomePurchaseResult.Locked -> "locked"
            HomePurchaseResult.HouseNotOwned -> "house_not_owned"
            HomePurchaseResult.InvalidItem -> "invalid_item"
            HomePurchaseResult.InvalidOperation -> "invalid_operation"
        }

        fun offerReason(status: OfferStatus): String? = when (status) {
            OfferStatus.Available, OfferStatus.Owned -> null
            is OfferStatus.TooExpensive -> "insufficient_funds"
            is OfferStatus.InProgress -> "locked"
            is OfferStatus.Locked -> shopReason(status.reason)
        }

        private fun grid(x: Int, y: Int) = buildJsonObject { put("x", x); put("y", y) }

        private fun JsonObject.str(key: String): String? = (this[key] as? JsonPrimitive)?.takeIf { it.isString }?.contentOrNull

        private fun JsonObject.int(key: String): Int? = (this[key] as? JsonPrimitive)?.intOrNull
    }
}
