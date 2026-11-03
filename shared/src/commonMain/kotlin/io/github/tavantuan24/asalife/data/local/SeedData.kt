package io.github.tavantuan24.asalife.data.local

import androidx.room.immediateTransaction
import androidx.room.useWriterConnection
import io.github.tavantuan24.asalife.data.local.entity.UserProfileEntity
import io.github.tavantuan24.asalife.data.local.entity.WalletTransactionEntity
import io.github.tavantuan24.asalife.domain.model.UserProfile
import io.github.tavantuan24.asalife.domain.time.TimeEnvironment
import kotlin.uuid.ExperimentalUuidApi
import kotlin.uuid.Uuid

class SeedData(
    private val database: AsaLifeDatabase,
    private val time: TimeEnvironment,
) {
    @OptIn(ExperimentalUuidApi::class)
    suspend fun initialize(): UserProfile {
        val createdAt = time.snapshot().instant.toEpochMilliseconds()
        return database.useWriterConnection { connection ->
            connection.immediateTransaction {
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
                UserProfile(
                    id = profile.id,
                    displayName = profile.displayName,
                    preferredMode = profile.preferredMode,
                    createdAt = profile.createdAt,
                )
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

        fun giftKey(profileId: String): String = "gift:$profileId:$GIFT_SOURCE_ID"
    }
}
