package io.github.tavantuan24.asalife.asahome.life

import io.github.tavantuan24.asalife.asahome.AsaHomeFeature
import io.github.tavantuan24.asalife.data.local.FileDatabaseFixture
import io.github.tavantuan24.asalife.data.repository.RoomWalletRepository
import io.github.tavantuan24.asalife.data.repository.seededDatabase
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlinx.coroutines.runBlocking
import kotlinx.datetime.LocalDate
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.boolean
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Round J preview data (r10), built by the real Kotlin life at HEAD: the days before Tết 2027
 * (Jan 29 - Feb 5: a fruit on the mâm ngũ quả each day, the mai vase placed, guests walking in by
 * stay id, plays in the room, a care a day moving Asa's monthly project) and mùng 1 morning (Feb 6),
 * when the lì xì opens. Written to ASAHOME_DUMP_LIFE_R10 when set, for tests/capture_r10.gd.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], manifest = Config.NONE)
class AsaHomeRoundJPreviewTest {
    private val fixture = FileDatabaseFixture()
    private val hour = 3_600_000L
    private val day = 24 * hour

    @After
    fun tearDown() = fixture.close()

    private fun ui(action: String, op: String, vararg f: Pair<String, String>) =
        JsonObject(mapOf("action" to JsonPrimitive(action), "op" to JsonPrimitive(op)) + f.associate { it.first to JsonPrimitive(it.second) })

    @Test
    fun previewLifeR10_realSnapshot_dump() = runBlocking<Unit> {
        val first = LocalDate(2027, 1, 29)
        fun at(d: Int, h: Int) = (first.toEpochDays().toLong() + d) * day + h * hour
        fixture.epochMillis = at(0, 9)
        val (db, uid) = fixture.seededDatabase()
        val feature = AsaHomeFeature.room(db, fixture.time, RoomWalletRepository(db), starterFurniture = true, lifeStore = InMemoryAsaHomeLifeStore()) { uid }
        feature.ensureReady()
        val kinds = listOf("cat", "rabbit", "bird", "puppy", "hamster", "squirrel")
        for (d in 0 until 8) {
            val date = LocalDate.fromEpochDays(first.toEpochDays() + d)
            fixture.epochMillis = at(d, 9)
            val s = feature.hostSession()
            s.onEngineMessage("engine.ready", "r$d", JsonObject(mapOf("engine" to JsonPrimitive("godot"))))
            s.onEngineMessage("event.ui", "t$d", ui("LOCAL_SET", "op-r10-t$d", "section" to "tet", "key" to "tray", "value" to ""))
            if (d == 2) s.onEngineMessage("event.ui", "v$d", ui("LOCAL_SET", "op-r10-v$d", "section" to "tet", "key" to "vase", "value" to "5,2"))
            if (d == 0) for ((i, t) in listOf("cat" to "Mướp", "puppy" to "Mochi", "squirrel" to "Hạt Dẻ").withIndex())
                s.onEngineMessage("event.ui", "n$i", ui("LOCAL_SET", "op-r10-n$i", "section" to "guest_names", "key" to t.first, "value" to t.second))
            for ((i, k) in kinds.filterIndexed { i, _ -> (i + d) % 2 == 0 }.withIndex()) {
                fixture.epochMillis = at(d, 10 + i * 2)
                s.onEngineMessage("event.ui", "g$d$i", ui("LOCAL_SET", "op-r10-g$d-$k", "section" to "guests", "key" to k, "value" to "$date|$k-$d"))
                s.onEngineMessage("event.ui", "p$d$i", ui("LOCAL_SET", "op-r10-p$d-$k", "section" to "guestPlay", "key" to k, "value" to if (i == 0) "great" else "good"))
            }
            fixture.epochMillis = at(d, 17)
            s.onEngineMessage("event.ui", "c$d", ui("CARE", "op-r10-c$d", "kind" to listOf("tea", "read", "cook", "sit")[d % 4], "quality" to "perfect"))
            s.onEngineMessage("event.ui", "st$d", ui("STORY_READ", "op-r10-st$d"))
        }
        // mùng 1 morning: the snapshot the previews use (the lì xì is open)
        fixture.epochMillis = at(8, 9)
        val out = feature.hostSession().onEngineMessage("engine.ready", "rz", JsonObject(mapOf("engine" to JsonPrimitive("godot"))))
        val life = (out.firstOrNull { it.type == "scene.load" } ?: out.first { it.type == "scene.life" }).payload["life"]!!.jsonObject
        val tet = life["tet"]!!.jsonObject
        assertEquals(0, tet["offset"]!!.jsonPrimitive.int, "mùng 1")
        assertTrue(tet["fruits"]!!.jsonPrimitive.int >= 5 && tet["lixiOpen"]!!.jsonPrimitive.boolean, "the tray is full and the lì xì waits: $tet")
        assertEquals("5,2", tet["vase"]!!.jsonPrimitive.content)
        val pj = life["project"]!!.jsonObject
        assertTrue(pj["points"]!!.jsonPrimitive.int >= 1, "the monthly project moved: $pj")
        System.getenv("ASAHOME_DUMP_LIFE_R10")?.takeIf { it.isNotBlank() }?.let { path -> java.io.File(path).writeText(life.toString()) }
    }
}
