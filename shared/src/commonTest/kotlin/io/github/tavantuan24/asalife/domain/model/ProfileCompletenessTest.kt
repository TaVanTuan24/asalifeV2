package io.github.tavantuan24.asalife.domain.model

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ProfileCompletenessTest {
    @Test
    fun missingName_isFirstEvenWhenTheStoredFallbackLooksComplete() {
        val profile = sample(nameProvided = false, gender = Gender.FEMALE, ageYears = 21, occupation = "sinh viên")
        assertTrue(ProfileCompleteness.isIncomplete(profile))
        assertEquals(ProfileQuestion.NAME, ProfileCompleteness.firstMissing(profile))
    }

    @Test
    fun confirmedBan_isCompleteWithoutComparingTheName() {
        val profile = sample(
            displayName = ProfileNames.FALLBACK,
            nameProvided = true,
            gender = Gender.MALE,
            ageYears = 30,
            occupation = "kỹ sư",
        )
        assertFalse(ProfileCompleteness.isIncomplete(profile))
        assertNull(ProfileCompleteness.firstMissing(profile))
    }

    @Test
    fun questions_followNameGenderAgeOccupation_andIgnoreSchedule() {
        assertEquals(ProfileQuestion.GENDER, ProfileCompleteness.firstMissing(sample(nameProvided = true)))
        assertEquals(
            ProfileQuestion.AGE,
            ProfileCompleteness.firstMissing(sample(nameProvided = true, gender = Gender.OTHER)),
        )
        assertEquals(
            ProfileQuestion.OCCUPATION,
            ProfileCompleteness.firstMissing(sample(nameProvided = true, gender = Gender.OTHER, ageYears = 18)),
        )
        val blankJob = sample(nameProvided = true, gender = Gender.OTHER, ageYears = 18, occupation = "  ")
        assertEquals(ProfileQuestion.OCCUPATION, ProfileCompleteness.firstMissing(blankJob))
        assertTrue(ProfileCompleteness.isIncomplete(blankJob))
        val scheduled = sample(
            nameProvided = true,
            gender = Gender.PREFER_NOT,
            ageYears = 40,
            occupation = "viết",
            workSchedule = null,
        )
        assertFalse(ProfileCompleteness.isIncomplete(scheduled))
    }

    private fun sample(
        displayName: String = ProfileNames.FALLBACK,
        nameProvided: Boolean = false,
        gender: Gender? = null,
        ageYears: Int? = null,
        occupation: String? = null,
        workSchedule: String? = null,
    ) = UserProfile(
        id = "user",
        displayName = displayName,
        preferredMode = "UNSET",
        createdAt = 1L,
        gender = gender,
        ageYears = ageYears,
        occupation = occupation,
        workSchedule = workSchedule,
        nameProvided = nameProvided,
    )
}
