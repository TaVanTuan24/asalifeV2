package io.github.tavantuan24.asalife.domain.model

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

class ProfileValidatorTest {
    @Test
    fun blankName_isRejected() {
        assertTrue(ProfileFieldError.NAME_BLANK in errors(ProfileDraft(displayName = "   ")))
        assertTrue(ProfileFieldError.NAME_BLANK in errors(ProfileDraft()))
    }

    @Test
    fun blankOptionalFields_areIncompleteButAccepted() {
        val result = ProfileValidator.validate(ProfileDraft(displayName = "  Lan  "))
        val accepted = assertIs<ProfileValidation.Accepted>(result)
        assertEquals("Lan", accepted.displayName)
        assertEquals(null, accepted.ageYears)
        assertEquals(null, accepted.workSchedule)
        assertTrue(accepted.incomplete)
    }

    @Test
    fun completeProfile_isNotIncomplete() {
        val result = ProfileValidator.validate(
            ProfileDraft(
                displayName = "Lan",
                gender = Gender.FEMALE,
                ageText = " 21 ",
                occupation = "sinh viên",
                workSchedule = "  ca sáng  ",
            ),
        )
        val accepted = assertIs<ProfileValidation.Accepted>(result)
        assertEquals(21, accepted.ageYears)
        assertEquals(Gender.FEMALE, accepted.gender)
        assertEquals("ca sáng", accepted.workSchedule)
        assertEquals(false, accepted.incomplete)
    }

    @Test
    fun ageBelow13_orAbove120_orNotAnInteger_isRejected() {
        assertTrue(ProfileFieldError.AGE_INVALID in errors(ProfileDraft(ageText = "12")))
        assertTrue(ProfileFieldError.AGE_INVALID in errors(ProfileDraft(ageText = "121")))
        assertTrue(ProfileFieldError.AGE_INVALID in errors(ProfileDraft(ageText = "13.5")))
        val edges = ProfileValidator.validate(
            ProfileDraft(
                displayName = "Lan",
                gender = Gender.MALE,
                ageText = "13",
                occupation = "học",
            ),
        )
        assertEquals(false, assertIs<ProfileValidation.Accepted>(edges).incomplete)
        val upper = ProfileValidator.validate(ProfileDraft(ageText = "120", displayName = "A", gender = Gender.OTHER, occupation = "x"))
        assertEquals(120, assertIs<ProfileValidation.Accepted>(upper).ageYears)
    }

    @Test
    fun namesAndFreeText_rejectOnlyWhenTooLong() {
        val name = "a".repeat(ProfileValidator.MAX_NAME)
        val occupation = "b".repeat(ProfileValidator.MAX_OCCUPATION)
        val schedule = "c".repeat(ProfileValidator.MAX_SCHEDULE)
        val ok = ProfileValidator.validate(
            ProfileDraft(displayName = name, gender = Gender.PREFER_NOT, ageText = "30", occupation = occupation, workSchedule = schedule),
        )
        assertIs<ProfileValidation.Accepted>(ok)
        val rejected = errors(
            ProfileDraft(
                displayName = name + "x",
                occupation = occupation + "x",
                workSchedule = schedule + "x",
            ),
        )
        assertEquals(
            setOf(
                ProfileFieldError.NAME_TOO_LONG,
                ProfileFieldError.OCCUPATION_TOO_LONG,
                ProfileFieldError.SCHEDULE_TOO_LONG,
            ),
            rejected,
        )
    }

    @Test
    fun emptyWorkSchedule_staysOptional() {
        val result = ProfileValidator.validate(
            ProfileDraft(displayName = "Lan", gender = Gender.OTHER, ageText = "30", occupation = "viết", workSchedule = "   "),
        )
        val accepted = assertIs<ProfileValidation.Accepted>(result)
        assertEquals(null, accepted.workSchedule)
        assertEquals(false, accepted.incomplete)
    }

    private fun errors(draft: ProfileDraft): Set<ProfileFieldError> =
        assertIs<ProfileValidation.Rejected>(ProfileValidator.validate(draft)).errors
}
