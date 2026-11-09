package io.github.tavantuan24.asalife.data.repository

import io.github.tavantuan24.asalife.data.local.AsaLifeDatabase
import io.github.tavantuan24.asalife.data.local.SeedData
import io.github.tavantuan24.asalife.data.local.dao.HomeSnapshotRow
import io.github.tavantuan24.asalife.data.local.inImmediate
import io.github.tavantuan24.asalife.domain.model.FieldEdit
import io.github.tavantuan24.asalife.domain.model.Gender
import io.github.tavantuan24.asalife.domain.model.HomeSnapshot
import io.github.tavantuan24.asalife.domain.model.NameEdit
import io.github.tavantuan24.asalife.domain.model.ProfileCompleteness
import io.github.tavantuan24.asalife.domain.model.ProfileDraft
import io.github.tavantuan24.asalife.domain.model.ProfileNames
import io.github.tavantuan24.asalife.domain.model.ProfilePatch
import io.github.tavantuan24.asalife.domain.model.ProfileSaveResult
import io.github.tavantuan24.asalife.domain.model.ProfileValidation
import io.github.tavantuan24.asalife.domain.model.ProfileValidator
import io.github.tavantuan24.asalife.domain.model.UserProfile
import io.github.tavantuan24.asalife.domain.model.legacySavePatch
import io.github.tavantuan24.asalife.domain.model.resolveProfilePatch
import io.github.tavantuan24.asalife.domain.repository.ProfileRepository
import io.github.tavantuan24.asalife.domain.time.TimeEnvironment
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map

class RoomProfileRepository(
    private val database: AsaLifeDatabase,
    time: TimeEnvironment,
) : ProfileRepository {
    private val seedData = SeedData(database, time)
    private val profileDao = database.profileDao()

    override suspend fun initialize(): UserProfile = seedData.initialize()

    override fun observeProfile(): Flow<UserProfile?> =
        profileDao.observeProfile().map { entity -> entity?.toDomain() }

    override suspend fun saveProfile(draft: ProfileDraft, finishOnboarding: Boolean): ProfileSaveResult =
        applyPatch(finishOnboarding) { current -> legacySavePatch(current, draft) }

    override suspend fun saveProfilePatch(patch: ProfilePatch, finishOnboarding: Boolean): ProfileSaveResult =
        applyPatch(finishOnboarding) { patch }

    override suspend fun skipOnboarding() {
        val profile = initialize()
        database.inImmediate {
            val current = profileDao.findProfile()?.toDomain() ?: profile
            database.settingsDao().setOnboardingComplete(current.id, true)
            database.settingsDao().setProfileIncomplete(current.id, ProfileCompleteness.isIncomplete(current))
        }
    }

    private suspend fun applyPatch(
        finishOnboarding: Boolean,
        patchFor: (UserProfile) -> ProfilePatch,
    ): ProfileSaveResult = database.inImmediate {
        val entity = profileDao.findProfile() ?: return@inImmediate ProfileSaveResult.Rejected(emptySet())
        val current = entity.toDomain()
        val patch = patchFor(current)
        val resolved = resolveProfilePatch(current, patch)
        val validation = ProfileValidator.validate(resolved.draft)
        if (validation is ProfileValidation.Rejected) {
            return@inImmediate ProfileSaveResult.Rejected(validation.errors)
        }
        val accepted = validation as ProfileValidation.Accepted
        val displayName = storedName(patch.name, accepted.displayName, resolved.storedDisplayName)
        val gender = when (patch.gender) {
            is FieldEdit.Set -> accepted.gender
            FieldEdit.Clear -> null
            FieldEdit.Keep -> current.gender
        }
        val ageYears = when (patch.ageText) {
            is FieldEdit.Set -> accepted.ageYears
            FieldEdit.Clear -> null
            FieldEdit.Keep -> current.ageYears
        }
        val occupation = when (patch.occupation) {
            is FieldEdit.Set -> accepted.occupation
            FieldEdit.Clear -> null
            FieldEdit.Keep -> current.occupation
        }
        val workSchedule = when (patch.workSchedule) {
            is FieldEdit.Set -> accepted.workSchedule
            FieldEdit.Clear -> null
            FieldEdit.Keep -> current.workSchedule
        }
        profileDao.updateDetails(
            id = current.id,
            displayName = displayName,
            gender = gender?.name,
            ageYears = ageYears,
            occupation = occupation,
            workSchedule = workSchedule,
            nameProvided = resolved.nameProvided,
        )
        val stored = current.copy(
            displayName = displayName,
            nameProvided = resolved.nameProvided,
            gender = gender,
            ageYears = ageYears,
            occupation = occupation,
            workSchedule = workSchedule,
        )
        val incomplete = ProfileCompleteness.isIncomplete(stored)
        if (finishOnboarding) {
            database.settingsDao().setOnboardingComplete(current.id, true)
        }
        database.settingsDao().setProfileIncomplete(current.id, incomplete)
        ProfileSaveResult.Saved(incomplete)
    }

    override fun observeHome(): Flow<HomeSnapshot?> =
        profileDao.observeHome().flatMapLatest { row ->
            if (row == null) {
                flowOf(null)
            } else {
                database.decorationSlotDao().observeFor(row.id).map { slots ->
                    row.toHome(slots.toDecorations())
                }
            }
        }
}

private fun storedName(edit: NameEdit, acceptedName: String, preservedName: String): String = when (edit) {
    is NameEdit.Confirm -> acceptedName
    NameEdit.Fallback -> ProfileNames.FALLBACK
    NameEdit.Keep, NameEdit.Omit -> preservedName
}

private fun HomeSnapshotRow.toHome(decorations: List<io.github.tavantuan24.asalife.domain.model.EquippedDecoration>): HomeSnapshot =
    HomeSnapshot(
        profile = UserProfile(
            id = id,
            displayName = displayName,
            preferredMode = preferredMode,
            createdAt = createdAt,
            gender = Gender.fromStored(gender),
            ageYears = ageYears,
            occupation = occupation,
            workSchedule = workSchedule,
            nameProvided = nameProvided,
        ),
        coinBalance = coinBalance,
        equippedOutfitId = equippedOutfitId,
        equippedOutfitName = equippedOutfitName,
        equippedOutfitAssetKey = equippedOutfitAssetKey,
        equippedAccessoryId = equippedAccessoryId,
        equippedAccessoryName = equippedAccessoryName,
        equippedAccessoryAssetKey = equippedAccessoryAssetKey,
        equippedEyewearId = equippedEyewearId,
        equippedEyewearName = equippedEyewearName,
        equippedEyewearAssetKey = equippedEyewearAssetKey,
        equippedDecorations = decorations,
    )
