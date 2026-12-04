package io.github.tavantuan24.asalife.data.local

import io.github.tavantuan24.asalife.data.repository.claim
import io.github.tavantuan24.asalife.data.repository.companion
import io.github.tavantuan24.asalife.data.repository.exec
import io.github.tavantuan24.asalife.data.repository.quests
import io.github.tavantuan24.asalife.data.repository.shop
import io.github.tavantuan24.asalife.domain.model.CompleteQuestResult
import io.github.tavantuan24.asalife.domain.model.PurchaseResult
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue
import kotlin.test.fail
import kotlin.uuid.ExperimentalUuidApi
import kotlin.uuid.Uuid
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
class CoreSeedTest {
    private val fixture = FileDatabaseFixture()

    @After
    fun tearDown() {
        fixture.close()
    }

    @Test
    fun v2Seed_repeatedAndConcurrent_keepsCatalogCompanionAndGiftOnce() = runBlocking {
        val database = fixture.open()
        val seed = SeedData(database, fixture.time)
        repeat(10) { seed.initialize() }
        val profiles = (1..10).map { async(Dispatchers.IO) { seed.initialize() } }.awaitAll()
        assertEquals(1, profiles.map { it.id }.toSet().size)
        assertEquals(1, database.profileDao().profileCount())
        assertEquals(1, database.walletDao().count())
        assertEquals(4, database.questDao().definitionCount())
        assertEquals(ShopSeeds.all.size, database.shopDao().itemCount())
        assertEquals(ShopSeeds.all.count { it.enabled }, database.shopDao().enabledItemCount())
        assertEquals(1, database.settingsDao().count())
        assertEquals(1, database.companionDao().count())
        val enabled = database.shopDao().allItems().filter { it.enabled }.map { it.id }.toSet()
        assertEquals(ShopSeeds.all.count { it.enabled }, enabled.size)
        assertEquals(50L, database.walletDao().balance(profiles.first().id))
    }

    @OptIn(ExperimentalUuidApi::class)
    @Test
    fun v2Seed_doesNotResetOwnedEquippedOrClaimedState() = runBlocking {
        val database = fixture.open()
        val profile = fixture.repository(database).initialize()
        val gift = database.walletDao().findByIdempotencyKey(SeedData.giftKey(profile.id))
        assertNotNull(gift)
        database.exec("UPDATE user_profiles SET displayName = 'Asa Kiểm'")
        database.exec("UPDATE app_settings SET onboardingComplete = 1, themeChoice = 'DARK', soundEnabled = 0 WHERE userId = '${profile.id}'")
        val claim = fixture.claim(database, profile.id, "wake")
        assertTrue(claim is CompleteQuestResult.Awarded)
        val operation = Uuid.random().toString()
        val purchase = fixture.shop(database).purchase(profile.id, "accessory_beret", operation)
        assertTrue(purchase is PurchaseResult.Purchased)
        val equip = fixture.companion(database).equip(profile.id, "accessory_beret")
        assertEquals(io.github.tavantuan24.asalife.domain.model.EquipResult.Equipped, equip)
        val beforeHistory = database.walletDao().history(profile.id).map { it.id }
        val beforeSettings = database.settingsDao().find(profile.id)
        val beforeCompanion = database.companionDao().find(profile.id)
        fixture.repository(database).initialize()
        val claimedDate = fixture.time.snapshot().localDate
        database.close()
        val reopened = fixture.open()
        val again = fixture.repository(reopened).initialize()
        assertEquals(profile.id, again.id)
        assertEquals("Asa Kiểm", again.displayName)
        assertEquals(profile.createdAt, again.createdAt)
        assertEquals(beforeHistory, reopened.walletDao().history(profile.id).map { it.id })
        val settings = reopened.settingsDao().find(profile.id)
        assertNotNull(settings)
        assertEquals(true, settings.onboardingComplete)
        assertEquals("DARK", settings.themeChoice)
        assertEquals(false, settings.soundEnabled)
        assertEquals(beforeSettings, settings)
        val companion = reopened.companionDao().find(profile.id)
        assertEquals(beforeCompanion?.equippedAccessoryId, companion?.equippedAccessoryId)
        assertEquals("accessory_beret", companion?.equippedAccessoryId)
        assertEquals(1L, reopened.inventoryDao().quantity(profile.id, "accessory_beret"))
        assertEquals(gift.id, reopened.walletDao().findByIdempotencyKey(SeedData.giftKey(profile.id))?.id)
        val replay = fixture.quests(reopened).complete(
            profile.id,
            "wake",
            claimedDate,
            reopened.questDao().findAttemptByKey(profile.id, "wake", claimedDate.toString(), 1)!!.id,
        )
        assertTrue(replay is CompleteQuestResult.AlreadyClaimed)
    }

    @Test
    fun v2Seed_failureRollsBackOnlyNewDataAndRetries() = runBlocking {
        SchemaDatabaseFixture.createV1(fixture.databaseFile)
        val migrated = fixture.open()
        migrated.profileDao().profileCount()
        migrated.exec(
            """
            CREATE TRIGGER abort_companion BEFORE INSERT ON companion_states
            BEGIN
                SELECT RAISE(ABORT, 'companion blocked');
            END
            """.trimIndent(),
        )
        try {
            fixture.repository(migrated).initialize()
            fail("companion seed should abort")
        } catch (expected: Exception) {
            val detail = generateSequence(expected as Throwable?) { it.cause }.joinToString(" | ") { it.message.orEmpty() }
            assertTrue(detail.contains("companion blocked"), detail)
        }
        assertEquals(SchemaDatabaseFixture.PROFILE_ID, migrated.profileDao().findProfile()?.id)
        assertEquals(1, migrated.walletDao().count())
        assertEquals(50L, migrated.walletDao().balance(SchemaDatabaseFixture.PROFILE_ID))
        // Room 12 to 13 grandfathered a settings row for this existing profile before seed ran.
        assertEquals(1, migrated.settingsDao().count())
        assertEquals(true, migrated.settingsDao().onboardingComplete(SchemaDatabaseFixture.PROFILE_ID))
        assertEquals(0, migrated.companionDao().count())
        assertEquals(0, migrated.questDao().definitionCount())
        assertEquals(ShopSeeds.all.size, migrated.shopDao().itemCount())
        migrated.exec("DROP TRIGGER abort_companion")
        val profile = fixture.repository(migrated).initialize()
        fixture.repository(migrated).initialize()
        assertEquals(SchemaDatabaseFixture.PROFILE_ID, profile.id)
        assertEquals(1, migrated.settingsDao().count())
        assertEquals(1, migrated.companionDao().count())
        assertEquals(4, migrated.questDao().definitionCount())
        assertEquals(ShopSeeds.all.size, migrated.shopDao().itemCount())
        assertEquals(1, migrated.walletDao().count())
    }
}
