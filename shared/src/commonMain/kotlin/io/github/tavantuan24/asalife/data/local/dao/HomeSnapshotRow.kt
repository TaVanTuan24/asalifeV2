package io.github.tavantuan24.asalife.data.local.dao

data class HomeSnapshotRow(
    val id: String,
    val displayName: String,
    val preferredMode: String,
    val createdAt: Long,
    val gender: String?,
    val ageYears: Int?,
    val occupation: String?,
    val workSchedule: String?,
    val nameProvided: Boolean,
    val coinBalance: Long,
    val equippedOutfitId: String?,
    val equippedOutfitName: String?,
    val equippedOutfitAssetKey: String?,
    val equippedAccessoryId: String?,
    val equippedAccessoryName: String?,
    val equippedAccessoryAssetKey: String?,
    val equippedEyewearId: String?,
    val equippedEyewearName: String?,
    val equippedEyewearAssetKey: String?,
)
