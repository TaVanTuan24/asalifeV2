package io.github.tavantuan24.asalife.data.local.dao

data class HomeSnapshotRow(
    val id: String,
    val displayName: String,
    val preferredMode: String,
    val createdAt: Long,
    val coinBalance: Long,
)
