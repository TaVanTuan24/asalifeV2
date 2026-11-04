package io.github.tavantuan24.asalife.feature.alarm

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.tavantuan24.asalife.domain.alarm.NextTriggerCalculator
import io.github.tavantuan24.asalife.domain.alarm.WeekdayMask
import io.github.tavantuan24.asalife.domain.alarm.formatClock
import io.github.tavantuan24.asalife.domain.alarm.formatNextTrigger
import io.github.tavantuan24.asalife.domain.model.Alarm
import io.github.tavantuan24.asalife.domain.model.AlarmDraft
import io.github.tavantuan24.asalife.domain.model.SaveAlarmResult
import io.github.tavantuan24.asalife.domain.repository.AlarmRepository
import io.github.tavantuan24.asalife.domain.time.TimeEnvironment
import io.github.tavantuan24.asalife.domain.usecase.RescheduleAllAlarmsUseCase
import io.github.tavantuan24.asalife.platform.AlarmPermissionMonitor
import io.github.tavantuan24.asalife.platform.AlarmScheduler
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class AlarmsViewModel(
    private val alarms: AlarmRepository,
    private val reschedule: RescheduleAllAlarmsUseCase,
    private val permissions: AlarmPermissionMonitor,
    private val time: TimeEnvironment,
    private val scheduler: AlarmScheduler,
) : ViewModel() {
    private val _state = MutableStateFlow(AlarmsUiState())
    val state: StateFlow<AlarmsUiState> = _state.asStateFlow()
    private var loaded: List<Alarm> = emptyList()

    init {
        viewModelScope.launch {
            alarms.observe().collect { rows ->
                loaded = rows
                publish(rows)
            }
        }
    }

    fun refreshPermissions() {
        _state.value = _state.value.copy(permissions = permissions.current())
    }

    fun startCreate() {
        if (_state.value.atLimit) return
        _state.value = _state.value.copy(page = AlarmPage.EDIT, draft = AlarmDraft(), message = null)
    }

    fun startEdit(id: String) {
        val alarm = loaded.firstOrNull { it.id == id } ?: return
        _state.value = _state.value.copy(
            page = AlarmPage.EDIT,
            draft = AlarmDraft(
                id = alarm.id,
                label = alarm.label,
                hour = alarm.hour,
                minute = alarm.minute,
                weekdays = alarm.weekdays,
                enabled = alarm.enabled,
            ),
            message = null,
        )
    }

    fun updateDraft(draft: AlarmDraft) {
        _state.value = _state.value.copy(draft = draft)
    }

    fun backToList() {
        _state.value = _state.value.copy(page = AlarmPage.LIST, message = null)
    }

    fun openExactConsent() {
        _state.value = _state.value.copy(page = AlarmPage.EXACT_CONSENT)
    }

    fun openFullScreenConsent() {
        _state.value = _state.value.copy(page = AlarmPage.FULL_SCREEN_CONSENT)
    }

    fun allowExact() {
        permissions.openExactAlarmSettings()
        _state.value = _state.value.copy(page = AlarmPage.LIST)
    }

    fun declineExact() {
        _state.value = _state.value.copy(page = AlarmPage.LIST, permissions = permissions.current())
    }

    fun allowFullScreen() {
        permissions.openFullScreenIntentSettings()
        _state.value = _state.value.copy(page = AlarmPage.LIST)
    }

    fun declineFullScreen() {
        _state.value = _state.value.copy(page = AlarmPage.LIST)
    }

    fun openNotificationSettings() {
        if (!_state.value.permissions.notificationsEnabled) {
            permissions.requestNotifications()
        }
        permissions.openNotificationSettings()
    }

    fun openBatterySettings() {
        permissions.openBatterySettings()
    }

    fun save() {
        val draft = _state.value.draft
        viewModelScope.launch {
            when (val result = alarms.upsert(draft)) {
                is SaveAlarmResult.Saved -> {
                    reschedule.invoke()
                    _state.value = _state.value.copy(page = AlarmPage.LIST, message = null, permissions = permissions.current())
                }
                SaveAlarmResult.LimitReached -> {
                    _state.value = _state.value.copy(page = AlarmPage.LIST, message = "limit")
                }
                SaveAlarmResult.Invalid, SaveAlarmResult.MissingProfile -> {
                    _state.value = _state.value.copy(message = "invalid")
                }
            }
        }
    }

    fun toggle(id: String, enabled: Boolean) {
        viewModelScope.launch {
            alarms.setEnabled(id, enabled)
            reschedule.invoke()
            refreshPermissions()
        }
    }

    fun delete(id: String) {
        viewModelScope.launch {
            alarms.delete(id)
            scheduler.cancel(id)
            reschedule.invoke()
        }
    }

    private fun publish(rows: List<Alarm>) {
        val snapshot = time.snapshot()
        val permission = permissions.current()
        _state.value = _state.value.copy(
            loading = false,
            atLimit = rows.size >= 10,
            permissions = permission,
            alarms = rows.map { alarm ->
                val next = NextTriggerCalculator.nextTrigger(
                    alarm.hour,
                    alarm.minute,
                    alarm.weekdays,
                    alarm.enabled,
                    snapshot.instant,
                    snapshot.zone,
                )
                AlarmRowUi(
                    id = alarm.id,
                    label = alarm.label,
                    clock = formatClock(alarm.hour, alarm.minute),
                    repeat = WeekdayMask.shortLabel(alarm.weekdays),
                    enabled = alarm.enabled,
                    nextTrigger = next?.let { formatNextTrigger(it, snapshot.zone) },
                )
            },
        )
    }
}
