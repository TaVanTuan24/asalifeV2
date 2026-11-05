package io.github.tavantuan24.asalife.data.local.entity

/**
 * Columns stored on [AppSettingsEntity]. There is no separate table: the bubble
 * stays off until the user turns it on, and the placement is per user.
 */
data class OverlayPreferenceRow(
    val floatingAsaEnabled: Boolean,
    val bubbleSize: String,
    val bubbleEdge: String,
    val bubbleYFraction: Double,
    val bubbleXFraction: Double,
)
