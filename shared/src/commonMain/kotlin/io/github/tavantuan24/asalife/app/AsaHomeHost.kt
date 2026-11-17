package io.github.tavantuan24.asalife.app

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavHostController
import androidx.navigation.toRoute
import io.github.tavantuan24.asalife.app.theme.AsaV2Theme
import io.github.tavantuan24.asalife.feature.asahome.AsaHomeScreen
import io.github.tavantuan24.asalife.feature.asahome.AsaHomeTab
import io.github.tavantuan24.asalife.feature.asahome.AsaHomeViewModel

/** AsaHome hub destination. Opened from the bottom-bar "Nhà" tab and from the Home "AsaHome" button. */
@Composable
internal fun AsaHomeDestination(
    container: AppContainer,
    navController: NavHostController,
    entry: NavBackStackEntry,
    padding: PaddingValues,
) {
    val feature = container.asaHome
    if (feature == null) {
        navController.popBackStack()
        return
    }
    val route = entry.toRoute<AsaHomeHub>()
    val initialTab = AsaHomeTab.entries.firstOrNull { it.name == route.tab } ?: AsaHomeTab.Houses
    val viewModel = viewModel(viewModelStoreOwner = entry) { AsaHomeViewModel(feature, initialTab) }
    val state by viewModel.state.collectAsStateWithLifecycle()
    // Balance, inventory and placements can change in the room or elsewhere: refresh on every return.
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    DisposableEffect(lifecycle, viewModel) {
        var first = true
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                if (!first) viewModel.refresh()
                first = false
            }
        }
        lifecycle.addObserver(observer)
        onDispose { lifecycle.removeObserver(observer) }
    }
    Box(Modifier.padding(padding).consumeWindowInsets(padding).fillMaxSize()) {
        AsaV2Theme(darkTheme = io.github.tavantuan24.asalife.app.theme.asaDarkTheme()) {
            Surface(color = MaterialTheme.colorScheme.background, modifier = Modifier.fillMaxSize()) {
                AsaHomeScreen(
                    state = state,
                    onBack = { navController.popBackStack() },
                    onTab = viewModel::selectTab,
                    onRetry = viewModel::refresh,
                    onBuyHouse = viewModel::buyHouse,
                    onSelectHouse = viewModel::selectHouse,
                    onSelectRoom = viewModel::selectRoom,
                    onBuyFurniture = viewModel::buyFurniture,
                    onStartProject = viewModel::startProject,
                    onCompleteProject = viewModel::completeProject,
                    onApplyStyle = viewModel::applyStyle,
                    onOpenRoom = container.asaHomeLauncher,
                )
            }
        }
    }
}
