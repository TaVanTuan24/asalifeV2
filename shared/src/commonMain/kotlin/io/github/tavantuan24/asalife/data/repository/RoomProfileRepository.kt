package io.github.tavantuan24.asalife.data.repository

import io.github.tavantuan24.asalife.data.local.AsaLifeDatabase
import io.github.tavantuan24.asalife.data.local.SeedData
import io.github.tavantuan24.asalife.domain.model.HomeSnapshot
import io.github.tavantuan24.asalife.domain.model.UserProfile
import io.github.tavantuan24.asalife.domain.repository.ProfileRepository
import io.github.tavantuan24.asalife.domain.time.TimeEnvironment
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class RoomProfileRepository(
    database: AsaLifeDatabase,
    time: TimeEnvironment,
) : ProfileRepository {
    private val seedData = SeedData(database, time)
    private val profileDao = database.profileDao()

    override suspend fun initialize(): UserProfile = seedData.initialize()

    override fun observeHome(): Flow<HomeSnapshot?> =
        profileDao.observeHome().map { row ->
            if (row == null) {
                null
            } else {
                HomeSnapshot(
                    profile = UserProfile(
                        id = row.id,
                        displayName = row.displayName,
                        preferredMode = row.preferredMode,
                        createdAt = row.createdAt,
                    ),
                    coinBalance = row.coinBalance,
                    equippedOutfitId = row.equippedOutfitId,
                    equippedOutfitName = row.equippedOutfitName,
                    equippedOutfitAssetKey = row.equippedOutfitAssetKey,
                    equippedAccessoryId = row.equippedAccessoryId,
                    equippedAccessoryName = row.equippedAccessoryName,
                    equippedAccessoryAssetKey = row.equippedAccessoryAssetKey,
                    equippedDecorationId = row.equippedDecorationId,
                    equippedDecorationName = row.equippedDecorationName,
                    equippedDecorationAssetKey = row.equippedDecorationAssetKey,
                )
            }
        }
}
