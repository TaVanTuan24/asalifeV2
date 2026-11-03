package io.github.tavantuan24.asalife.data.local

import androidx.room.useWriterConnection
import androidx.room.execSQL
import androidx.room.PooledConnection
import io.github.tavantuan24.asalife.data.local.entity.WalletTransactionEntity
import java.io.File
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue
import kotlin.test.fail
import kotlin.uuid.ExperimentalUuidApi
import kotlin.uuid.Uuid
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], manifest = Config.NONE)
class SeedPersistenceTest {
    private val fixture = FileDatabaseFixture()

    @After
    fun tearDown() {
        fixture.close()
    }

    @Test
    fun freshDatabase_seedsProfileAndFiftyCoinGift() = runBlocking {
        val database = fixture.open()
        val profile = fixture.repository(database).initialize()
        val uuid = Regex("^[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}$")
        assertTrue(uuid.matches(profile.id))
        assertEquals(SeedData.DISPLAY_NAME, profile.displayName)
        assertEquals(SeedData.PREFERRED_MODE, profile.preferredMode)
        assertEquals(fixture.epochMillis, profile.createdAt)
        assertEquals(1, database.profileDao().profileCount())
        assertEquals(1, database.walletDao().count())
        val gift = database.walletDao().findByIdempotencyKey(SeedData.giftKey(profile.id))
        assertNotNull(gift)
        assertTrue(uuid.matches(gift.id))
        assertEquals(profile.id, gift.userId)
        assertEquals(SeedData.GIFT_TYPE, gift.type)
        assertEquals(SeedData.GIFT_AMOUNT, gift.amountSigned)
        assertEquals(SeedData.GIFT_SOURCE_TYPE, gift.sourceType)
        assertEquals(SeedData.GIFT_SOURCE_ID, gift.sourceId)
        assertEquals(fixture.epochMillis, gift.createdAt)
        assertEquals(null, gift.questId)
        assertEquals(null, gift.localDate)
        assertEquals(null, gift.attempt)
        assertEquals(null, gift.zoneAtAward)
        assertEquals(50L, database.walletDao().balance(profile.id))
    }

    @Test
    fun initializingTenTimes_keepsGiftIdTimestampAndBalance() = runBlocking {
        val database = fixture.open()
        val repository = fixture.repository(database)
        val first = repository.initialize()
        val gift = database.walletDao().findByIdempotencyKey(SeedData.giftKey(first.id))
        assertNotNull(gift)
        repeat(9) {
            val again = repository.initialize()
            assertEquals(first.id, again.id)
            assertEquals(first.createdAt, again.createdAt)
        }
        val sameGift = database.walletDao().findByIdempotencyKey(SeedData.giftKey(first.id))
        assertNotNull(sameGift)
        assertEquals(gift.id, sameGift.id)
        assertEquals(gift.createdAt, sameGift.createdAt)
        assertEquals(1, database.profileDao().profileCount())
        assertEquals(1, database.walletDao().count())
        assertEquals(50L, database.walletDao().balance(first.id))
    }

    @Test
    fun closeAndReopen_preservesProfileGiftAndDerivedBalance() = runBlocking {
        val firstDatabase = fixture.open()
        val created = fixture.repository(firstDatabase).initialize()
        val gift = firstDatabase.walletDao().findByIdempotencyKey(SeedData.giftKey(created.id))
        assertNotNull(gift)
        firstDatabase.useWriterConnection { connection ->
            connection.execSQL("UPDATE user_profiles SET displayName = 'Asa Kiểm'")
        }
        firstDatabase.close()
        fixture.epochMillis = 1_800_000_000_000L
        val reopened = fixture.open()
        val again = fixture.repository(reopened).initialize()
        assertEquals(created.id, again.id)
        assertEquals("Asa Kiểm", again.displayName)
        assertEquals(created.createdAt, again.createdAt)
        val sameGift = reopened.walletDao().findByIdempotencyKey(SeedData.giftKey(created.id))
        assertNotNull(sameGift)
        assertEquals(gift.id, sameGift.id)
        assertEquals(gift.createdAt, sameGift.createdAt)
        assertEquals(listOf(gift.id), reopened.walletDao().history(created.id).map { it.id })
        assertEquals(50L, reopened.walletDao().balance(created.id))
        assertEquals(50L, fixture.repository(reopened).observeHome().first()?.coinBalance)
    }

    @Test
    fun concurrentInitializers_createOneProfileAndOneGift() = runBlocking {
        val database = fixture.open()
        val seed = SeedData(database, fixture.time)
        val profiles = (1..10).map {
            async(Dispatchers.IO) { seed.initialize() }
        }.awaitAll()
        assertEquals(1, profiles.map { it.id }.toSet().size)
        assertEquals(1, database.profileDao().profileCount())
        assertEquals(1, database.walletDao().count())
        assertEquals(50L, database.walletDao().balance(profiles.first().id))
    }

    @Test
    fun giftInsertFailure_rollsBackProfileAndRetrySeedsOnce() = runBlocking {
        val database = fixture.open()
        database.useWriterConnection { connection ->
            connection.execSQL(
                """
                CREATE TRIGGER abort_gift BEFORE INSERT ON wallet_transactions
                BEGIN
                    SELECT RAISE(ABORT, 'gift blocked');
                END
                """.trimIndent(),
            )
        }
        val seed = SeedData(database, fixture.time)
        try {
            seed.initialize()
            fail("gift insert should abort")
        } catch (expected: Exception) {
            val detail = generateSequence(expected as Throwable?) { it.cause }.joinToString(" | ") { it.message.orEmpty() }
            assertTrue(detail.contains("gift blocked"), "expected gift abort, got $detail")
        }
        assertEquals(0, database.profileDao().profileCount())
        assertEquals(0, database.walletDao().count())
        database.useWriterConnection { connection ->
            connection.execSQL("DROP TRIGGER abort_gift")
        }
        val profile = seed.initialize()
        seed.initialize()
        assertEquals(1, database.profileDao().profileCount())
        assertEquals(1, database.walletDao().count())
        assertEquals(50L, database.walletDao().balance(profile.id))
    }

    @Test
    fun ledger_rejectsDuplicateGiftKeyAndUnknownUser() = runBlocking {
        val database = fixture.open()
        val profile = fixture.repository(database).initialize()
        val gift = database.walletDao().findByIdempotencyKey(SeedData.giftKey(profile.id))
        assertNotNull(gift)
        val before = database.walletDao().history(profile.id)
        assertSuspendFails {
            database.walletDao().insert(gift.copy(id = newId()))
        }
        assertSuspendFails {
            database.walletDao().insert(
                gift.copy(
                    id = newId(),
                    userId = "missing-user",
                    idempotencyKey = "other-key",
                ),
            )
        }
        assertEquals(before, database.walletDao().history(profile.id))
        assertEquals(50L, database.walletDao().balance(profile.id))
    }

    @Test
    fun homeBalance_isSumOfPersistedHistory() = runBlocking {
        val database = fixture.open()
        val repository = fixture.repository(database)
        val profile = repository.initialize()
        database.walletDao().insert(extra(profile.id, -10L, "test:debit").copy(createdAt = profile.createdAt + 1))
        database.walletDao().insert(extra(profile.id, 7L, "test:credit").copy(createdAt = profile.createdAt + 2))
        assertEquals(47L, database.walletDao().balance(profile.id))
        val history = database.walletDao().history(profile.id)
        assertEquals(listOf(50L, -10L, 7L), history.map { it.amountSigned })
        assertEquals(listOf(SeedData.GIFT_TYPE, "ADJUST", "ADJUST"), history.map { it.type })
        val snapshot = repository.observeHome().first()
        assertNotNull(snapshot)
        assertEquals(47L, snapshot.coinBalance)
        assertEquals(profile.id, snapshot.profile.id)
    }

    @Test
    fun schemaV1_containsTwoTablesAndNoBalanceColumn() {
        val file = File(fixture.directory, "v1-only.db")
        SchemaDatabaseFixture.createV1(file)
        assertEquals(1L, SchemaDatabaseFixture.queryLong(file, "PRAGMA user_version"))
        val tables = SchemaDatabaseFixture.queryTexts(
            file,
            "SELECT name FROM sqlite_master WHERE type = 'table' AND name NOT LIKE 'sqlite_%' AND name != 'room_master_table'",
        ).toSet()
        assertEquals(setOf("user_profiles", "wallet_transactions"), tables)
        val columns = SchemaDatabaseFixture.queryTexts(file, "SELECT name FROM pragma_table_info('wallet_transactions')")
        assertTrue("amountSigned" in columns)
        assertTrue("balance" !in columns)
        assertTrue("questId" in columns)
        val profileColumns = SchemaDatabaseFixture.queryTexts(file, "SELECT name FROM pragma_table_info('user_profiles')")
        assertEquals(listOf("id", "displayName", "preferredMode", "createdAt"), profileColumns)
        val indexes = SchemaDatabaseFixture.queryTexts(file, "SELECT name FROM pragma_index_list('wallet_transactions')")
        assertTrue(indexes.contains("index_wallet_transactions_idempotencyKey"))
        assertTrue(indexes.contains("index_wallet_transactions_userId_createdAt"))
        val foreignTable = SchemaDatabaseFixture.queryTexts(
            file,
            """SELECT "table" FROM pragma_foreign_key_list('wallet_transactions')""",
        )
        assertEquals(listOf("user_profiles"), foreignTable)
        val identity = SchemaDatabaseFixture.queryTexts(file, "SELECT identity_hash FROM room_master_table").single()
        val schema = File("schemas/io.github.tavantuan24.asalife.data.local.AsaLifeDatabase/1.json")
        assertTrue(schema.isFile)
        val schemaText = schema.readText()
        assertTrue(schemaText.contains("identityHash"))
        assertTrue(schemaText.contains(identity))
        assertTrue(schemaText.contains("user_profiles"))
        assertTrue(schemaText.contains("wallet_transactions"))
        assertEquals(SchemaDatabaseFixture.DISPLAY_NAME, SchemaDatabaseFixture.queryTexts(file, "SELECT displayName FROM user_profiles").single())
        assertEquals(listOf("50"), SchemaDatabaseFixture.queryTexts(file, "SELECT amountSigned FROM wallet_transactions"))
    }

    private suspend fun assertSuspendFails(block: suspend () -> Unit) {
        try {
            block()
            fail("expected database constraint failure")
        } catch (expected: Exception) {
            if (expected is kotlin.coroutines.cancellation.CancellationException) throw expected
        }
    }

    @OptIn(ExperimentalUuidApi::class)
    private fun newId(): String = Uuid.random().toString()

    @OptIn(ExperimentalUuidApi::class)
    private fun extra(userId: String, amount: Long, key: String) = WalletTransactionEntity(
        id = Uuid.random().toString(),
        userId = userId,
        type = "ADJUST",
        amountSigned = amount,
        sourceType = "TEST",
        sourceId = key,
        createdAt = 2_000L,
        idempotencyKey = key,
    )
}

private suspend fun PooledConnection.longOf(sql: String): Long =
    usePrepared(sql) { statement ->
        check(statement.step())
        statement.getLong(0)
    }

private suspend fun PooledConnection.textsOf(sql: String): List<String> =
    usePrepared(sql) { statement ->
        val values = mutableListOf<String>()
        while (statement.step()) {
            values += statement.getText(0)
        }
        values
    }
