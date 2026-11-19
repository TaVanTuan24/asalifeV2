package io.github.tavantuan24.asalife.data.local

import io.github.tavantuan24.asalife.data.repository.seededDatabase
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], manifest = Config.NONE)
class SeedGiftTest {
    private val fixture = FileDatabaseFixture()

    @After
    fun tearDown() = fixture.close()

    @Test
    fun xanhsmUniform_isOwnedWithoutBuying_andNotGivenTwice() = runBlocking {
        val (database, userId) = fixture.seededDatabase()
        assertEquals(1L, database.inventoryDao().quantity(userId, "outfit_xanhsm"))
        assertTrue(database.walletDao().history(userId).none { it.sourceId == "outfit_xanhsm" }, "a gift spends no xu")
        // Every app start runs the seed again; the gift stays a single item.
        repeat(3) { fixture.repository(database).initialize() }
        assertEquals(1L, database.inventoryDao().quantity(userId, "outfit_xanhsm"))
        assertEquals(setOf("outfit_xanhsm"), ShopSeeds.gifted)
    }
}
