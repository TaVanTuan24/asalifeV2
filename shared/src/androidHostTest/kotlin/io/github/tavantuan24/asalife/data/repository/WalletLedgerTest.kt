package io.github.tavantuan24.asalife.data.repository

import io.github.tavantuan24.asalife.data.local.FileDatabaseFixture
import io.github.tavantuan24.asalife.data.local.SeedData
import io.github.tavantuan24.asalife.data.local.entity.WalletTransactionEntity
import io.github.tavantuan24.asalife.domain.model.CompleteQuestResult
import io.github.tavantuan24.asalife.domain.model.EquipResult
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.test.fail
import kotlin.uuid.ExperimentalUuidApi
import kotlin.uuid.Uuid
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], manifest = Config.NONE)
class WalletLedgerTest {
    private val fixture = FileDatabaseFixture()

    @After
    fun tearDown() {
        fixture.close()
    }

    @Test
    fun balanceAndHistory_areCommittedSumIncludingEmptyLedger() = runBlocking {
        val database = fixture.open()
        assertEquals(0L, database.walletDao().balance("nobody"))
        assertEquals(0L, fixture.wallet(database).observeBalance("nobody").first())
        assertTrue(fixture.wallet(database).observeHistory("nobody").first().isEmpty())
        val profile = fixture.repository(database).initialize()
        database.walletDao().insert(signed(profile.id, -10L, "test:debit", profile.createdAt + 1))
        database.walletDao().insert(signed(profile.id, 7L, "test:credit", profile.createdAt + 2))
        assertEquals(47L, database.walletDao().balance(profile.id))
        val history = fixture.wallet(database).observeHistory(profile.id).first()
        assertEquals(listOf(50L, -10L, 7L), history.map { it.amountSigned })
        assertEquals(listOf("GIFT", "ADJUST", "ADJUST"), history.map { it.type })
        assertEquals(listOf(SeedData.GIFT_SOURCE_TYPE, "TEST", "TEST"), history.map { it.sourceType })
        assertTrue(history.all { it.userId == profile.id })
    }

    @OptIn(ExperimentalUuidApi::class)
    @Test
    fun balanceFlow_emitsCommittedRewardsAndDebitsAndSurvivesReopen() = runBlocking {
        val (database, userId) = fixture.seededDatabase()
        val wallet = fixture.wallet(database)
        assertEquals(50L, wallet.observeBalance(userId).first())
        val claim = fixture.claim(database, userId, "wake")
        assertTrue(claim is CompleteQuestResult.Awarded)
        assertEquals(80L, wallet.observeBalance(userId).first())
        database.exec(
            """
            CREATE TRIGGER abort_inventory BEFORE INSERT ON inventory_entries
            BEGIN
                SELECT RAISE(ABORT, 'inventory blocked');
            END
            """.trimIndent(),
        )
        try {
            fixture.shop(database).purchase(userId, "accessory_beret", Uuid.random().toString())
            fail("inventory insert should abort")
        } catch (expected: Exception) {
            val detail = generateSequence(expected as Throwable?) { it.cause }.joinToString(" | ") { it.message.orEmpty() }
            assertTrue(detail.contains("inventory blocked"), detail)
        }
        assertEquals(80L, wallet.observeBalance(userId).first())
        // Nothing bought: the only item is the gifted uniform.
        assertEquals(io.github.tavantuan24.asalife.domain.model.ShopSeeds.gifted.size, database.inventoryDao().countForUser(userId))
        assertTrue(database.walletDao().history(userId).none { it.type == "PURCHASE" })
        database.exec("DROP TRIGGER abort_inventory")
        val operation = Uuid.random().toString()
        val purchased = fixture.shop(database).purchase(userId, "accessory_beret", operation)
        assertTrue(purchased is io.github.tavantuan24.asalife.domain.model.PurchaseResult.Purchased)
        assertEquals(0L, wallet.observeBalance(userId).first())
        assertEquals(EquipResult.Equipped, fixture.companion(database).equip(userId, "accessory_beret"))
        assertEquals(0L, wallet.observeBalance(userId).first())
        val historyIds = database.walletDao().history(userId).map { it.id }
        database.close()
        val reopened = fixture.open()
        assertEquals(0L, fixture.wallet(reopened).observeBalance(userId).first())
        assertEquals(historyIds, reopened.walletDao().history(userId).map { it.id })
    }

    @OptIn(ExperimentalUuidApi::class)
    private fun signed(userId: String, amount: Long, key: String, createdAt: Long) = WalletTransactionEntity(
        id = Uuid.random().toString(),
        userId = userId,
        type = "ADJUST",
        amountSigned = amount,
        sourceType = "TEST",
        sourceId = key,
        createdAt = createdAt,
        idempotencyKey = key,
    )
}
