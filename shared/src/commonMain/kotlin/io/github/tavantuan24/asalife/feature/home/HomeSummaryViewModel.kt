package io.github.tavantuan24.asalife.feature.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.tavantuan24.asalife.domain.model.Alarm
import io.github.tavantuan24.asalife.domain.repository.AlarmRepository
import io.github.tavantuan24.asalife.domain.repository.ProfileRepository
import io.github.tavantuan24.asalife.domain.repository.ScheduleRepository
import io.github.tavantuan24.asalife.domain.schedule.ScheduleInterval
import io.github.tavantuan24.asalife.domain.time.TimeEnvironment
import io.github.tavantuan24.asalife.domain.time.TimeSnapshot
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

internal class HomeSummaryViewModel(
    private val profiles: ProfileRepository,
    private val alarms: AlarmRepository?,
    private val schedules: ScheduleRepository,
    private val time: TimeEnvironment,
    private val timeChanges: Flow<Unit>,
) : ViewModel() {
    private var snapshot: TimeSnapshot = time.snapshot()
    private val _state = MutableStateFlow(
        HomeSummaryState(
            snapshot = snapshot,
            alarm = if (alarms == null) HomeUtilityState.Unsupported else HomeUtilityState.Loading,
            schedule = HomeUtilityState.Loading,
        ),
    )
    val state: StateFlow<HomeSummaryState> = _state.asStateFlow()

    private var alarmRows: List<Alarm> = emptyList()
    private var scheduleRows: List<ScheduleInterval> = emptyList()
    private var alarmBranch: Branch = if (alarms == null) Branch.Unsupported else Branch.Loading
    private var scheduleBranch: Branch = Branch.Loading
    private var resumed = false
    private var alarmJob: Job? = null
    private var scheduleJob: Job? = null
    private var tickerJob: Job? = null
    private var minuteJob: Job? = null

    fun onResume() {
        resumed = true
        snapshot = time.snapshot()
        if (alarms == null) alarmBranch = Branch.Unsupported
        ensureAlarms()
        ensureSchedule()
        startTicker()
        publish()
    }

    fun onPause() {
        resumed = false
        alarmJob?.cancel()
        alarmJob = null
        scheduleJob?.cancel()
        scheduleJob = null
        tickerJob?.cancel()
        tickerJob = null
        minuteJob?.cancel()
        minuteJob = null
    }

    fun retryAlarms() {
        if (alarms == null) {
            alarmBranch = Branch.Unsupported
            publish()
            return
        }
        if (alarmBranch == Branch.Loading) return
        alarmBranch = Branch.Loading
        publish()
        if (resumed) observeAlarms()
    }

    fun retrySchedule() {
        if (scheduleBranch == Branch.Loading) return
        scheduleBranch = Branch.Loading
        publish()
        if (resumed) observeSchedule()
    }

    private fun ensureAlarms() {
        if (alarms == null) {
            alarmBranch = Branch.Unsupported
            return
        }
        if (alarmJob?.isActive == true) return
        observeAlarms()
    }

    private fun ensureSchedule() {
        if (scheduleJob?.isActive == true) return
        observeSchedule()
    }

    private fun observeAlarms() {
        val source = alarms ?: return
        alarmJob?.cancel()
        alarmJob = viewModelScope.launch {
            try {
                source.observe().collect { rows ->
                    alarmRows = rows
                    alarmBranch = Branch.Ready
                    publish()
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Throwable) {
                alarmBranch = Branch.Error
                publish()
            }
        }
    }

    private fun observeSchedule() {
        scheduleJob?.cancel()
        scheduleJob = viewModelScope.launch {
            try {
                val userId = profiles.initialize().id
                schedules.observe(userId).collect { rows ->
                    scheduleRows = rows
                    scheduleBranch = Branch.Ready
                    publish()
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Throwable) {
                scheduleBranch = Branch.Error
                publish()
            }
        }
    }

    private fun startTicker() {
        tickerJob?.cancel()
        tickerJob = viewModelScope.launch {
            launch {
                timeChanges.collect {
                    snapshot = time.snapshot()
                    publish()
                    armMinute()
                }
            }
            armMinute()
        }
    }

    private fun armMinute() {
        val previous = minuteJob
        if (!resumed) {
            previous?.cancel()
            minuteJob = null
            return
        }
        val next = viewModelScope.launch {
            delay(millisUntilNextCivilMinute(snapshot))
            if (!isActive || !resumed) return@launch
            snapshot = time.snapshot()
            publish()
            armMinute()
        }
        minuteJob = next
        if (previous != null && previous != next) previous.cancel()
    }

    private fun publish() {
        _state.value = HomeSummaryState(
            snapshot = snapshot,
            alarm = alarmState(),
            schedule = scheduleState(),
        )
    }

    private fun alarmState(): HomeUtilityState<NextHomeAlarm> = when (alarmBranch) {
        Branch.Loading -> HomeUtilityState.Loading
        Branch.Error -> HomeUtilityState.Error
        Branch.Unsupported -> HomeUtilityState.Unsupported
        Branch.Ready -> HomeUtilityState.Ready(nextHomeAlarm(alarmRows, snapshot))
    }

    private fun scheduleState(): HomeUtilityState<UpcomingHomeSchedule> = when (scheduleBranch) {
        Branch.Loading -> HomeUtilityState.Loading
        Branch.Error -> HomeUtilityState.Error
        Branch.Unsupported -> HomeUtilityState.Unsupported
        Branch.Ready -> HomeUtilityState.Ready(upcomingHomeSchedule(scheduleRows, snapshot))
    }

    private enum class Branch { Loading, Ready, Error, Unsupported }
}
