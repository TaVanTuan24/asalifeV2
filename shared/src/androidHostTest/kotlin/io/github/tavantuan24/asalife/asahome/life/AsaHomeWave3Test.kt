package io.github.tavantuan24.asalife.asahome.life

import io.github.tavantuan24.asalife.asahome.AsaHomeFeature
import io.github.tavantuan24.asalife.data.local.FileDatabaseFixture
import io.github.tavantuan24.asalife.data.repository.RoomWalletRepository
import io.github.tavantuan24.asalife.data.repository.seededDatabase
import io.github.tavantuan24.asalife.domain.overlay.BubbleRoutes
import java.io.File
import java.nio.file.Files
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.boolean
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Wave 3 (home review t282): photo export path check + bridge, visit invites policy, widget glance. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], manifest = Config.NONE)
class AsaHomeWave3Test {
    private val fixture = FileDatabaseFixture()
    private val hour = 3_600_000L

    @After
    fun tearDown() = fixture.close()

    @Test
    fun photoPath_onlyTheEnginesOwnPhotos() {
        val root = Files.createTempDirectory("w3root").toFile()
        val photos = File(root, "files/photos").apply { mkdirs() }
        val ok = File(photos, "asahome_20261126_140000_1.png").apply { writeBytes(ByteArray(64)) }
        val roots = listOf(root)
        assertNotNull(AsaHomePhotoPath.check(ok.path, roots))
        val outside = Files.createTempDirectory("w3out").toFile()
        val evil = File(outside, "photos/asahome_x.png").apply { parentFile.mkdirs(); writeBytes(ByteArray(8)) }
        assertNull(AsaHomePhotoPath.check(evil.path, roots))
        assertNull(AsaHomePhotoPath.check(File(photos, "../../../" + outside.name + "/photos/asahome_x.png").path, roots))
        val wrongName = File(photos, "secret.png").apply { writeBytes(ByteArray(8)) }
        assertNull(AsaHomePhotoPath.check(wrongName.path, roots))
        val wrongDir = File(root, "files/ami/asahome_1.png").apply { parentFile.mkdirs(); writeBytes(ByteArray(8)) }
        assertNull(AsaHomePhotoPath.check(wrongDir.path, roots))
        val empty = File(photos, "asahome_empty.png").apply { writeBytes(ByteArray(0)) }
        assertNull(AsaHomePhotoPath.check(empty.path, roots))
        assertNull(AsaHomePhotoPath.check(File(photos, "asahome_none.png").path, roots))
        assertNull(AsaHomePhotoPath.check("", roots))
        root.deleteRecursively(); outside.deleteRecursively()
    }

    @Test
    fun invites_policy_optIn_quietHours_cap_gap_noAfterVisit() {
        val base = AsaHomeInvites.Facts(enabled = true, permission = true, localHour = 15, sentToday = 0, lastSentMs = 0, nowMs = 100 * hour, visitedToday = false)
        assertEquals(AsaHomeInvites.Decision.SEND, AsaHomeInvites.decide(base))
        assertEquals(AsaHomeInvites.Decision.OFF, AsaHomeInvites.decide(base.copy(enabled = false)))
        assertEquals(AsaHomeInvites.Decision.NO_PERMISSION, AsaHomeInvites.decide(base.copy(permission = false)))
        for (h in listOf(22, 23, 0, 3, 7)) assertEquals(AsaHomeInvites.Decision.QUIET, AsaHomeInvites.decide(base.copy(localHour = h)), "hour $h")
        assertEquals(AsaHomeInvites.Decision.SEND, AsaHomeInvites.decide(base.copy(localHour = 8)))
        assertEquals(AsaHomeInvites.Decision.VISITED, AsaHomeInvites.decide(base.copy(visitedToday = true)))
        assertEquals(AsaHomeInvites.Decision.DAILY_CAP, AsaHomeInvites.decide(base.copy(sentToday = 2)))
        assertEquals(AsaHomeInvites.Decision.TOO_SOON, AsaHomeInvites.decide(base.copy(sentToday = 1, lastSentMs = 100 * hour - 4 * hour)))
        assertEquals(AsaHomeInvites.Decision.SEND, AsaHomeInvites.decide(base.copy(sentToday = 1, lastSentMs = 100 * hour - 5 * hour)))
        val guilt = listOf("quên", "bỏ rơi", "buồn vì bạn", "mất chuỗi", "—", "–")
        AsaHomeInvites.COPY_VI.forEach { (t, b) -> guilt.forEach { g -> assertFalse(g in t || g in b, "no guilt copy: $t / $b") } }
        assertTrue(AsaHomeInvites.copyFor(20_000, 0) != AsaHomeInvites.copyFor(20_000, 1))
        // the cat line only when a cat is really there
        val noCat = (0L until 60L).flatMap { d -> (0..1).map { AsaHomeInvites.copyFor(d, it) } }
        assertTrue(noCat.none { "mèo" in it.first || "mèo" in it.second }, "no cat invite without a cat")
        assertEquals(AsaHomeInvites.CAT_COPY, AsaHomeInvites.copyFor(3, 0, catVisiting = true))
        assertTrue(BubbleRoutes.ASAHOME in BubbleRoutes.ALLOWED && BubbleRoutes.parse("AsaHome") == BubbleRoutes.ASAHOME)
    }

    @Test
    fun bridge_photoAndInvites_andWidgetGlance() = runBlocking<Unit> {
        val (db, userId) = fixture.seededDatabase()
        fixture.epochMillis = 1_795_996_800_000L + 8 * hour
        val feature = AsaHomeFeature.room(db, fixture.time, RoomWalletRepository(db), starterFurniture = false, lifeStore = InMemoryAsaHomeLifeStore()) { userId }
        feature.ensureReady()
        val exports = mutableListOf<Pair<String, String>>()
        var invites: Boolean? = null
        var refreshed = 0
        val session = feature.hostSession(
            photoExport = { a, p -> exports += a to p; if (a == "PHOTO_SAVE") null else "io" },
            onInvites = { invites = it },
            onLifeChanged = { refreshed++ },
        )
        val g0 = feature.glance()!!
        assertFalse(g0.visitedToday)
        assertFalse(g0.invites)
        assertEquals(3, g0.tasksTotal)
        session.onEngineMessage("engine.ready", "e1", JsonObject(emptyMap()))
        assertTrue(refreshed >= 1, "entering refreshes the widget")
        assertTrue(feature.glance()!!.visitedToday)
        // Review round F: entering no longer completes a task; noticing a trace / Asa's note does.
        assertEquals(0, feature.glance()!!.tasksDone)
        session.onEngineMessage("event.ui", "e1b", buildJsonObject { put("action", "LIFE_EVENT"); put("event", "notice") })
        assertTrue(feature.glance()!!.tasksDone >= 1, "notice counts on the widget")

        val save = session.onEngineMessage("event.ui", "e2", buildJsonObject { put("action", "PHOTO_SAVE"); put("path", "/data/x/files/photos/asahome_1.png") })
        assertTrue(save.single { it.type == "photo.result" }.payload["ok"]!!.jsonPrimitive.boolean)
        val share = session.onEngineMessage("event.ui", "e3", buildJsonObject { put("action", "PHOTO_SHARE"); put("path", "/data/x/files/photos/asahome_1.png") })
        assertFalse(share.single().payload["ok"]!!.jsonPrimitive.boolean)
        assertEquals("io", share.single().payload["reason"]!!.jsonPrimitive.content)
        val noPath = session.onEngineMessage("event.ui", "e4", buildJsonObject { put("action", "PHOTO_SAVE") })
        assertEquals("path", noPath.single().payload["reason"]!!.jsonPrimitive.content)
        assertEquals(2, exports.size, "a missing path never reaches the exporter")

        val inv = session.onEngineMessage("event.ui", "e5", buildJsonObject { put("action", "INVITES_SET"); put("on", true) })
        assertEquals(true, invites)
        assertTrue(inv.first { it.type == "life.update" }.payload["life"]!!.jsonObject["flags"]!!.jsonObject["invites"]!!.jsonPrimitive.boolean)
        assertTrue(feature.glance()!!.invites)
        session.onEngineMessage("event.ui", "e6", buildJsonObject { put("action", "INVITES_SET"); put("on", false) })
        assertEquals(false, invites)
        assertFalse(feature.glance()!!.invites)
    }
}
