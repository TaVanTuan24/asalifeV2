package io.github.tavantuan24.asalife.asahome.bridge

import io.github.tavantuan24.asalife.asahome.ApplyStyleResult
import io.github.tavantuan24.asalife.asahome.AsaHomeFeature
import io.github.tavantuan24.asalife.asahome.catalog.AsaHomeCatalog
import io.github.tavantuan24.asalife.asahome.economy.AsaHomePrices
import io.github.tavantuan24.asalife.asahome.data.LayoutChange
import io.github.tavantuan24.asalife.asahome.data.credit
import io.github.tavantuan24.asalife.asahome.economy.HomePurchaseResult
import io.github.tavantuan24.asalife.asahome.economy.SelectHouseResult
import io.github.tavantuan24.asalife.asahome.data.SeedResult
import io.github.tavantuan24.asalife.data.local.AsaLifeDatabase
import io.github.tavantuan24.asalife.data.local.FileDatabaseFixture
import io.github.tavantuan24.asalife.data.repository.RoomWalletRepository
import io.github.tavantuan24.asalife.data.repository.seededDatabase
import io.github.tavantuan24.asalife.domain.overlay.FloatingAsaOutfit
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.uuid.ExperimentalUuidApi
import kotlin.uuid.Uuid
import kotlinx.coroutines.runBlocking
import kotlinx.datetime.offsetAt
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.boolean
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.long
import kotlinx.serialization.json.put
import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Bridge host on a real Room v16 file database with the bundled catalog: the engine message stream of
 * contract v1 (+ ADR-015) in, authoritative host messages out, and what ends up persisted.
 */
@OptIn(ExperimentalUuidApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], manifest = Config.NONE)
class AsaHomeHostSessionTest {
    private val fixture = FileDatabaseFixture()

    @After
    fun tearDown() = fixture.close()

    private fun op() = Uuid.random().toString()

    private class Env(val db: AsaLifeDatabase, val userId: String, val feature: AsaHomeFeature, val uiActions: MutableList<String>, val session: AsaHomeHostSession)

    private suspend fun env(
        pending: String? = null,
        appDebug: suspend () -> Boolean = { false },
        soundEnabled: suspend () -> Boolean = { true },
    ): Env {
        val (db, userId) = fixture.seededDatabase()
        return env(db, userId, pending, appDebug = appDebug, soundEnabled = soundEnabled)
    }

    private fun env(
        db: AsaLifeDatabase,
        userId: String,
        pending: String? = null,
        outfit: (suspend () -> String)? = null,
        scheduleSlot: suspend () -> String = { "" },
        clockHour: suspend () -> Int? = { null },
        appDebug: suspend () -> Boolean = { false },
        soundEnabled: suspend () -> Boolean = { true },
        minutesLeft: suspend () -> Int? = { null },
    ): Env {
        val feature = AsaHomeFeature.room(db, fixture.time, RoomWalletRepository(db), starterFurniture = false) { userId }
        val ui = mutableListOf<String>()
        var pendingId = pending
        val session = feature.hostSession(
            takePendingFurnitureId = { pendingId.also { pendingId = null } },
            onUiAction = { action, _ -> ui += action },
            outfit = outfit ?: { AsaHomeOutfit.DEFAULT },
            scheduleSlot = scheduleSlot,
            scheduleMinutesLeft = minutesLeft,
            clockHour = clockHour,
            appDebug = appDebug,
            soundEnabled = soundEnabled,
        )
        return Env(db, userId, feature, ui, session)
    }

    private suspend fun Env.send(type: String, payload: JsonObject = JsonObject(emptyMap())) =
        session.onEngineMessage(type, "e-${type.hashCode()}", payload)

    private suspend fun Env.ready(): List<HostMessage> = send("engine.ready", buildJsonObject { put("engine", "godot") })

    private fun place(op: String, base: Long, furnitureId: String, x: Int, y: Int, rotation: Int = 0, parentId: String? = null) = buildJsonObject {
        put("operationId", op)
        put("baseRevision", base)
        put("furnitureId", furnitureId)
        put("roomId", "starter_main")
        put("pos", buildJsonObject { put("x", x); put("y", y) })
        put("rotation", rotation)
        if (parentId != null) put("parentId", parentId)
    }

    private fun JsonObject.long(key: String) = getValue(key).jsonPrimitive.long

    @Test
    fun engineReady_answersHelloThenAuthoritativeSceneLoadOfTheSeededStarterRoom() = runBlocking<Unit> {
        val e = env()
        val out = e.ready()
        assertEquals(listOf("host.hello", "scene.load"), out.map { it.type })
        assertEquals("e-${"engine.ready".hashCode()}", out[0].replyTo)
        assertEquals(1, out[0].payload.getValue("protocol").jsonPrimitive.int)
        assertEquals("kotlin", out[0].payload.getValue("authoritative").jsonPrimitive.content)
        assertEquals(60L, out[0].payload.long("coins"), "the visit task is granted before hello, so the HUD balance is current (gift box waits)")
        val load = out[1].payload
        assertEquals("starter_room", load.getValue("houseId").jsonPrimitive.content)
        assertEquals("starter_main", load.getValue("activeRoomId").jsonPrimitive.content)
        val room = load.getValue("rooms").jsonArray.single().jsonObject
        assertEquals(6, room.getValue("size").jsonObject.getValue("w").jsonPrimitive.int)
        assertEquals("wall_dots_pink", room.getValue("wallStyleId").jsonPrimitive.content)
        val catalog = load.getValue("catalog").jsonArray.map { it.jsonObject }
        assertEquals(AsaHomeCatalog.default.furniture.map { it.id }.toSet(), catalog.map { it.getValue("furnitureId").jsonPrimitive.content }.toSet())
        val desk = catalog.first { it.getValue("furnitureId").jsonPrimitive.content == "desk_wood" }
        assertTrue(desk.getValue("hasSurface").jsonPrimitive.boolean, "ADR-015 hasSurface")
        val wallLamp = catalog.first { it.getValue("furnitureId").jsonPrimitive.content == "lamp_wall" }
        assertEquals(listOf(0, 1), wallLamp.getValue("rotations").jsonArray.map { it.jsonPrimitive.int })
        assertEquals(0, load.getValue("placements").jsonArray.size)
        assertEquals(60L, load.long("coins"))
        val presence = load.getValue("presence").jsonObject
        assertFalse(presence.getValue("gift").jsonObject.getValue("justClaimed").jsonPrimitive.boolean)
        assertIs<SeedResult.Ready>(e.feature.ensureReady())
    }

    @Test
    fun sceneLoad_carriesKotlinsOutfit_readAgainOnEveryLoad_andUnknownValuesAreDefault() = runBlocking<Unit> {
        val (db, userId) = fixture.seededDatabase()
        var current = AsaHomeOutfit.PAJAMA
        val e = env(db, userId, outfit = { current })
        fun List<HostMessage>.outfit() = single { it.type == "scene.load" }.payload.getValue("asa").jsonObject.getValue("outfit").jsonPrimitive.content
        assertEquals("PAJAMA", e.ready().outfit())
        current = "office"
        assertEquals("OFFICE", e.send("request.resync", buildJsonObject { put("reason", "revision_gap") }).outfit())
        current = "tuxedo"
        assertEquals("DEFAULT", e.send("request.resync", buildJsonObject { put("reason", "revision_gap") }).outfit())
        assertEquals("DEFAULT", env().ready().outfit(), "no provider -> DEFAULT")
    }

    @Test
    fun scheduleOutfit_mapsLikeTheBubble_pajamaAndOfficePassThrough() {
        assertEquals("PAJAMA", AsaHomeOutfit.fromSchedule(FloatingAsaOutfit.PAJAMA))
        assertEquals("DEFAULT", AsaHomeOutfit.fromSchedule(FloatingAsaOutfit.DEFAULT))
        assertEquals("OFFICE", AsaHomeOutfit.fromSchedule(FloatingAsaOutfit.OFFICE))
    }

    @Test
    fun hello_carriesAppDebugFromTheHost() = runBlocking<Unit> {
        val on = env(appDebug = { true }).ready().first { it.type == "host.hello" }
        assertTrue(on.payload.getValue("appDebug").jsonPrimitive.boolean)
        val off = env().ready().first { it.type == "host.hello" }
        assertFalse(off.payload.getValue("appDebug").jsonPrimitive.boolean)
    }

    @Test
    fun hello_carriesSoundEnabledFromTheHost() = runBlocking<Unit> {
        val on = env(soundEnabled = { true }).ready().first { it.type == "host.hello" }
        assertTrue(on.payload.getValue("soundEnabled").jsonPrimitive.boolean)
        val off = env(soundEnabled = { false }).ready().first { it.type == "host.hello" }
        assertFalse(off.payload.getValue("soundEnabled").jsonPrimitive.boolean)
    }

    @Test
    fun ready_offersTheGiftBox_openGiftGrantsOnce_andTalkCompletesTheTalkTask() = runBlocking<Unit> {
        val e = env()
        val ready = e.ready()
        val load = ready.single { it.type == "scene.load" }.payload
        val presence = load.getValue("presence").jsonObject
        val gift = presence.getValue("gift").jsonObject
        assertFalse(gift.getValue("justClaimed").jsonPrimitive.boolean, "phase 1: entering no longer auto-opens the gift")
        assertFalse(gift.getValue("claimedToday").jsonPrimitive.boolean)
        val amount = gift.getValue("amount").jsonPrimitive.long
        assertTrue(amount in setOf(AsaHomePrices.GIFT_BOX_SMALL, AsaHomePrices.GIFT_BOX_MEDIUM, AsaHomePrices.GIFT_BOX_LARGE, AsaHomePrices.GIFT_BOX_JACKPOT))
        val beforeOpen = e.db.walletDao().balance(e.userId)
        val opened = e.send("event.ui", buildJsonObject { put("action", "OPEN_GIFT") })
        assertEquals(listOf("host.presence"), opened.map { it.type })
        val og = opened[0].payload.getValue("gift").jsonObject
        assertTrue(og.getValue("justClaimed").jsonPrimitive.boolean)
        assertEquals(amount, og.getValue("amount").jsonPrimitive.long, "the box holds what was announced")
        assertEquals(beforeOpen + amount, e.db.walletDao().balance(e.userId))
        assertEquals(beforeOpen + amount, opened[0].payload.long("coins"), "presence carries the new balance for the HUD")
        val firstCoins = e.db.walletDao().balance(e.userId)
        val reopen = e.send("event.ui", buildJsonObject { put("action", "OPEN_GIFT") })
        assertFalse(reopen.single().payload.getValue("gift").jsonObject.getValue("justClaimed").jsonPrimitive.boolean)
        val again = e.send("request.resync", buildJsonObject { put("reason", "test") }).single { it.type == "scene.load" }
        assertTrue(again.payload.getValue("presence").jsonObject.getValue("gift").jsonObject.getValue("claimedToday").jsonPrimitive.boolean)
        assertEquals(firstCoins, e.db.walletDao().balance(e.userId), "the box opens once per day")
        val p2 = again.payload.getValue("presence").jsonObject
        assertTrue(p2.containsKey("wishes") && p2.containsKey("bond") && p2.containsKey("streak") && p2.containsKey("diary"))

        val talk = e.send("event.interaction", buildJsonObject { put("kind", "TALK"); put("phase", "STARTED") })
        assertEquals(listOf("host.presence"), talk.map { it.type })
        val tasks = talk[0].payload.getValue("tasks").jsonArray
        assertTrue(tasks.any { it.jsonObject.getValue("id").jsonPrimitive.content == "talk" && it.jsonObject.getValue("justCompleted").jsonPrimitive.boolean })
        val secondTalk = e.send("event.interaction", buildJsonObject { put("kind", "TALK"); put("phase", "STARTED") })
        assertEquals(emptyList(), secondTalk.map { it.type }, "talk reward is once per day")
    }

    @Test
    fun placeMoveRemove_areValidatedByKotlin_answeredWithResultAndPatch_andPersistAcrossRestart() = runBlocking<Unit> {
        val e = env()
        e.ready()
        assertTrue(e.feature.furniture.grantFree(e.userId, "test", mapOf("bed_single_pink" to 1L, "desk_wood" to 1L, "plant_small_a" to 1L)))
        var rev = e.feature.home.state(e.userId)!!.layoutRevision

        val bedOp = op()
        val placed = e.send("request.place", place(bedOp, rev, "bed_single_pink", 1, 0))
        assertEquals(listOf("request.result", "scene.patch", "host.presence"), placed.map { it.type })
        assertTrue(placed[2].payload.getValue("tasks").jsonArray.any { it.jsonObject.getValue("id").jsonPrimitive.content == "place" && it.jsonObject.getValue("justCompleted").jsonPrimitive.boolean })
        assertTrue(placed[0].payload.getValue("accepted").jsonPrimitive.boolean)
        assertEquals(bedOp, placed[0].payload.getValue("operationId").jsonPrimitive.content)
        val patch = placed[1].payload
        assertEquals(rev + 1, patch.long("revision"))
        val bedId = patch.getValue("upserts").jsonArray.single().jsonObject.getValue("placementId").jsonPrimitive.content
        rev += 1

        // stale base revision: rejected, no patch, nothing written
        val stale = e.send("request.place", place(op(), rev - 1, "desk_wood", 4, 0))
        assertEquals(listOf("request.result"), stale.map { it.type })
        assertEquals("stale_revision", stale[0].payload.getValue("reason").jsonPrimitive.content)

        // collision with the bed
        val clash = e.send("request.place", place(op(), rev, "desk_wood", 1, 0))
        assertFalse(clash[0].payload.getValue("accepted").jsonPrimitive.boolean)
        assertEquals("collision", clash[0].payload.getValue("reason").jsonPrimitive.content)

        // desk + plant on it: parentId (ADR-015) maps to parentPlacementId
        val desk = e.send("request.place", place(op(), rev, "desk_wood", 4, 0))
        assertTrue(desk[0].payload.getValue("accepted").jsonPrimitive.boolean, desk[0].payload.toString())
        rev += 1
        val deskId = desk[1].payload.getValue("upserts").jsonArray.single().jsonObject.getValue("placementId").jsonPrimitive.content
        val plant = e.send("request.place", place(op(), rev, "plant_small_a", 4, 0, parentId = deskId))
        assertTrue(plant[0].payload.getValue("accepted").jsonPrimitive.boolean, plant[0].payload.toString())
        rev += 1
        val plantDto = plant[1].payload.getValue("upserts").jsonArray.single().jsonObject
        assertEquals(deskId, plantDto.getValue("parentId").jsonPrimitive.content)
        assertEquals("SURFACE", plantDto.getValue("layer").jsonPrimitive.content)

        // move the bed (rotation 2 is in its mask), then remove it
        val move = e.send(
            "request.move",
            buildJsonObject {
                put("operationId", op()); put("baseRevision", rev); put("placementId", bedId)
                put("pos", buildJsonObject { put("x", 1); put("y", 2) }); put("rotation", 0)
            },
        )
        assertTrue(move[0].payload.getValue("accepted").jsonPrimitive.boolean, move[0].payload.toString())
        rev += 1

        // restart: a new database instance on the same file and a new session see the same layout
        e.db.close()
        val reopened = fixture.open()
        val e2 = env(reopened, e.userId)
        val load = e2.ready()[1].payload
        assertEquals(rev, load.long("revision"))
        val pls = load.getValue("placements").jsonArray.map { it.jsonObject }
        assertEquals(3, pls.size)
        val bed = pls.first { it.getValue("placementId").jsonPrimitive.content == bedId }
        assertEquals(1 to 2, bed.getValue("pos").jsonObject.let { it.getValue("x").jsonPrimitive.int to it.getValue("y").jsonPrimitive.int })
        assertEquals(deskId, pls.first { it.getValue("furnitureId").jsonPrimitive.content == "plant_small_a" }.getValue("parentId").jsonPrimitive.content)

        val removed = e2.send("request.remove", buildJsonObject { put("operationId", op()); put("baseRevision", rev); put("placementId", deskId) })
        assertTrue(removed[0].payload.getValue("accepted").jsonPrimitive.boolean)
        val removals = removed[1].payload.getValue("removals").jsonArray.map { it.jsonPrimitive.content }.toSet()
        assertTrue(deskId in removals, "desk removed; its SURFACE child goes back too (ADR-012): $removals")
        assertTrue(e2.feature.integrityCheck().isEmpty(), e2.feature.integrityCheck().toString())
    }

    @Test
    fun malformedRequest_isRejectedAsInvalidOperation_andResyncReturnsSceneLoad() = runBlocking<Unit> {
        val e = env()
        e.ready()
        val bad = e.send("request.place", buildJsonObject { put("operationId", op()); put("furnitureId", "bed_single_pink") })
        assertEquals("invalid_operation", bad.single().payload.getValue("reason").jsonPrimitive.content)
        assertEquals("malformed_request", bad.single().payload.getValue("detail").jsonPrimitive.content)
        assertEquals(listOf("scene.load"), e.send("request.resync", buildJsonObject { put("reason", "revision_gap") }).map { it.type })
        assertEquals(emptyList(), e.send("event.perf", buildJsonObject { put("fps", 60) }))
    }

    @Test
    fun parentId_decodesToParentPlacementId_andBlankMeansNone() {
        val withParent = AsaHomeHostSession.decodeChange("request.place", place("op", 3, "laptop", 1, 1, parentId = "p-desk"))
        assertEquals("p-desk", assertIs<LayoutChange.Place>(withParent).parentPlacementId)
        val blank = AsaHomeHostSession.decodeChange("request.place", place("op", 3, "laptop", 1, 1, parentId = ""))
        assertNull(assertIs<LayoutChange.Place>(blank).parentPlacementId)
        assertNull(AsaHomeHostSession.decodeChange("request.move", buildJsonObject { put("operationId", "x") }))
    }

    @Test
    fun openInventory_sendsEditModeWithStoredCounts_refreshedAfterAPlace_andShopGoesToTheApp() = runBlocking<Unit> {
        val e = env()
        e.ready()
        e.feature.furniture.grantFree(e.userId, "test", mapOf("chair_cushion_pink" to 2L))
        val open = e.send("event.ui", buildJsonObject { put("action", "OPEN_INVENTORY"); put("category", "FURNITURE") })
        val mode = open.single()
        assertEquals("edit.mode", mode.type)
        assertTrue(mode.payload.getValue("enabled").jsonPrimitive.boolean)
        val inv = mode.payload.getValue("inventory").jsonArray.single().jsonObject
        assertEquals("chair_cushion_pink", inv.getValue("furnitureId").jsonPrimitive.content)
        assertEquals(2, inv.getValue("available").jsonPrimitive.int)

        val rev = e.feature.home.state(e.userId)!!.layoutRevision
        val out = e.send("request.place", place(op(), rev, "chair_cushion_pink", 2, 2))
        assertEquals(listOf("request.result", "scene.patch", "edit.mode", "host.presence"), out.map { it.type })
        assertEquals(1, out[2].payload.getValue("inventory").jsonArray.single().jsonObject.getValue("available").jsonPrimitive.int)

        assertEquals(emptyList(), e.send("event.ui", buildJsonObject { put("action", "OPEN_SHOP") }))
        assertEquals(listOf("OPEN_SHOP"), e.uiActions)
    }

    @Test
    fun placeFurniture_opensEditModeWithPendingId() = runBlocking<Unit> {
        val e = env()
        e.ready()
        e.feature.furniture.grantFree(e.userId, "test", mapOf("chair_cushion_pink" to 1L))
        val out = e.send("event.ui", buildJsonObject { put("action", "PLACE_FURNITURE"); put("furnitureId", "chair_cushion_pink") })
        val mode = out.single()
        assertEquals("edit.mode", mode.type)
        assertTrue(mode.payload.getValue("enabled").jsonPrimitive.boolean)
        assertEquals("chair_cushion_pink", mode.payload.getValue("pendingFurnitureId").jsonPrimitive.content)
        val blank = e.send("event.ui", buildJsonObject { put("action", "PLACE_FURNITURE"); put("furnitureId", "") })
        assertEquals(emptyList(), blank)
    }

    @Test
    fun pendingFurniture_fromComposeInventory_opensThePlaceGhostAfterTheFirstLoadOnly() = runBlocking<Unit> {
        val e = env(pending = "rug_doormat")
        val first = e.ready()
        assertEquals(listOf("host.hello", "scene.load", "edit.mode"), first.map { it.type })
        assertEquals("rug_doormat", first[2].payload.getValue("pendingFurnitureId").jsonPrimitive.content)
        assertEquals(listOf("host.hello", "scene.load"), e.ready().map { it.type })
    }

    @Test
    fun asaState_isPersistedOnlyAsRoomPosFacing_andComesBackInSceneLoad() = runBlocking<Unit> {
        val e = env()
        e.ready()
        e.send(
            "event.asa_state",
            buildJsonObject {
                put("roomId", "starter_main"); put("pos", buildJsonObject { put("x", 3); put("y", 2) }); put("facing", "W")
                put("anim", "walk"); put("reachable", true)
            },
        )
        val state = assertNotNull(e.feature.home.state(e.userId))
        assertEquals(listOf<Any?>("starter_main", 3, 2, "W"), listOf(state.asaRoomId, state.asaX, state.asaY, state.asaFacing))
        val asa = e.ready()[1].payload.getValue("asa").jsonObject
        assertEquals(JsonPrimitive("W"), asa["facing"])
        assertEquals(3, asa.getValue("pos").jsonObject.getValue("x").jsonPrimitive.int)
    }

    @Test
    fun applyStyle_allowsUnlockedStyles_andRefusesLockedOnes() = runBlocking<Unit> {
        val e = env()
        val first = e.ready()
        val revision = first.single { it.type == "scene.load" }.payload.getValue("revision").jsonPrimitive.long
        assertEquals(ApplyStyleResult.Applied, e.feature.applyStyle(e.userId, "starter_room", "starter_main", "wall_plain_cream"))
        assertEquals(ApplyStyleResult.StyleLocked, e.feature.applyStyle(e.userId, "starter_room", "starter_main", "wall_brick_peach"))
        assertEquals(ApplyStyleResult.HouseNotOwned, e.feature.applyStyle(e.userId, "dream_villa", "villa_living", "wall_plain_cream"))
        val load = e.ready()[1]
        val room = load.payload.getValue("rooms").jsonArray.single().jsonObject
        assertEquals("wall_plain_cream", room.getValue("wallStyleId").jsonPrimitive.content)
        assertEquals("floor_wood_cream", room.getValue("floorStyleId").jsonPrimitive.content)
        assertTrue(load.payload.getValue("revision").jsonPrimitive.long > revision, "style apply bumps layout revision")
        assertEquals("Phòng chính", room.getValue("name").jsonPrimitive.content)
        val styles = load.payload.getValue("styles").jsonArray.map { it.jsonObject }
        assertTrue(styles.any { it.getValue("id").jsonPrimitive.content == "wall_plain_cream" && it.getValue("applied").jsonPrimitive.boolean })
        assertTrue(styles.any { it.getValue("id").jsonPrimitive.content == "wall_brick_peach" && !it.getValue("unlocked").jsonPrimitive.boolean })
    }

    @Test
    fun switchRoom_andApplyStyle_viaEventUi_reloadTheOpenScene() = runBlocking<Unit> {
        val e = env()
        e.ready()
        // Starter has one room: unknown room is refused, no scene.load.
        assertEquals(emptyList(), e.send("event.ui", buildJsonObject { put("action", "SWITCH_ROOM"); put("roomId", "studio_main") }))
        assertEquals("starter_main", e.feature.home.state(e.userId)!!.activeRoomId)

        // Unlocked default style can be applied while the room is "open" (scene.load comes back).
        val out = e.send("event.ui", buildJsonObject { put("action", "APPLY_STYLE"); put("styleId", "floor_wood_cream") })
        assertEquals(listOf("scene.load"), out.map { it.type })
        val room = out.single().payload.getValue("rooms").jsonArray.single().jsonObject
        assertEquals("floor_wood_cream", room.getValue("floorStyleId").jsonPrimitive.content)

        // Locked style is refused (no scene.load).
        assertEquals(emptyList(), e.send("event.ui", buildJsonObject { put("action", "APPLY_STYLE"); put("styleId", "wall_brick_peach") }))
        assertEquals("wall_dots_pink", e.feature.home.appearances(e.userId, "starter_room").single().wallStyleId)

        // Multi-room house: the apartment has living + bedroom unlocked by default.
        e.db.credit(e.userId, 10_000L)
        assertIs<HomePurchaseResult.Purchased>(e.feature.buyHouse(e.userId, "modern_apartment", op()))
        assertIs<SelectHouseResult.Selected>(e.feature.selectHouse(e.userId, "modern_apartment"))
        e.feature.ensureReady()
        val load = e.send("request.resync").single()
        assertEquals("scene.load", load.type)
        val roomIds = load.payload.getValue("rooms").jsonArray.map { it.jsonObject.getValue("roomId").jsonPrimitive.content }
        assertTrue("apt_living" in roomIds && "apt_bedroom" in roomIds, roomIds.toString())
        assertEquals("apt_living", load.payload.getValue("activeRoomId").jsonPrimitive.content)
        val switched = e.send("event.ui", buildJsonObject { put("action", "SWITCH_ROOM"); put("roomId", "apt_bedroom") })
        assertEquals(listOf("scene.load"), switched.map { it.type })
        assertEquals("apt_bedroom", switched.single().payload.getValue("activeRoomId").jsonPrimitive.content)
        assertEquals("apt_bedroom", e.feature.home.state(e.userId)!!.activeRoomId)
        // Locked balcony is refused.
        assertEquals(emptyList(), e.send("event.ui", buildJsonObject { put("action", "SWITCH_ROOM"); put("roomId", "apt_balcony") }))
        assertEquals("apt_bedroom", e.feature.home.state(e.userId)!!.activeRoomId)
    }

    @Test
    fun debugGrantCoins_isIgnoredWhenNotAppDebug() = runBlocking<Unit> {
        val e = env(appDebug = { false })
        e.ready()
        val before = e.db.walletDao().balance(e.userId)
        assertEquals(emptyList(), e.send("event.ui", buildJsonObject { put("action", "DEBUG_GRANT_COINS") }))
        assertEquals(before, e.db.walletDao().balance(e.userId))
        assertEquals(emptyList(), e.feature.integrityCheck())
    }

    @Test
    fun debugGrantCoins_creditsWalletAndRefreshesSceneLoad_onlyWhenAppDebug() = runBlocking<Unit> {
        val e = env(appDebug = { true })
        val before = e.ready().single { it.type == "scene.load" }.payload.getValue("coins").jsonPrimitive.long
        val out = e.send("event.ui", buildJsonObject { put("action", "DEBUG_GRANT_COINS") })
        assertEquals(listOf("scene.load"), out.map { it.type })
        assertEquals(before + AsaHomePrices.DEBUG_GRANT, out.single().payload.getValue("coins").jsonPrimitive.long)
        val out2 = e.send("event.ui", buildJsonObject { put("action", "DEBUG_GRANT_COINS") })
        assertEquals(before + 2 * AsaHomePrices.DEBUG_GRANT, out2.single().payload.getValue("coins").jsonPrimitive.long)
        val grants = e.db.walletDao().history(e.userId).filter { it.sourceType == AsaHomePrices.DEBUG_SOURCE }
        assertEquals(2, grants.size)
        assertTrue(grants.all { it.type == AsaHomePrices.DEBUG_TYPE && it.amountSigned == AsaHomePrices.DEBUG_GRANT })
        assertEquals(emptyList(), e.feature.integrityCheck(), "I7 ignores ASAHOME_DEBUG grants")
    }

    @Test
    fun inRoomShop_isIncludedInSceneLoadAndBuyGoesThroughWallet() = runBlocking<Unit> {
        val e = env()
        val load = e.ready().single { it.type == "scene.load" }.payload
        val shop = load.getValue("shop").jsonArray.map { it.jsonObject }
        assertTrue(shop.isNotEmpty(), "scene.load includes the in-room shop catalog")
        val plant = shop.single { it.getValue("furnitureId").jsonPrimitive.content == "plant_small_a" }
        assertEquals("Chậu cây nhỏ", plant.getValue("name").jsonPrimitive.content)
        assertEquals("PLANT", plant.getValue("category").jsonPrimitive.content)
        assertEquals(AsaHomePrices.furniture("plant_small_a"), plant.getValue("price").jsonPrimitive.long)
        assertTrue(plant.getValue("unlocked").jsonPrimitive.boolean)
        assertTrue(plant.getValue("canBuy").jsonPrimitive.boolean)
        val before = load.getValue("coins").jsonPrimitive.long
        assertTrue(before >= plant.getValue("price").jsonPrimitive.long)

        val op = op()
        val out = e.send(
            "event.ui",
            buildJsonObject {
                put("action", "BUY_FURNITURE")
                put("furnitureId", "plant_small_a")
                put("quantity", 1)
                put("operationId", op)
            },
        )
        assertEquals(listOf("shop.result", "scene.load", "edit.mode"), out.map { it.type })
        val result = out[0].payload
        assertTrue(result.getValue("accepted").jsonPrimitive.boolean)
        assertEquals("plant_small_a", result.getValue("furnitureId").jsonPrimitive.content)
        assertEquals(op, result.getValue("operationId").jsonPrimitive.content)
        val coins = out[1].payload.getValue("coins").jsonPrimitive.long
        assertEquals(before - AsaHomePrices.furniture("plant_small_a"), coins)
        assertEquals(coins, result.getValue("coins").jsonPrimitive.long)
        val plantAfter = out[1].payload.getValue("shop").jsonArray.map { it.jsonObject }
            .single { it.getValue("furnitureId").jsonPrimitive.content == "plant_small_a" }
        assertEquals(1L, plantAfter.getValue("owned").jsonPrimitive.long)
        assertEquals(1L, plantAfter.getValue("stored").jsonPrimitive.long)
        val edit = out[2].payload
        assertTrue(edit.getValue("enabled").jsonPrimitive.boolean)
        assertEquals("plant_small_a", edit.getValue("pendingFurnitureId").jsonPrimitive.content)
        val inv = edit.getValue("inventory").jsonArray.map { it.jsonObject }
        assertTrue(inv.any { it.getValue("furnitureId").jsonPrimitive.content == "plant_small_a" && it.getValue("available").jsonPrimitive.long >= 1L })
        assertEquals(1L, e.feature.furniture.inventory(e.userId).single { it.furnitureId == "plant_small_a" }.quantity)
        assertEquals(emptyList(), e.feature.integrityCheck())
    }

    @Test
    fun inRoomShop_buyFurniture_refusesInsufficientFundsWithoutCharging() = runBlocking<Unit> {
        val e = env()
        val before = e.ready().single { it.type == "scene.load" }.payload.getValue("coins").jsonPrimitive.long
        val expensive = e.feature.catalog.furniture.filter { it.price > before && it.enabled && it.minHouseTier == 0 && it.requiresProjectId == null }.minBy { it.price }
        val out = e.send(
            "event.ui",
            buildJsonObject {
                put("action", "BUY_FURNITURE")
                put("furnitureId", expensive.id)
                put("quantity", 1)
                put("operationId", op())
            },
        )
        assertEquals(listOf("shop.result"), out.map { it.type })
        val result = out.single().payload
        assertFalse(result.getValue("accepted").jsonPrimitive.boolean)
        assertEquals("insufficient_funds", result.getValue("reason").jsonPrimitive.content)
        assertEquals(before, result.getValue("coins").jsonPrimitive.long)
        assertEquals(before, e.db.walletDao().balance(e.userId))
        assertTrue(e.feature.furniture.inventory(e.userId).none { it.furnitureId == expensive.id && it.quantity > 0L })
    }

    @Test
    fun inRoomShop_buyFurniture_malformedRequestIsRejected() = runBlocking<Unit> {
        val e = env()
        e.ready()
        val out = e.send("event.ui", buildJsonObject { put("action", "BUY_FURNITURE"); put("furnitureId", "plant_small_a") })
        assertEquals(listOf("shop.result"), out.map { it.type })
        assertFalse(out.single().payload.getValue("accepted").jsonPrimitive.boolean)
        assertEquals("invalid_operation", out.single().payload.getValue("reason").jsonPrimitive.content)
    }

    @Test
    fun helloAndSceneLoad_includeScheduleSlotAndDeviceClockLighting() = runBlocking<Unit> {
        val (db, userId) = fixture.seededDatabase()
        val e = env(db, userId, scheduleSlot = { "NIGHT" }, clockHour = { 22 })
        val out = e.ready()
        val hello = out.single { it.type == "host.hello" }.payload
        assertEquals("NIGHT", hello.getValue("scheduleSlot").jsonPrimitive.content)
        assertEquals(22, hello.getValue("clockHour").jsonPrimitive.int)
        assertEquals("NIGHT", hello.getValue("lighting").jsonPrimitive.content)
        val load = out.single { it.type == "scene.load" }.payload
        assertEquals("NIGHT", load.getValue("scheduleSlot").jsonPrimitive.content)
        assertEquals(22, load.getValue("clockHour").jsonPrimitive.int)
        assertEquals("NIGHT", load.getValue("lighting").jsonPrimitive.content)
    }

    @Test
    fun w1_helloAndSceneLoad_carryTheSingleKotlinClock() = runBlocking<Unit> {
        val (db, userId) = fixture.seededDatabase()
        val e = env(db, userId)
        val out = e.ready()
        val snap = fixture.time.snapshot()
        val offset = snap.zone.offsetAt(snap.instant).totalSeconds / 60
        for (type in listOf("host.hello", "scene.load")) {
            val p = out.single { it.type == type }.payload
            assertEquals(snap.instant.toEpochMilliseconds(), p.getValue("nowEpochMs").jsonPrimitive.long, type)
            assertEquals(offset, p.getValue("utcOffsetMinutes").jsonPrimitive.int, type)
        }
    }

    @Test
    fun a1_sceneLoadCarriesTheBlockCountdown_onlyWhenKnown() = runBlocking<Unit> {
        val (db, userId) = fixture.seededDatabase()
        val e = env(db, userId, scheduleSlot = { "WORK" }, clockHour = { 10 }, minutesLeft = { 25 })
        val out = e.ready()
        assertEquals(25, out.single { it.type == "host.hello" }.payload.getValue("scheduleMinutesLeft").jsonPrimitive.int)
        assertEquals(25, out.single { it.type == "scene.load" }.payload.getValue("scheduleMinutesLeft").jsonPrimitive.int)
        val (db2, user2) = fixture.seededDatabase()
        val none = env(db2, user2, scheduleSlot = { "WORK" }, minutesLeft = { 0 }).ready()
        assertFalse(none.single { it.type == "scene.load" }.payload.containsKey("scheduleMinutesLeft"))
        assertEquals(25, AsaHomeAmbient.minutesFromMillis(24 * 60_000L + 1))
        assertEquals(null, AsaHomeAmbient.minutesFromMillis(0))
        assertEquals(null, AsaHomeAmbient.minutesLeft(2000))
    }

    @Test
    fun lightingFollowsDeviceClockIndependentOfScheduleSlot() {
        assertEquals("DAWN", AsaHomeAmbient.lighting(5))
        assertEquals("DAY", AsaHomeAmbient.lighting(12))
        assertEquals("DUSK", AsaHomeAmbient.lighting(18))
        assertEquals("NIGHT", AsaHomeAmbient.lighting(22))
        assertEquals("NIGHT", AsaHomeAmbient.lighting(3))
    }
}
