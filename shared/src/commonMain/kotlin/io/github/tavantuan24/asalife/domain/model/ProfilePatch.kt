package io.github.tavantuan24.asalife.domain.model

sealed interface NameEdit {
    data class Confirm(val text: String) : NameEdit

    data object Fallback : NameEdit

    data object Keep : NameEdit

    /**
     * The user did not submit a name. Resolved against the row inside the
     * save transaction: a provided name is kept; otherwise the stored name
     * stays and [nameProvided] stays false. A blank stored name becomes the
     * fallback. This is not a display-name string check.
     */
    data object Omit : NameEdit
}

sealed interface FieldEdit<out T> {
    data class Set<T>(val value: T) : FieldEdit<T>

    data object Clear : FieldEdit<Nothing>

    data object Keep : FieldEdit<Nothing>
}

data class ProfilePatch(
    val name: NameEdit = NameEdit.Keep,
    val gender: FieldEdit<Gender> = FieldEdit.Keep,
    val ageText: FieldEdit<String> = FieldEdit.Keep,
    val occupation: FieldEdit<String> = FieldEdit.Keep,
    val workSchedule: FieldEdit<String> = FieldEdit.Keep,
)

data class ResolvedProfile(
    val draft: ProfileDraft,
    val nameProvided: Boolean,
    val storedDisplayName: String,
)

fun resolveProfilePatch(current: UserProfile, patch: ProfilePatch): ResolvedProfile {
    val (storedName, provided) = resolveName(current, patch.name)
    val gender = when (val edit = patch.gender) {
        is FieldEdit.Set -> edit.value
        FieldEdit.Clear -> null
        FieldEdit.Keep -> current.gender
    }
    val ageText = when (val edit = patch.ageText) {
        is FieldEdit.Set -> edit.value
        FieldEdit.Clear -> ""
        FieldEdit.Keep -> current.ageYears?.toString().orEmpty()
    }
    val occupation = when (val edit = patch.occupation) {
        is FieldEdit.Set -> edit.value
        FieldEdit.Clear -> ""
        FieldEdit.Keep -> current.occupation.orEmpty()
    }
    val schedule = when (val edit = patch.workSchedule) {
        is FieldEdit.Set -> edit.value
        FieldEdit.Clear -> ""
        FieldEdit.Keep -> current.workSchedule.orEmpty()
    }
    return ResolvedProfile(
        draft = ProfileDraft(
            displayName = storedName,
            gender = gender,
            ageText = ageText,
            occupation = occupation,
            workSchedule = schedule,
        ),
        nameProvided = provided,
        storedDisplayName = storedName,
    )
}

fun resolveName(current: UserProfile, edit: NameEdit): Pair<String, Boolean> = when (edit) {
    is NameEdit.Confirm -> edit.text.trim() to true
    NameEdit.Fallback -> ProfileNames.FALLBACK to false
    NameEdit.Keep -> keptName(current)
    NameEdit.Omit -> if (current.nameProvided) keptName(current) else unprovidedName(current)
}

private fun keptName(current: UserProfile): Pair<String, Boolean> =
    if (current.displayName.isBlank()) {
        ProfileNames.FALLBACK to false
    } else {
        current.displayName to current.nameProvided
    }

private fun unprovidedName(current: UserProfile): Pair<String, Boolean> =
    if (current.displayName.isBlank()) {
        ProfileNames.FALLBACK to false
    } else {
        current.displayName to false
    }

fun settingsFormPatch(
    current: UserProfile,
    draft: ProfileDraft,
    confirmFallback: Boolean,
): ProfilePatch {
    val trimmed = draft.displayName.trim()
    val name = when {
        trimmed.isNotEmpty() && trimmed != current.displayName -> NameEdit.Confirm(draft.displayName)
        confirmFallback -> NameEdit.Confirm(ProfileNames.FALLBACK)
        else -> NameEdit.Keep
    }
    return ProfilePatch(
        name = name,
        gender = draft.gender?.let { FieldEdit.Set(it) } ?: FieldEdit.Clear,
        ageText = if (draft.ageText.isBlank()) FieldEdit.Clear else FieldEdit.Set(draft.ageText),
        occupation = if (draft.occupation.isBlank()) FieldEdit.Clear else FieldEdit.Set(draft.occupation),
        workSchedule = if (draft.workSchedule.isBlank()) FieldEdit.Clear else FieldEdit.Set(draft.workSchedule),
    )
}

fun legacySavePatch(current: UserProfile, draft: ProfileDraft): ProfilePatch {
    val name = if (draft.displayName.trim() != current.displayName) {
        NameEdit.Confirm(draft.displayName)
    } else {
        NameEdit.Keep
    }
    return ProfilePatch(
        name = name,
        gender = draft.gender?.let { FieldEdit.Set(it) } ?: FieldEdit.Clear,
        ageText = if (draft.ageText.isBlank()) FieldEdit.Clear else FieldEdit.Set(draft.ageText),
        occupation = if (draft.occupation.isBlank()) FieldEdit.Clear else FieldEdit.Set(draft.occupation),
        workSchedule = if (draft.workSchedule.isBlank()) FieldEdit.Clear else FieldEdit.Set(draft.workSchedule),
    )
}
