package io.github.tavantuan24.asalife.data.repository

import io.github.tavantuan24.asalife.data.local.AsaLifeDatabase
import io.github.tavantuan24.asalife.data.local.SeedData
import io.github.tavantuan24.asalife.data.local.dao.HomeSnapshotRow
import io.github.tavantuan24.asalife.data.local.inImmediate
import io.github.tavantuan24.asalife.domain.model.Gender
import io.github.tavantuan24.asalife.domain.model.HomeSnapshot
import io.github.tavantuan24.asalife.domain.model.ProfileDraft
import io.github.tavantuan24.asalife.domain.model.ProfileSaveResult
import io.github.tavantuan24.asalife.domain.model.ProfileValidation
import io.github.tavantuan24.asalife.domain.model.ProfileValidator
import io.github.tavantuan24.asalife.domain.model.UserProfile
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

    override suspend fun saveProfile(draft: ProfileDraft, finishOnboarding: Boolean): ProfileSaveResult {
        val validation = ProfileValidator.validate(draft)
        if (validation is ProfileValidation.Rejected) {
            return ProfileSaveResult.Rejected(validation.errors)
        }
        val accepted = validation as ProfileValidation.Accepted
        return database.inImmediate {
            val current = profileDao.findProfile() ?: return@inImmediate ProfileSaveResult.Rejected(emptySet())
            profileDao.updateDetails(
                id = current.id,
                displayName = accepted.displayName,
                gender = accepted.gender?.name,
                ageYears = accepted.ageYears,
                occupation = accepted.occupation,
                workSchedule = accepted.workSchedule,
            )
            if (finishOnboarding) {
                database.settingsDao().setOnboardingComplete(current.id, true)
            }
            database.settingsDao().setProfileIncomplete(current.id, accepted.incomplete)
            ProfileSaveResult.Saved(accepted.incomplete)
        }
    }

    override suspend fun skipOnboarding() {
        val profile = initialize()
        database.inImmediate {
            database.settingsDao().setOnboardingComplete(profile.id, true)
            database.settingsDao().setProfileIncomplete(profile.id, true)
        }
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
