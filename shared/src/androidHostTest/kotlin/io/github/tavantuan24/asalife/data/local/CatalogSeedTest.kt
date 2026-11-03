package io.github.tavantuan24.asalife.data.local

import io.github.tavantuan24.asalife.data.local.entity.ShopItemEntity
import io.github.tavantuan24.asalife.data.repository.exec
import java.io.File
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.test.fail
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], manifest = Config.NONE)
class CatalogSeedTest {
    private val fixture = FileDatabaseFixture()

    @After
    fun tearDown() = fixture.close()

    @Test
    fun oldV2Catalog_isEnabledIdempotentlyWithoutResettingUserState() = runBlocking {
        SchemaDatabaseFixture.createPopulatedV2(fixture.databaseFile)
        val database = fixture.open()
        fixture.repository(database).initialize()
        fixture.repository(database).initialize()
        val items = database.shopDao().allItems().sortedBy { it.id }
        assertEquals(ShopSeeds.all.map { it.id }.sorted(), items.map { it.id })
        assertTrue(items.all { it.enabled })
        ShopSeeds.all.forEach { seed ->
            val row = items.first { it.id == seed.id }
            assertEquals(seed.price, row.price)
            assertEquals(seed.assetKey, row.assetKey)
            assertEquals(seed.name, row.name)
        }
        assertEquals("Asa Kiểm", database.profileDao().findProfile()?.displayName)
        assertEquals(0L, database.walletDao().balance(SchemaDatabaseFixture.V2_PROFILE))
        assertEquals("decor_plant", database.companionDao().find(SchemaDatabaseFixture.V2_PROFILE)?.equippedDecorationId)
        assertEquals(2L, database.inventoryDao().quantity(SchemaDatabaseFixture.V2_PROFILE, "food_cookie"))
        assertEquals("DARK", database.settingsDao().find(SchemaDatabaseFixture.V2_PROFILE)?.themeChoice)
        database.close()
        val reopened = fixture.open()
        fixture.repository(reopened).initialize()
        assertEquals(10, reopened.shopDao().enabledItemCount())
        assertEquals(3, reopened.walletDao().count())
    }

    @Test
    fun tenConcurrentInitializers_keepExactlyTenItemsAndOneGift() = runBlocking {
        val database = fixture.open()
        val seed = SeedData(database, fixture.time)
        val profiles = (1..10).map { async(Dispatchers.IO) { seed.initialize() } }.awaitAll()
        assertEquals(1, profiles.map { it.id }.toSet().size)
        assertEquals(1, database.profileDao().profileCount())
        assertEquals(1, database.walletDao().count())
        assertEquals(1, database.settingsDao().count())
        assertEquals(1, database.companionDao().count())
        assertEquals(3, database.questDao().definitionCount())
        assertEquals(10, database.shopDao().enabledItemCount())
        assertEquals(0, database.inventoryDao().countForUser(profiles.first().id))
        assertEquals(50L, database.walletDao().balance(profiles.first().id))
    }

    @Test
    fun catalogEnableFailure_rollsBackAndRetryPreservesLedger() = runBlocking {
        SchemaDatabaseFixture.createPopulatedV2(fixture.databaseFile)
        val database = fixture.open()
        database.exec(
            """
            CREATE TRIGGER abort_enable BEFORE UPDATE ON shop_items
            WHEN NEW.enabled = 1 AND OLD.enabled = 0
            BEGIN
                SELECT RAISE(ABORT, 'enable blocked');
            END
            """.trimIndent(),
        )
        try {
            fixture.repository(database).initialize()
            fail("enable should abort")
        } catch (expected: Exception) {
            val detail = generateSequence(expected as Throwable?) { it.cause }.joinToString(" | ") { it.message.orEmpty() }
            assertTrue(detail.contains("enable blocked"), detail)
        }
        assertEquals(2, database.shopDao().enabledItemCount())
        assertEquals(0L, database.walletDao().balance(SchemaDatabaseFixture.V2_PROFILE))
        database.exec("DROP TRIGGER abort_enable")
        fixture.repository(database).initialize()
        assertEquals(10, database.shopDao().enabledItemCount())
        assertEquals(3, database.walletDao().count())
        assertEquals("outfit_sakura", database.companionDao().find(SchemaDatabaseFixture.V2_PROFILE)?.equippedOutfitId)
    }
}
