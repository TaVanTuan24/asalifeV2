package io.github.tavantuan24.asalife.domain.model

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

class ProfilePatchResolveTest {
    @Test
    fun confirm_keepsAnExplicitFallbackNameProvided() {
        val resolved = resolveProfilePatch(seed(nameProvided = false), ProfilePatch(name = NameEdit.Confirm("  Bạn  ")))
        assertEquals(ProfileNames.FALLBACK, resolved.storedDisplayName)
        assertTrue(resolved.nameProvided)
        assertIs<ProfileValidation.Accepted>(ProfileValidator.validate(resolved.draft))
    }

    @Test
    fun fallback_forcesTheFallbackAndDoesNotRequireTheCurrentName() {
        val resolved = resolveProfilePatch(
            seed(displayName = "Lan", nameProvided = true),
            ProfilePatch(name = NameEdit.Fallback),
        )
        assertEquals(ProfileNames.FALLBACK, resolved.storedDisplayName)
        assertEquals(false, resolved.nameProvided)
    }

    @Test
    fun keep_preservesAConfirmedName_andRepairsOnlyABlankRow() {
        val kept = resolveProfilePatch(seed(displayName = "  Lan  ", nameProvided = true), ProfilePatch(name = NameEdit.Keep))
        assertEquals("  Lan  ", kept.storedDisplayName)
        assertTrue(kept.nameProvided)
        val blank = resolveProfilePatch(seed(displayName = "   ", nameProvided = true), ProfilePatch(name = NameEdit.Keep))
        assertEquals(ProfileNames.FALLBACK, blank.storedDisplayName)
        assertEquals(false, blank.nameProvided)
    }

    @Test
    fun omit_usesTheFlag_notTheStoredFallbackText() {
        val unconfirmed = resolveProfilePatch(seed(displayName = ProfileNames.FALLBACK, nameProvided = false), ProfilePatch(name = NameEdit.Omit))
        assertEquals(ProfileNames.FALLBACK, unconfirmed.storedDisplayName)
        assertEquals(false, unconfirmed.nameProvided)
        val confirmed = resolveProfilePatch(seed(displayName = ProfileNames.FALLBACK, nameProvided = true), ProfilePatch(name = NameEdit.Omit))
        assertEquals(ProfileNames.FALLBACK, confirmed.storedDisplayName)
        assertTrue(confirmed.nameProvided)
        val lowercase = resolveProfilePatch(seed(displayName = "bạn", nameProvided = true), ProfilePatch(name = NameEdit.Omit))
        assertEquals("bạn", lowercase.storedDisplayName)
        assertTrue(lowercase.nameProvided)
    }

    @Test
    fun settingsPatch_doesNotConfirmWhenAnotherFieldChanges() {
        val current = seed(nameProvided = false)
        val patch = settingsFormPatch(
            current,
            ProfileDraft(displayName = ProfileNames.FALLBACK, occupation = "sinh viên", gender = Gender.FEMALE, ageText = "21"),
            confirmFallback = false,
        )
        assertIs<NameEdit.Keep>(patch.name)
        assertIs<FieldEdit.Set<String>>(patch.occupation)
    }

    @Test
    fun settingsPatch_affordanceConfirmsFallback_andATypedNameWins() {
        val current = seed(nameProvided = false)
        val affordance = settingsFormPatch(
            current,
            ProfileDraft(displayName = ProfileNames.FALLBACK),
            confirmFallback = true,
        )
        val confirmed = assertIs<NameEdit.Confirm>(affordance.name)
        assertEquals(ProfileNames.FALLBACK, confirmed.text)
        val typed = settingsFormPatch(
            current,
            ProfileDraft(displayName = "Lan"),
            confirmFallback = true,
        )
        assertEquals("Lan", assertIs<NameEdit.Confirm>(typed.name).text)
        val legacy = legacySavePatch(current, ProfileDraft(displayName = "  "))
        assertEquals("", assertIs<NameEdit.Confirm>(legacy.name).text.trim())
    }

    private fun seed(displayName: String = ProfileNames.FALLBACK, nameProvided: Boolean = false) = UserProfile(
        id = "user",
        displayName = displayName,
        preferredMode = "UNSET",
        createdAt = 1L,
        nameProvided = nameProvided,
    )
}
