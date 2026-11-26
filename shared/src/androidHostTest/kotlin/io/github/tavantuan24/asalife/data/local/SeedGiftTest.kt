package io.github.tavantuan24.asalife.data.local

import io.github.tavantuan24.asalife.data.repository.seededDatabase
import io.github.tavantuan24.asalife.platform.Live2DModelRegistry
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
    fun live2dOutfits_areOwnedWithoutBuying_andNotGivenTwice() = runBlocking {
        val (database, userId) = fixture.seededDatabase()
        val gifted = ShopSeeds.all.filter { it.assetKey in Live2DModelRegistry.OUTFIT_MODELS }.map { it.id }.toSet() -
            setOf("outfit_pajama", "outfit_office")
        assertEquals(gifted, ShopSeeds.gifted)
        assertEquals(8, gifted.size)
        gifted.forEach { assertEquals(1L, database.inventoryDao().quantity(userId, it), it) }
        assertTrue(database.walletDao().history(userId).none { it.sourceId in gifted }, "a gift spends no xu")
        // Every app start runs the seed again; the gift stays a single item.
        repeat(3) { fixture.repository(database).initialize() }
        gifted.forEach { assertEquals(1L, database.inventoryDao().quantity(userId, it), it) }
    }
}
