package io.github.tavantuan24.asalife.feature.alarm

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import io.github.tavantuan24.asalife.app.AppContainer
import io.github.tavantuan24.asalife.feature.home.CloseOnBack

@Composable
fun AlarmsRoute(
    container: AppContainer,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val alarms = container.alarmRepository
    val reschedule = container.rescheduleAlarms
    if (alarms == null || reschedule == null) {
        AlarmsScreen(
            state = AlarmsUiState(loading = false),
            onBack = onBack,
            onAdd = {},
            onToggle = { _, _ -> },
            onEdit = {},
            onDelete = {},
            onOpenExactConsent = {},
            onOpenNotificationSettings = {},
            onOpenFullScreenConsent = {},
            onOpenBatterySettings = {},
            modifier = modifier,
        )
        return
    }
    val viewModel = viewModel {
        AlarmsViewModel(
            alarms = alarms,
            reschedule = reschedule,
            permissions = container.alarmPermissions,
            time = container.timeEnvironment,
            scheduler = container.alarmScheduler,
        )
    }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    DisposableEffect(lifecycle, viewModel) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) viewModel.refreshPermissions()
        }
        lifecycle.addObserver(observer)
        onDispose { lifecycle.removeObserver(observer) }
    }
    val state by viewModel.state.collectAsStateWithLifecycle()
    CloseOnBack(enabled = state.page != AlarmPage.LIST) { viewModel.backToList() }
    when (state.page) {
        AlarmPage.LIST -> AlarmsScreen(
            state = state,
            onBack = onBack,
            onAdd = viewModel::startCreate,
            onToggle = viewModel::toggle,
            onEdit = viewModel::startEdit,
            onDelete = viewModel::delete,
            onOpenExactConsent = viewModel::openExactConsent,
            onOpenNotificationSettings = viewModel::openNotificationSettings,
            onOpenFullScreenConsent = viewModel::openFullScreenConsent,
            onOpenBatterySettings = viewModel::openBatterySettings,
            modifier = modifier,
        )
        AlarmPage.EDIT -> AlarmEditScreen(
            draft = state.draft,
            onChange = viewModel::updateDraft,
            onSave = viewModel::save,
            onBack = viewModel::backToList,
            modifier = modifier,
        )
        AlarmPage.EXACT_CONSENT -> ExactAlarmConsentScreen(
            onAllow = viewModel::allowExact,
            onDecline = viewModel::declineExact,
            onBack = viewModel::backToList,
            modifier = modifier,
        )
        AlarmPage.FULL_SCREEN_CONSENT -> FullScreenIntentConsentScreen(
            onAllow = viewModel::allowFullScreen,
            onDecline = viewModel::declineFullScreen,
            onBack = viewModel::backToList,
            modifier = modifier,
        )
    }
}
