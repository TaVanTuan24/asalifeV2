package io.github.tavantuan24.asalife.feature.onboarding

import io.github.tavantuan24.asalife.domain.model.FieldEdit
import io.github.tavantuan24.asalife.domain.model.Gender
import io.github.tavantuan24.asalife.domain.model.NameEdit
import io.github.tavantuan24.asalife.domain.model.ProfileFieldError
import io.github.tavantuan24.asalife.domain.model.ProfileNames
import io.github.tavantuan24.asalife.domain.model.UserProfile
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

class OnboardingWizardStateTest {
    @Test
    fun emptyAndInvalidAnswers_stayOnTheStep() {
        var session = OnboardingWizard.initial(WizardEntry.FIRST_RUN, seed())
        assertEquals(WizardStep.NAME, session.startStep)
        assertEquals(4, session.step.count)
        val blank = OnboardingWizard.next(session)
        assertEquals(ProfileFieldError.NAME_BLANK, blank.error)
        assertEquals(WizardStep.NAME, blank.step)
        session = OnboardingWizard.edit(session, text = "Nguyễn".repeat(10))
        assertEquals(ProfileFieldError.NAME_TOO_LONG, OnboardingWizard.next(session).error)
        session = OnboardingWizard.edit(session, text = "Lan")
        session = OnboardingWizard.next(session)
        assertEquals(WizardStep.GENDER, session.step)
        assertEquals(ProfileFieldError.GENDER_REQUIRED, OnboardingWizard.next(session).error)
        session = OnboardingWizard.edit(session, gender = Gender.FEMALE)
        session = OnboardingWizard.next(session)
        session = OnboardingWizard.edit(session, text = "12")
        assertEquals(ProfileFieldError.AGE_INVALID, OnboardingWizard.next(session).error)
        assertEquals(WizardStep.AGE, session.step)
        session = OnboardingWizard.edit(session, text = "21")
        session = OnboardingWizard.next(session)
        assertEquals(WizardStep.OCCUPATION, session.step)
        assertEquals(ProfileFieldError.OCCUPATION_BLANK, OnboardingWizard.next(session).error)
        session = OnboardingWizard.edit(session, text = "x".repeat(81))
        assertEquals(ProfileFieldError.OCCUPATION_TOO_LONG, OnboardingWizard.next(session).error)
        val patch = OnboardingWizard.patch(session)
        assertIs<NameEdit.Confirm>(patch.name)
        assertTrue(patch.usesNoClear())
        assertIs<FieldEdit.Keep>(patch.workSchedule)
    }

    @Test
    fun typedBan_isConfirm_andABlankNameIsNotAFallback() {
        val fresh = OnboardingWizard.initial(WizardEntry.FIRST_RUN, seed())
        assertEquals("", fresh.steps.getValue(WizardStep.NAME).text)
        assertEquals(ProfileFieldError.NAME_BLANK, OnboardingWizard.next(fresh).error)
        val typed = OnboardingWizard.edit(fresh, text = "Bạn")
        val confirmed = assertIs<NameEdit.Confirm>(OnboardingWizard.patch(OnboardingWizard.next(typed)).name)
        assertEquals("Bạn", confirmed.text)
        assertEquals("Nguyễn", OnboardingWizard.edit(fresh, text = "Nguyễn").steps.getValue(WizardStep.NAME).text)
    }

    @Test
    fun confirmedName_isKeptWhenTheProfileIsAlreadyComplete() {
        val profile = seed(displayName = "Lan", nameProvided = true, gender = Gender.FEMALE, ageYears = 21, occupation = "sinh viên")
        val session = OnboardingWizard.initial(WizardEntry.COMPLETE_PROFILE, profile)
        assertEquals(WizardStep.NAME, session.startStep)
        assertEquals("Lan", session.steps.getValue(WizardStep.NAME).text)
        val cleared = OnboardingWizard.next(OnboardingWizard.edit(session, text = ""))
        assertEquals(ProfileFieldError.NAME_BLANK, cleared.error)
        assertEquals(WizardStep.NAME, cleared.step)
        val same = OnboardingWizard.next(session)
        assertEquals("Lan", assertIs<NameEdit.Confirm>(OnboardingWizard.patch(same).name).text)
    }

    @Test
    fun legacyGap_startsAtTheFirstMissingAnswer_andKeepsTheOthers() {
        val profile = seed(displayName = "Lan", nameProvided = true, gender = Gender.FEMALE, occupation = "sinh viên")
        val session = OnboardingWizard.initial(WizardEntry.FIRST_RUN, profile)
        assertEquals(WizardStep.AGE, session.startStep)
        assertEquals(3, session.step.number)
        assertEquals("Lan", session.steps.getValue(WizardStep.NAME).text)
        val typed = OnboardingWizard.edit(session, text = "21")
        val age = assertIs<FieldEdit.Set<String>>(OnboardingWizard.patch(typed).ageText)
        assertEquals("21", age.value)
        assertIs<NameEdit.Omit>(OnboardingWizard.patch(typed).name)
        val invalid = OnboardingWizard.edit(session, text = "135")
        assertEquals(ProfileFieldError.AGE_INVALID, OnboardingWizard.next(invalid).error)
        assertIs<FieldEdit.Keep>(OnboardingWizard.patch(invalid).ageText)
        assertEquals(WizardBackResult.CLOSE_APP, OnboardingWizard.back(typed))
    }

    @Test
    fun systemBack_beforeTheStartStep_keepsWalkingUntilName_thenCloses() {
        val profile = seed(displayName = "Lan", nameProvided = true, gender = Gender.FEMALE, occupation = "sinh viên")
        val start = OnboardingWizard.initial(WizardEntry.COMPLETE_PROFILE, profile)
        assertEquals(WizardBackResult.CLOSE_APP, OnboardingWizard.back(start))
        val gender = OnboardingWizard.previous(start)
        assertEquals(WizardStep.GENDER, gender.step)
        assertEquals(WizardBackResult.PREVIOUS, OnboardingWizard.back(gender))
        val name = OnboardingWizard.previous(gender)
        assertEquals(WizardStep.NAME, name.step)
        assertEquals(WizardBackResult.CLOSE_APP, OnboardingWizard.back(name))
        val renamed = OnboardingWizard.edit(name, text = "Minh")
        assertEquals("Minh", assertIs<NameEdit.Confirm>(OnboardingWizard.patch(renamed).name).text)
        assertEquals(WizardBackResult.CLOSE_APP, OnboardingWizard.back(renamed))
    }

    @Test
    fun firstRunBack_closesOnlyOnTheOpeningStep() {
        var session = OnboardingWizard.initial(WizardEntry.FIRST_RUN, seed())
        assertEquals(WizardBackResult.CLOSE_APP, OnboardingWizard.back(session))
        session = OnboardingWizard.next(OnboardingWizard.edit(session, text = "Lan"))
        assertEquals(WizardStep.GENDER, session.step)
        assertEquals(WizardBackResult.PREVIOUS, OnboardingWizard.back(session))
        assertEquals(WizardStep.NAME, OnboardingWizard.previous(session).step)
    }

    @Test
    fun rapidNext_cannotLeaveAStepBlank() {
        var session = OnboardingWizard.initial(WizardEntry.FIRST_RUN, seed())
        repeat(4) { session = OnboardingWizard.next(session) }
        assertEquals(WizardStep.NAME, session.step)
        assertEquals(ProfileFieldError.NAME_BLANK, session.error)
    }

    @Test
    fun reducedMotion_doesNotSlide_andTheDefaultLasts250ms() {
        assertEquals(250, WizardMotion.durationMillis(reducedMotion = false))
        assertEquals(0, WizardMotion.durationMillis(reducedMotion = true))
        assertEquals(1, WizardMotion.enterSlideSign(forward = true, reducedMotion = false))
        assertEquals(-1, WizardMotion.enterSlideSign(forward = false, reducedMotion = false))
        assertEquals(0, WizardMotion.enterSlideSign(forward = true, reducedMotion = true))
        assertEquals(0, WizardMotion.enterSlideSign(forward = false, reducedMotion = true))
    }

    @Test
    fun answeredGender_isSet_andAPrefilledValueIsKept() {
        val profile = seed(gender = Gender.FEMALE, nameProvided = true, displayName = "Lan", ageYears = 21, occupation = "sinh viên")
        val session = OnboardingWizard.initial(WizardEntry.FIRST_RUN, profile).copy(step = WizardStep.GENDER)
        assertIs<FieldEdit.Keep>(OnboardingWizard.patch(session).gender)
        val selected = OnboardingWizard.edit(session, gender = Gender.MALE)
        assertEquals(Gender.MALE, assertIs<FieldEdit.Set<Gender>>(OnboardingWizard.patch(selected).gender).value)
        assertTrue(OnboardingWizard.patch(selected).usesNoClear())
        assertNull(OnboardingWizard.next(selected).error)
    }

    private fun io.github.tavantuan24.asalife.domain.model.ProfilePatch.usesNoClear(): Boolean =
        gender !is FieldEdit.Clear &&
            ageText !is FieldEdit.Clear &&
            occupation !is FieldEdit.Clear &&
            workSchedule !is FieldEdit.Clear

    private fun seed(
        displayName: String = ProfileNames.FALLBACK,
        nameProvided: Boolean = false,
        gender: Gender? = null,
        ageYears: Int? = null,
        occupation: String? = null,
    ) = UserProfile(
        id = "user",
        displayName = displayName,
        preferredMode = "UNSET",
        createdAt = 1L,
        gender = gender,
        ageYears = ageYears,
        occupation = occupation,
        nameProvided = nameProvided,
    )
}
