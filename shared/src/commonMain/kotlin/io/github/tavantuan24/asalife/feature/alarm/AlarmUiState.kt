package io.github.tavantuan24.asalife.feature.alarm

import io.github.tavantuan24.asalife.domain.model.AlarmDraft
import io.github.tavantuan24.asalife.platform.AlarmPermissionSnapshot

data class AlarmRowUi(
    val id: String,
    val label: String,
    val clock: String,
    val repeat: String,
    val enabled: Boolean,
    val nextTrigger: String?,
)

enum class AlarmPage {
    LIST,
    EDIT,
    EXACT_CONSENT,
    FULL_SCREEN_CONSENT,
}

data class AlarmsUiState(
    val loading: Boolean = true,
    val alarms: List<AlarmRowUi> = emptyList(),
    val atLimit: Boolean = false,
    val permissions: AlarmPermissionSnapshot = AlarmPermissionSnapshot(),
    val page: AlarmPage = AlarmPage.LIST,
    val draft: AlarmDraft = AlarmDraft(),
    val message: String? = null,
)

data class RingingUiState(
    val sessionId: String?,
    val clock: String,
    val label: String,
    val snoozeCount: Int,
    val snoozeAllowed: Boolean,
    val empty: Boolean,
)
