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
    fun everyStepCanBeSkipped_andInvalidTextResetsToTheSavedValue() {
        var session = OnboardingWizard.initial(WizardEntry.FIRST_RUN, seed())
        session = OnboardingWizard.edit(session, text = "Nguyễn".repeat(10))
        assertEquals(ProfileFieldError.NAME_TOO_LONG, OnboardingWizard.next(session).error)
        assertEquals(WizardStep.NAME, OnboardingWizard.next(session).step)
        session = OnboardingWizard.skipStep(session)
        assertEquals("", session.steps.getValue(WizardStep.NAME).text)
        assertEquals(WizardCommitment.SKIPPED, session.steps.getValue(WizardStep.NAME).commitment)
        assertEquals(WizardStep.GENDER, session.step)
        session = OnboardingWizard.skipStep(session)
        session = OnboardingWizard.edit(session, text = "12")
        assertEquals(ProfileFieldError.AGE_INVALID, OnboardingWizard.next(session).error)
        session = OnboardingWizard.skipStep(session)
        assertEquals("", session.steps.getValue(WizardStep.AGE).text)
        assertEquals(WizardStep.OCCUPATION, session.step)
        session = OnboardingWizard.edit(session, text = "x".repeat(81))
        session = OnboardingWizard.skipStep(session)
        assertEquals("", session.steps.getValue(WizardStep.OCCUPATION).text)
        session = OnboardingWizard.edit(session, text = "y".repeat(121))
        session = OnboardingWizard.skipStep(session)
        assertEquals(WizardStep.SCHEDULE, session.step)
        assertEquals("", session.steps.getValue(WizardStep.SCHEDULE).text)
        val patch = OnboardingWizard.patch(session)
        assertIs<NameEdit.Omit>(patch.name)
        assertIs<FieldEdit.Keep>(patch.gender)
        assertIs<FieldEdit.Keep>(patch.ageText)
        assertIs<FieldEdit.Keep>(patch.occupation)
        assertIs<FieldEdit.Keep>(patch.workSchedule)
        assertTrue(patch.usesNoClear())
    }

    @Test
    fun emptyName_isFallbackIntent_andTypedBan_isConfirm() {
        val fresh = OnboardingWizard.initial(WizardEntry.FIRST_RUN, seed())
        assertEquals("", fresh.steps.getValue(WizardStep.NAME).text)
        val skipped = OnboardingWizard.next(fresh)
        assertEquals(WizardCommitment.SKIPPED, skipped.steps.getValue(WizardStep.NAME).commitment)
        assertIs<NameEdit.Omit>(OnboardingWizard.patch(skipped).name)
        val typed = OnboardingWizard.edit(fresh, text = "Bạn")
        val confirmed = assertIs<NameEdit.Confirm>(OnboardingWizard.patch(typed).name)
        assertEquals("Bạn", confirmed.text)
        assertEquals("Nguyễn", OnboardingWizard.edit(fresh, text = "Nguyễn").steps.getValue(WizardStep.NAME).text)
    }

    @Test
    fun confirmedName_isKeptWhenCleared_andPrefilledWhenProvided() {
        val profile = seed(displayName = "Lan", nameProvided = true, gender = Gender.FEMALE, ageYears = 21, occupation = "sinh viên")
        val session = OnboardingWizard.initial(WizardEntry.COMPLETE_PROFILE, profile)
        assertEquals(WizardStep.NAME, session.startStep)
        assertEquals("Lan", session.steps.getValue(WizardStep.NAME).text)
        val cleared = OnboardingWizard.next(OnboardingWizard.edit(session, text = ""))
        assertEquals(WizardCommitment.SKIPPED, cleared.steps.getValue(WizardStep.NAME).commitment)
        assertIs<NameEdit.Omit>(OnboardingWizard.patch(cleared).name)
        val same = OnboardingWizard.next(session)
        assertEquals("Lan", assertIs<NameEdit.Confirm>(OnboardingWizard.patch(same).name).text)
    }

    @Test
    fun later_includesValidCurrentInput_withoutRequiringNext() {
        val profile = seed(displayName = "Lan", nameProvided = true, gender = Gender.FEMALE, occupation = "sinh viên")
        val session = OnboardingWizard.initial(WizardEntry.COMPLETE_PROFILE, profile)
        assertEquals(WizardStep.AGE, session.startStep)
        assertEquals("Bước 3", "Bước ${session.step.number}")
        val typed = OnboardingWizard.edit(session, text = "21")
        val age = assertIs<FieldEdit.Set<String>>(OnboardingWizard.patch(typed).ageText)
        assertEquals("21", age.value)
        assertIs<NameEdit.Omit>(OnboardingWizard.patch(typed).name)
        val invalid = OnboardingWizard.edit(session, text = "13.5")
        assertIs<FieldEdit.Keep>(OnboardingWizard.patch(invalid).ageText)
        assertEquals(WizardBackResult.LEAVE, OnboardingWizard.back(invalid))
        assertEquals(WizardBackResult.SAVE_AND_LEAVE, OnboardingWizard.back(typed))
    }

    @Test
    fun systemBack_beforeTheStartStep_keepsWalkingUntilName() {
        val profile = seed(displayName = "Lan", nameProvided = true, gender = Gender.FEMALE, occupation = "sinh viên")
        val start = OnboardingWizard.initial(WizardEntry.COMPLETE_PROFILE, profile)
        assertEquals(WizardBackResult.LEAVE, OnboardingWizard.back(start))
        val gender = OnboardingWizard.previous(start)
        assertEquals(WizardStep.GENDER, gender.step)
        assertEquals(WizardBackResult.PREVIOUS, OnboardingWizard.back(gender))
        val name = OnboardingWizard.previous(gender)
        assertEquals(WizardStep.NAME, name.step)
        assertEquals(WizardBackResult.LEAVE, OnboardingWizard.back(name))
        val renamed = OnboardingWizard.edit(name, text = "Minh")
        assertEquals(WizardBackResult.SAVE_AND_LEAVE, OnboardingWizard.back(renamed))
        assertEquals("Minh", assertIs<NameEdit.Confirm>(OnboardingWizard.patch(renamed).name).text)
        assertEquals("Lan", OnboardingWizard.address(name))
        val answered = OnboardingWizard.next(OnboardingWizard.edit(name, text = "Minh"))
        assertEquals("Minh", OnboardingWizard.address(answered))
    }

    @Test
    fun firstRunBack_closesOnlyOnTheOpeningStep() {
        var session = OnboardingWizard.initial(WizardEntry.FIRST_RUN, seed())
        assertEquals(WizardBackResult.CLOSE_APP, OnboardingWizard.back(session))
        session = OnboardingWizard.next(session)
        assertEquals(WizardBackResult.PREVIOUS, OnboardingWizard.back(session))
        assertEquals(WizardStep.NAME, OnboardingWizard.previous(session).step)
    }

    @Test
    fun rapidNext_landsOnTheScheduleStep() {
        var session = OnboardingWizard.initial(WizardEntry.FIRST_RUN, seed())
        repeat(4) { session = OnboardingWizard.next(session) }
        assertEquals(WizardStep.SCHEDULE, session.step)
        assertNull(session.error)
        val finished = OnboardingWizard.next(session)
        assertEquals(WizardStep.SCHEDULE, finished.step)
        assertEquals(WizardCommitment.SKIPPED, finished.steps.getValue(WizardStep.SCHEDULE).commitment)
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
        val profile = seed(gender = Gender.FEMALE, nameProvided = true, displayName = "Lan")
        val session = OnboardingWizard.initial(WizardEntry.FIRST_RUN, profile).copy(step = WizardStep.GENDER)
        assertIs<FieldEdit.Keep>(OnboardingWizard.patch(session).gender)
        val selected = OnboardingWizard.edit(session, gender = Gender.MALE)
        assertEquals(Gender.MALE, assertIs<FieldEdit.Set<Gender>>(OnboardingWizard.patch(selected).gender).value)
        assertTrue(OnboardingWizard.patch(selected).usesNoClear())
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
