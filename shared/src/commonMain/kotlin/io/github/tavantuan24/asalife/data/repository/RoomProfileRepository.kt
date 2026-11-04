package io.github.tavantuan24.asalife.data.repository

import io.github.tavantuan24.asalife.data.local.AsaLifeDatabase
import io.github.tavantuan24.asalife.data.local.SeedData
import io.github.tavantuan24.asalife.data.local.dao.HomeSnapshotRow
import io.github.tavantuan24.asalife.domain.model.HomeSnapshot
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
