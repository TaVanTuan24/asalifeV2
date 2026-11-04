package io.github.tavantuan24.asalife.data.local

import io.github.tavantuan24.asalife.data.repository.exec
import io.github.tavantuan24.asalife.data.repository.seededDatabase
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], manifest = Config.NONE)
class DecorationSlotDaoTest {
    private val fixture = FileDatabaseFixture()

    @After
    fun tearDown() = fixture.close()

    @Test
    fun upsert_replacesSameSlot_andObserveForIgnoresOtherUsers() = runBlocking {
        val (database, userId) = fixture.seededDatabase()
        val other = "other-user"
        database.exec("INSERT INTO user_profiles (id, displayName, preferredMode, createdAt) VALUES ('$other', 'Khác', 'UNSET', 1)")
        database.decorationSlotDao().upsert(userId, "LAMP", "decor_desk_lamp", 10L)
        database.decorationSlotDao().upsert(userId, "VASE", "decor_vase", 11L)
        database.decorationSlotDao().upsert(userId, "LAMP", "decor_pillow", 12L)
        database.decorationSlotDao().upsert(other, "TEDDY", "decor_teddy", 13L)
        val mine = database.decorationSlotDao().observeFor(userId).first()
        assertEquals(setOf("LAMP" to "decor_pillow", "VASE" to "decor_vase"), mine.map { it.slot to it.itemId }.toSet())
        assertEquals(1, database.decorationSlotDao().clearSlot(userId, "VASE"))
        assertTrue(database.decorationSlotDao().slotsFor(userId).none { it.slot == "VASE" })
        assertEquals(1, database.decorationSlotDao().countFor(other))
    }
}
