package io.github.tavantuan24.asalife.data.repository

import androidx.room.execSQL
import androidx.room.useWriterConnection
import io.github.tavantuan24.asalife.data.local.FileDatabaseFixture
import io.github.tavantuan24.asalife.domain.model.FieldEdit
import io.github.tavantuan24.asalife.domain.model.Gender
import io.github.tavantuan24.asalife.domain.model.NameEdit
import io.github.tavantuan24.asalife.domain.model.ProfileDraft
import io.github.tavantuan24.asalife.domain.model.ProfileFieldError
import io.github.tavantuan24.asalife.domain.model.ProfileNames
import io.github.tavantuan24.asalife.domain.model.ProfilePatch
import io.github.tavantuan24.asalife.domain.model.ProfileSaveResult
import io.github.tavantuan24.asalife.domain.model.settingsFormPatch
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue
import kotlin.test.fail
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], manifest = Config.NONE)
class ProfilePatchStoreTest {
    private val fixture = FileDatabaseFixture()

    @After
    fun tearDown() = fixture.close()

    @Test
    fun occupationEdit_doesNotConfirmFallback_andAffordanceOrTypedNameDoes() = runBlocking {
        val database = fixture.open()
        val profiles = fixture.repository(database)
        val seeded = profiles.initialize()
        assertEquals(false, database.profileDao().findProfile()?.nameProvided)
        val occupationOnly = profiles.saveProfile(
            ProfileDraft(
                displayName = ProfileNames.FALLBACK,
                gender = Gender.FEMALE,
                ageText = "21",
                occupation = "sinh viên",
            ),
            finishOnboarding = false,
        )
        assertEquals(true, assertIs<ProfileSaveResult.Saved>(occupationOnly).incomplete)
        assertEquals(ProfileNames.FALLBACK, database.profileDao().findProfile()?.displayName)
        assertEquals(false, database.profileDao().findProfile()?.nameProvided)
        assertEquals(true, database.settingsDao().find(seeded.id)?.profileIncomplete)
        val current = database.profileDao().findProfile()!!.toDomain()
        val afforded = profiles.saveProfilePatch(
            settingsFormPatch(
                current,
                ProfileDraft(
                    displayName = ProfileNames.FALLBACK,
                    gender = Gender.FEMALE,
                    ageText = "21",
                    occupation = "sinh viên",
                ),
                confirmFallback = true,
            ),
            finishOnboarding = false,
        )
        assertEquals(false, assertIs<ProfileSaveResult.Saved>(afforded).incomplete)
        assertEquals(true, database.profileDao().findProfile()?.nameProvided)
        val renamed = profiles.saveProfile(
            ProfileDraft(displayName = "Lan", gender = Gender.FEMALE, ageText = "21", occupation = "bác sĩ"),
            finishOnboarding = false,
        )
        assertEquals(false, assertIs<ProfileSaveResult.Saved>(renamed).incomplete)
        assertEquals("Lan", database.profileDao().findProfile()?.displayName)
        assertEquals(true, database.profileDao().findProfile()?.nameProvided)
        val blank = profiles.saveProfile(ProfileDraft(displayName = "  ", occupation = "khác"), finishOnboarding = false)
        assertTrue(ProfileFieldError.NAME_BLANK in assertIs<ProfileSaveResult.Rejected>(blank).errors)
        assertEquals("Lan", database.profileDao().findProfile()?.displayName)
        assertEquals("bác sĩ", database.profileDao().findProfile()?.occupation)
        assertEquals(true, database.profileDao().findProfile()?.nameProvided)
    }

    @Test
    fun explicitBan_staysProvided_whenAnotherFieldChanges() = runBlocking {
        val database = fixture.open()
        val profiles = fixture.repository(database)
        profiles.initialize()
        val saved = profiles.saveProfilePatch(
            ProfilePatch(
                name = NameEdit.Confirm(ProfileNames.FALLBACK),
                gender = FieldEdit.Set(Gender.MALE),
                ageText = FieldEdit.Set("30"),
                occupation = FieldEdit.Set("kỹ sư"),
            ),
            finishOnboarding = true,
        )
        assertEquals(false, assertIs<ProfileSaveResult.Saved>(saved).incomplete)
        val again = profiles.saveProfilePatch(
            ProfilePatch(name = NameEdit.Omit, occupation = FieldEdit.Set("giáo viên")),
            finishOnboarding = false,
        )
        assertEquals(false, assertIs<ProfileSaveResult.Saved>(again).incomplete)
        val stored = database.profileDao().findProfile()
        assertEquals(ProfileNames.FALLBACK, stored?.displayName)
        assertEquals(true, stored?.nameProvided)
        assertEquals("giáo viên", stored?.occupation)
    }

    @Test
    fun rejectedAge_andFailedUpdate_leaveNameFlagsAndWalletUntouched() = runBlocking {
        val database = fixture.open()
        val profiles = fixture.repository(database)
        val seeded = profiles.initialize()
        val beforeCoins = database.walletDao().balance(seeded.id)
        val rejected = profiles.saveProfile(
            ProfileDraft(displayName = "Lan", ageText = "12", gender = Gender.FEMALE, occupation = "sinh viên"),
            finishOnboarding = true,
        )
        assertTrue(ProfileFieldError.AGE_INVALID in assertIs<ProfileSaveResult.Rejected>(rejected).errors)
        assertEquals(ProfileNames.FALLBACK, database.profileDao().findProfile()?.displayName)
        assertEquals(false, database.profileDao().findProfile()?.nameProvided)
        assertEquals(false, database.settingsDao().find(seeded.id)?.onboardingComplete)
        assertEquals(beforeCoins, database.walletDao().balance(seeded.id))
        database.useWriterConnection { connection ->
            connection.execSQL(
                """
                CREATE TRIGGER abort_profile BEFORE UPDATE ON user_profiles
                BEGIN
                    SELECT RAISE(ABORT, 'profile update blocked');
                END
                """.trimIndent(),
            )
        }
        try {
            profiles.saveProfilePatch(
                ProfilePatch(name = NameEdit.Confirm("Lan"), occupation = FieldEdit.Set("sinh viên")),
                finishOnboarding = true,
            )
            fail("profile update should abort")
        } catch (expected: Exception) {
            val detail = generateSequence(expected as Throwable?) { it.cause }.joinToString(" | ") { it.message.orEmpty() }
            assertTrue(detail.contains("profile update blocked"), detail)
            assertTrue(!detail.contains("Lan"))
        }
        assertEquals(ProfileNames.FALLBACK, database.profileDao().findProfile()?.displayName)
        assertEquals(false, database.profileDao().findProfile()?.nameProvided)
        assertEquals(false, database.settingsDao().find(seeded.id)?.onboardingComplete)
        assertEquals(false, database.settingsDao().find(seeded.id)?.profileIncomplete)
        assertEquals(beforeCoins, database.walletDao().balance(seeded.id))
    }

    @Test
    fun skipOnboarding_usesRealCompleteness() = runBlocking {
        val database = fixture.open()
        val profiles = fixture.repository(database)
        val seeded = profiles.initialize()
        profiles.skipOnboarding()
        assertEquals(true, database.settingsDao().find(seeded.id)?.onboardingComplete)
        assertEquals(true, database.settingsDao().find(seeded.id)?.profileIncomplete)
        profiles.saveProfile(
            ProfileDraft(
                displayName = "Lan",
                gender = Gender.FEMALE,
                ageText = "21",
                occupation = "sinh viên",
                workSchedule = "ca sáng",
            ),
            finishOnboarding = false,
        )
        database.settingsDao().setOnboardingComplete(seeded.id, false)
        profiles.skipOnboarding()
        assertEquals(true, database.settingsDao().find(seeded.id)?.onboardingComplete)
        assertEquals(false, database.settingsDao().find(seeded.id)?.profileIncomplete)
        assertEquals("Lan", database.profileDao().findProfile()?.displayName)
        assertEquals(true, database.profileDao().findProfile()?.nameProvided)
        assertEquals("ca sáng", database.profileDao().findProfile()?.workSchedule)
    }
}
