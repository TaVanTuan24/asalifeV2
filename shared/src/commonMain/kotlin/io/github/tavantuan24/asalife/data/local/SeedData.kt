package io.github.tavantuan24.asalife.data.local

import io.github.tavantuan24.asalife.data.local.entity.AppSettingsEntity
import io.github.tavantuan24.asalife.data.local.entity.CompanionStateEntity
import io.github.tavantuan24.asalife.data.local.entity.InventoryEntryEntity
import io.github.tavantuan24.asalife.data.local.entity.QuestDefinitionEntity
import io.github.tavantuan24.asalife.data.local.entity.ShopItemEntity
import io.github.tavantuan24.asalife.data.local.entity.UserProfileEntity
import io.github.tavantuan24.asalife.data.local.entity.WalletTransactionEntity
import io.github.tavantuan24.asalife.data.repository.toDomain
import io.github.tavantuan24.asalife.domain.model.UserProfile
import io.github.tavantuan24.asalife.domain.time.TimeEnvironment
import kotlin.uuid.ExperimentalUuidApi
import kotlin.uuid.Uuid
import io.github.tavantuan24.asalife.domain.model.ShopSeeds

class SeedData(
    private val database: AsaLifeDatabase,
    private val time: TimeEnvironment,
) {
    @OptIn(ExperimentalUuidApi::class)
    suspend fun initialize(): UserProfile =
        database.inImmediate {
            val createdAt = time.snapshot().instant.toEpochMilliseconds()
            val count = database.profileDao().profileCount()
            if (count > 1) {
                error("Corrupted profile state")
            }
            val profile = database.profileDao().findProfile() ?: UserProfileEntity(
                id = Uuid.random().toString(),
                displayName = DISPLAY_NAME,
                preferredMode = PREFERRED_MODE,
                createdAt = createdAt,
            ).also { created ->
                database.profileDao().insert(created)
            }
            seedGift(profile, createdAt)
            seedSettings(profile.id)
            seedCompanion(profile.id, createdAt)
            seedQuests()
            seedShop()
            seedGifts(profile.id)
            RefundLegacyItemsUseCase(database).apply(createdAt)
            profile.toDomain()
        }

    @OptIn(ExperimentalUuidApi::class)
    private suspend fun seedGift(profile: UserProfileEntity, createdAt: Long) {
        val key = giftKey(profile.id)
        val existing = database.walletDao().findByIdempotencyKey(key)
        if (existing == null) {
            database.walletDao().insert(
                WalletTransactionEntity(
                    id = Uuid.random().toString(),
                    userId = profile.id,
                    type = GIFT_TYPE,
                    amountSigned = GIFT_AMOUNT,
                    sourceType = GIFT_SOURCE_TYPE,
                    sourceId = GIFT_SOURCE_ID,
                    createdAt = createdAt,
                    idempotencyKey = key,
                ),
            )
        } else {
            check(existing.userId == profile.id) { "Existing newbie gift does not match the seed contract" }
            check(existing.type == GIFT_TYPE) { "Existing newbie gift does not match the seed contract" }
            check(existing.amountSigned == GIFT_AMOUNT) { "Existing newbie gift does not match the seed contract" }
            check(existing.sourceType == GIFT_SOURCE_TYPE) { "Existing newbie gift does not match the seed contract" }
            check(existing.sourceId == GIFT_SOURCE_ID) { "Existing newbie gift does not match the seed contract" }
            check(existing.idempotencyKey == key) { "Existing newbie gift does not match the seed contract" }
        }
    }

    private suspend fun seedSettings(userId: String) {
        if (database.settingsDao().find(userId) == null) {
            database.settingsDao().insert(
                AppSettingsEntity(
                    userId = userId,
                    onboardingComplete = false,
                    soundEnabled = true,
                    themeChoice = THEME_SYSTEM,
                ),
            )
        }
    }

    private suspend fun seedCompanion(userId: String, createdAt: Long) {
        if (database.companionDao().find(userId) == null) {
            database.companionDao().insert(
                CompanionStateEntity(
                    userId = userId,
                    mood = MOOD_IDLE,
                    currentPose = POSE_IDLE,
                    equippedOutfitId = null,
                    equippedAccessoryId = null,
                    equippedDecorationId = null,
                    updatedAt = createdAt,
                ),
            )
        }
    }

    private suspend fun seedQuests() {
        QuestSeeds.all.forEach { spec ->
            val existing = database.questDao().findDefinition(spec.id)
            if (existing == null) {
                database.questDao().insertDefinition(
                    QuestDefinitionEntity(
                        id = spec.id,
                        title = spec.title,
                        kind = spec.kind,
                        rewardAmount = spec.rewardAmount,
                        dailyLimit = spec.dailyLimit,
                        enabled = true,
                    ),
                )
            } else {
                check(existing.title == spec.title) { "Quest seed drifted: ${spec.id}" }
                check(existing.kind == spec.kind) { "Quest seed drifted: ${spec.id}" }
                check(existing.rewardAmount == spec.rewardAmount) { "Quest seed drifted: ${spec.id}" }
                check(existing.dailyLimit == spec.dailyLimit) { "Quest seed drifted: ${spec.id}" }
                check(existing.enabled) { "Quest seed drifted: ${spec.id}" }
            }
        }
    }

    private suspend fun seedGifts(userId: String) {
        ShopSeeds.gifted.forEach { itemId ->
            if (database.inventoryDao().quantity(userId, itemId) == null) {
                database.inventoryDao().insert(InventoryEntryEntity(userId = userId, itemId = itemId, quantity = 1L))
            }
        }
    }

    private suspend fun seedShop() {
        ShopSeeds.all.forEach { spec ->
            val existing = database.shopDao().findItem(spec.id)
            if (existing == null) {
                database.shopDao().insertItem(
                    ShopItemEntity(
                        id = spec.id,
                        type = spec.type,
                        name = spec.name,
                        price = spec.price,
                        assetKey = spec.assetKey,
                        isConsumable = spec.isConsumable,
                        enabled = spec.enabled,
                        roomSlot = spec.roomSlot?.name,
                    ),
                )
            } else {
                check(existing.type == spec.type) { "Shop seed drifted: ${spec.id}" }
                check(existing.name == spec.name) { "Shop seed drifted: ${spec.id}" }
                check(existing.price == spec.price) { "Shop seed drifted: ${spec.id}" }
                check(existing.assetKey == spec.assetKey) { "Shop seed drifted: ${spec.id}" }
                check(existing.isConsumable == spec.isConsumable) { "Shop seed drifted: ${spec.id}" }
                check(existing.roomSlot == spec.roomSlot?.name) { "Shop seed drifted: ${spec.id}" }
                if (existing.enabled != spec.enabled) {
                    val updated = if (spec.enabled) {
                        database.shopDao().enableItem(spec.id)
                    } else {
                        database.shopDao().disableItem(spec.id)
                    }
                    check(updated == 1) { "Shop seed enabled flag was not updated: ${spec.id}" }
                }
            }
        }
    }

    companion object {
        const val DISPLAY_NAME = "Bạn"
        const val PREFERRED_MODE = "UNSET"
        const val GIFT_TYPE = "GIFT"
        const val GIFT_SOURCE_TYPE = "NEW_USER"
        const val GIFT_SOURCE_ID = "new-user-v1"
        const val GIFT_AMOUNT = 50L
        const val THEME_SYSTEM = "SYSTEM"
        const val MOOD_IDLE = "IDLE"
        const val POSE_IDLE = "asa.pose.idle.v1"

        fun giftKey(profileId: String): String = "gift:$profileId:$GIFT_SOURCE_ID"
    }
}
