package io.github.tavantuan24.asalife.data.repository

import io.github.tavantuan24.asalife.data.local.FileDatabaseFixture
import io.github.tavantuan24.asalife.domain.model.Gender
import io.github.tavantuan24.asalife.domain.model.ProfileDraft
import io.github.tavantuan24.asalife.domain.model.ProfileFieldError
import io.github.tavantuan24.asalife.domain.model.ProfileSaveResult
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], manifest = Config.NONE)
class ProfileOnboardingStoreTest {
    private val fixture = FileDatabaseFixture()

    @After
    fun tearDown() = fixture.close()

    @Test
    fun seedSkipAndSave_keepPrivacyAndRejectYoungAge() = runBlocking {
        val database = fixture.open()
        val profiles = fixture.repository(database)
        val seeded = profiles.initialize()
        assertEquals("Bạn", seeded.displayName)
        database.settingsDao().setChatPrivacyAccepted(seeded.id, true)
        profiles.skipOnboarding()
        val settings = database.settingsDao().find(seeded.id)
        assertEquals(true, settings?.onboardingComplete)
        assertEquals(true, settings?.profileIncomplete)
        assertEquals(true, settings?.chatPrivacyAccepted)
        assertEquals(false, settings?.nudgesEnabled)
        val rejected = profiles.saveProfile(ProfileDraft(displayName = "Lan", ageText = "12"), finishOnboarding = true)
        val errors = assertIs<ProfileSaveResult.Rejected>(rejected).errors
        assertTrue(ProfileFieldError.AGE_INVALID in errors)
        assertEquals("Bạn", database.profileDao().findProfile()?.displayName)
        val saved = profiles.saveProfile(
            ProfileDraft(
                displayName = "Lan",
                gender = Gender.FEMALE,
                ageText = "21",
                occupation = "sinh viên",
                workSchedule = "ca sáng",
            ),
            finishOnboarding = true,
        )
        assertEquals(false, assertIs<ProfileSaveResult.Saved>(saved).incomplete)
        val stored = database.profileDao().findProfile()
        assertEquals("Lan", stored?.displayName)
        assertEquals("FEMALE", stored?.gender)
        assertEquals(21, stored?.ageYears)
        assertEquals(false, database.settingsDao().find(seeded.id)?.profileIncomplete)
        assertEquals(true, database.settingsDao().chatPrivacyAccepted(seeded.id))
        profiles.saveProfile(
            ProfileDraft(displayName = "Lan", gender = Gender.FEMALE, ageText = "21", occupation = "sinh viên"),
            finishOnboarding = true,
        )
        assertEquals(true, database.settingsDao().chatPrivacyAccepted(seeded.id))
        val wiped = profiles.saveProfile(ProfileDraft(displayName = "  "), finishOnboarding = true)
        assertTrue(ProfileFieldError.NAME_BLANK in assertIs<ProfileSaveResult.Rejected>(wiped).errors)
        assertEquals("Lan", database.profileDao().findProfile()?.displayName)
    }
}
