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
import io.github.tavantuan24.asalife.domain.model.ShopSeeds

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
        val enabled = items.filter { it.enabled }
        assertEquals(ShopSeeds.all.filter { it.enabled }.map { it.id }.sorted(), enabled.map { it.id })
        ShopSeeds.all.forEach { seed ->
            val row = items.first { it.id == seed.id }
            assertEquals(seed.enabled, row.enabled)
            assertEquals(seed.price, row.price)
            assertEquals(seed.assetKey, row.assetKey)
            assertEquals(seed.name, row.name)
            assertEquals(seed.roomSlot?.name, row.roomSlot)
        }
        assertTrue(items.filter { it.id in io.github.tavantuan24.asalife.data.local.LegacyCatalog.ids }.all { !it.enabled })
        assertEquals("Asa Kiểm", database.profileDao().findProfile()?.displayName)
        assertEquals(80L, database.walletDao().balance(SchemaDatabaseFixture.V2_PROFILE))
        assertEquals(null, database.companionDao().find(SchemaDatabaseFixture.V2_PROFILE)?.equippedDecorationId)
        assertEquals(null, database.inventoryDao().quantity(SchemaDatabaseFixture.V2_PROFILE, "food_cookie"))
        assertEquals("DARK", database.settingsDao().find(SchemaDatabaseFixture.V2_PROFILE)?.themeChoice)
        assertEquals("CLAIMED", database.questDao().findAttemptByKey(SchemaDatabaseFixture.V2_PROFILE, "wake", "2026-11-03", 1)?.status)
        val walletCount = database.walletDao().count()
        database.close()
        val reopened = fixture.open()
        fixture.repository(reopened).initialize()
        assertEquals(ShopSeeds.all.count { it.enabled }, reopened.shopDao().enabledItemCount())
        assertEquals(walletCount, reopened.walletDao().count())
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
        assertEquals(4, database.questDao().definitionCount())
        assertEquals(ShopSeeds.all.count { it.enabled }, database.shopDao().enabledItemCount())
        // Only the gifted uniform, once, however many initializers raced.
        assertEquals(ShopSeeds.gifted.size, database.inventoryDao().countForUser(profiles.first().id))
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
        database.exec("UPDATE shop_items SET enabled = 0 WHERE id = 'outfit_pajama'")
        val beforeWallet = database.walletDao().count()
        try {
            fixture.repository(database).initialize()
            fail("enable should abort")
        } catch (expected: Exception) {
            val detail = generateSequence(expected as Throwable?) { it.cause }.joinToString(" | ") { it.message.orEmpty() }
            assertTrue(detail.contains("enable blocked"), detail)
        }
        assertEquals(ShopSeeds.all.count { it.enabled } - 1, database.shopDao().enabledItemCount())
        assertEquals(beforeWallet, database.walletDao().count())
        database.exec("DROP TRIGGER abort_enable")
        fixture.repository(database).initialize()
        assertEquals(ShopSeeds.all.count { it.enabled }, database.shopDao().enabledItemCount())
        assertEquals(beforeWallet, database.walletDao().count())
        assertEquals(null, database.companionDao().find(SchemaDatabaseFixture.V2_PROFILE)?.equippedOutfitId)
    }
}
