package io.github.tavantuan24.asalife.feature.alarm

import io.github.tavantuan24.asalife.domain.model.AlarmDraft
import io.github.tavantuan24.asalife.domain.model.AsaWakeUp
import io.github.tavantuan24.asalife.platform.AlarmPermissionSnapshot

data class AlarmRowUi(
    val id: String,
    val label: String,
    val clock: String,
    val repeat: String,
    val enabled: Boolean,
    val nextTrigger: String?,
    /** Bit 0 Monday … bit 6 Sunday; 0 rings once. */
    val weekdays: Int = 0,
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
    val saving: Boolean = false,
    val deleting: Boolean = false,
    val busyAlarmIds: Set<String> = emptySet(),
    val loadError: Boolean = false,
    val supported: Boolean = true,
    val creating: Boolean = true,
    val timeInput: AlarmTimeInput = AlarmTimeInput(),
    val draftNextTrigger: String? = null,
    val nextAlarmId: String? = null,
    val consentOrigin: AlarmConsentOrigin = AlarmConsentOrigin.List,
    val awaitingSystemReturn: Boolean = false,
    val deleteConfirmationOpen: Boolean = false,
    val discardConfirmationOpen: Boolean = false,
    val inexactAcknowledged: Boolean = false,
    val baselineHour: String = "07",
    val baselineMinute: String = "00",
    val baselineLabel: String = "",
    val baselineMask: Int = 0,
    val baselineChallenge: Boolean = false,
    val baselineAsaWakeUp: AsaWakeUp = AsaWakeUp(),
)

enum class AlarmConsentOrigin { List, Editor }

data class RingingUiState(
    val sessionId: String?,
    val clock: String,
    val label: String,
    val snoozeCount: Int,
    val snoozeAllowed: Boolean,
    val empty: Boolean,
    /** Taps on Asa needed to stop; 0 is the usual one-tap stop. */
    val challengeTaps: Int = 0,
)
