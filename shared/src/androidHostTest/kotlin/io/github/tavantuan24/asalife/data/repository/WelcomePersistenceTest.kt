package io.github.tavantuan24.asalife.data.repository

import androidx.room.execSQL
import androidx.room.useWriterConnection
import io.github.tavantuan24.asalife.data.local.FileDatabaseFixture
import io.github.tavantuan24.asalife.domain.model.FieldEdit
import io.github.tavantuan24.asalife.domain.model.Gender
import io.github.tavantuan24.asalife.domain.model.NameEdit
import io.github.tavantuan24.asalife.domain.model.ProfileDraft
import io.github.tavantuan24.asalife.domain.model.ProfileFieldError
import io.github.tavantuan24.asalife.domain.model.ProfilePatch
import io.github.tavantuan24.asalife.domain.model.ProfileSaveResult
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], manifest = Config.NONE)
class WelcomePersistenceTest {
    private val fixture = FileDatabaseFixture()

    @After
    fun tearDown() = fixture.close()

    @Test
    fun unnamedCompletionAndReopen_keepFallbackUnprovidedAndOneGift() = runBlocking {
        val database = fixture.open()
        val profiles = fixture.repository(database)
        val seeded = profiles.initialize()
        val gift = database.walletDao().findByIdempotencyKey("gift:" + seeded.id + ":new-user-v1")!!
        profiles.skipOnboarding()
        database.close()
        val reopened = fixture.open()
        val stored = reopened.profileDao().findProfile()
        assertEquals("Bạn", stored?.displayName)
        assertEquals(false, stored?.nameProvided)
        assertEquals(null, stored?.gender)
        assertEquals(null, stored?.ageYears)
        assertEquals(null, stored?.occupation)
        assertEquals(true, reopened.settingsDao().onboardingComplete(seeded.id))
        val again = reopened.walletDao().findByIdempotencyKey(gift.idempotencyKey)!!
        assertEquals(gift.id, again.id)
        assertEquals(gift.createdAt, again.createdAt)
        assertEquals(50L, again.amountSigned)
        assertEquals(1, reopened.walletDao().history(seeded.id).count { it.type == "GIFT" })
        reopened.close()
    }

    @Test
    fun namedCompletionAndReopen_saveOnlyConfirmedNameAndWelcomeFlag() = runBlocking {
        val database = fixture.open()
        val profiles = fixture.repository(database)
        val seeded = profiles.initialize()
        val saved = profiles.saveProfilePatch(
            ProfilePatch(name = NameEdit.Confirm("  Nguyễn  ")),
            finishOnboarding = true,
        )
        assertEquals(true, assertIs<ProfileSaveResult.Saved>(saved).incomplete)
        database.close()
        val reopened = fixture.open()
        val stored = reopened.profileDao().findProfile()
        assertEquals("Nguyễn", stored?.displayName)
        assertEquals(true, stored?.nameProvided)
        assertEquals(null, stored?.gender)
        assertEquals(null, stored?.ageYears)
        assertEquals(null, stored?.occupation)
        assertEquals(true, reopened.settingsDao().onboardingComplete(seeded.id))
        assertEquals(50L, reopened.walletDao().balance(seeded.id))
        reopened.close()
    }

    @Test
    fun repeatAndConcurrentCompletion_doNotChangeLedgerOrOtherProductRows() = runBlocking {
        val database = fixture.open()
        val profiles = fixture.repository(database)
        val seeded = profiles.initialize()
        val before = database.walletDao().balance(seeded.id)
        val giftId = database.walletDao().findByIdempotencyKey("gift:" + seeded.id + ":new-user-v1")!!.id
        profiles.skipOnboarding()
        profiles.skipOnboarding()
        profiles.saveProfilePatch(ProfilePatch(name = NameEdit.Confirm("Lan")), true)
        profiles.saveProfilePatch(ProfilePatch(name = NameEdit.Confirm("Lan")), true)
        coroutineScope {
            (1..6).map {
                async { profiles.skipOnboarding() }
            }.awaitAll()
        }
        assertEquals(before, database.walletDao().balance(seeded.id))
        assertEquals(giftId, database.walletDao().findByIdempotencyKey("gift:" + seeded.id + ":new-user-v1")!!.id)
        assertEquals(1, database.useWriterConnection { it.longOf("SELECT COUNT(*) FROM wallet_transactions WHERE type = 'GIFT'") }.toInt())
        assertEquals("Lan", database.profileDao().findProfile()?.displayName)
        database.close()
    }

    @Test
    fun failedNamedWrite_rollsBackProfileAndCompletionFlag() = runBlocking {
        val database = fixture.open()
        val profiles = fixture.repository(database)
        val seeded = profiles.initialize()
        database.useWriterConnection { connection ->
            connection.execSQL(
                """
                CREATE TRIGGER wp2_abort_named BEFORE UPDATE OF onboardingComplete ON app_settings
                BEGIN
                    SELECT RAISE(ABORT, 'wp2 test failure');
                END
                """.trimIndent(),
            )
        }
        val failed = runCatching {
            profiles.saveProfilePatch(ProfilePatch(name = NameEdit.Confirm("Lan")), finishOnboarding = true)
        }
        assertTrue(failed.isFailure)
        assertEquals("Bạn", database.profileDao().findProfile()?.displayName)
        assertEquals(false, database.profileDao().findProfile()?.nameProvided)
        assertEquals(false, database.settingsDao().onboardingComplete(seeded.id))
        database.useWriterConnection { it.execSQL("DROP TRIGGER wp2_abort_named") }
        val saved = profiles.saveProfilePatch(ProfilePatch(name = NameEdit.Confirm("Lan")), true)
        assertIs<ProfileSaveResult.Saved>(saved)
        assertEquals("Lan", database.profileDao().findProfile()?.displayName)
        assertEquals(true, database.profileDao().findProfile()?.nameProvided)
        assertEquals(true, database.settingsDao().onboardingComplete(seeded.id))
        assertEquals(50L, database.walletDao().balance(seeded.id))
        database.close()
    }

    @Test
    fun failedSkipWrite_doesNotClaimCompletion() = runBlocking {
        val database = fixture.open()
        val profiles = fixture.repository(database)
        val seeded = profiles.initialize()
        database.useWriterConnection { connection ->
            connection.execSQL(
                """
                CREATE TRIGGER wp2_abort_skip BEFORE UPDATE OF onboardingComplete ON app_settings
                BEGIN
                    SELECT RAISE(ABORT, 'wp2 test failure');
                END
                """.trimIndent(),
            )
        }
        assertTrue(runCatching { profiles.skipOnboarding() }.isFailure)
        assertEquals(false, database.settingsDao().onboardingComplete(seeded.id))
        assertEquals(false, database.profileDao().findProfile()?.nameProvided)
        database.useWriterConnection { it.execSQL("DROP TRIGGER wp2_abort_skip") }
        profiles.skipOnboarding()
        assertEquals(true, database.settingsDao().onboardingComplete(seeded.id))
        assertEquals(false, database.profileDao().findProfile()?.nameProvided)
        database.close()
    }

    @Test
    fun optionalProfilePatch_retainsPrivacyAndValidatesOnlySuppliedFields() = runBlocking {
        val database = fixture.open()
        val profiles = fixture.repository(database)
        val seeded = profiles.initialize()
        database.settingsDao().setInstallId(seeded.id, "install-keep")
        database.settingsDao().setChatPrivacyAccepted(seeded.id, true)
        database.settingsDao().setNudgesEnabled(seeded.id, false)
        val rejected = profiles.saveProfilePatch(
            ProfilePatch(ageText = FieldEdit.Set("12"), occupation = FieldEdit.Set("sinh viên")),
            finishOnboarding = false,
        )
        assertTrue(ProfileFieldError.AGE_INVALID in assertIs<ProfileSaveResult.Rejected>(rejected).errors)
        assertEquals(null, database.profileDao().findProfile()?.ageYears)
        val saved = profiles.saveProfilePatch(
            ProfilePatch(
                name = NameEdit.Omit,
                gender = FieldEdit.Clear,
                ageText = FieldEdit.Clear,
                occupation = FieldEdit.Set("sinh viên"),
                workSchedule = FieldEdit.Clear,
            ),
            finishOnboarding = false,
        )
        assertEquals(true, assertIs<ProfileSaveResult.Saved>(saved).incomplete)
        val stored = database.profileDao().findProfile()
        assertEquals("Bạn", stored?.displayName)
        assertEquals(false, stored?.nameProvided)
        assertEquals(null, stored?.gender)
        assertEquals(null, stored?.ageYears)
        assertEquals("sinh viên", stored?.occupation)
        assertEquals(null, stored?.workSchedule)
        assertEquals(false, database.settingsDao().onboardingComplete(seeded.id))
        assertEquals("install-keep", database.settingsDao().installId(seeded.id))
        assertEquals(true, database.settingsDao().chatPrivacyAccepted(seeded.id))
        assertEquals(false, database.settingsDao().nudgesEnabled(seeded.id))
        database.close()
    }
}

private suspend fun androidx.room.PooledConnection.longOf(sql: String): Long =
    usePrepared(sql) { statement ->
        check(statement.step())
        statement.getLong(0)
    }
