package io.github.tavantuan24.asalife.app

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavDestination
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavHostController
import io.github.tavantuan24.asalife.feature.corner.InventoryViewModel
import io.github.tavantuan24.asalife.feature.quest.QuestsViewModel
import io.github.tavantuan24.asalife.feature.corner.ShopCategory
import io.github.tavantuan24.asalife.feature.corner.ShopViewModel

@Composable
internal fun Wp3Owners(
    container: AppContainer,
    navController: NavHostController,
    destination: NavDestination?,
) {
    val homeEntry = runCatching { navController.getBackStackEntry<Home>() }.getOrNull() ?: return
    val questsViewModel = viewModel<QuestsViewModel>(viewModelStoreOwner = homeEntry, key = "wp3.dailyQuests") {
        dailyQuestsViewModel(container)
    }
    val questSurface = destination?.hasRoute<Home>() == true || destination?.hasRoute<Quests>() == true
    val appLifecycle = LocalLifecycleOwner.current.lifecycle
    DisposableEffect(appLifecycle, questsViewModel, questSurface) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> if (questSurface) questsViewModel.onResume() else questsViewModel.onPause()
                Lifecycle.Event.ON_PAUSE -> questsViewModel.onPause()
                else -> Unit
            }
        }
        appLifecycle.addObserver(observer)
        if (appLifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) {
            if (questSurface) questsViewModel.onResume() else questsViewModel.onPause()
        }
        onDispose { appLifecycle.removeObserver(observer) }
    }
}
@Composable
internal fun LegacyAlias(
    navController: NavHostController,
    container: AppContainer,
    entry: androidx.navigation.NavBackStackEntry,
    code: String,
    onPending: (String) -> Unit,
) {
    val hasHome = runCatching { navController.getBackStackEntry<Home>() }.isSuccess
    LaunchedEffect(entry.id) {
        if (!hasHome) {
            onPending(code)
            navController.navigate(Startup) {
                popUpTo(navController.graph.id) { inclusive = true }
                launchSingleTop = true
            }
            return@LaunchedEffect
        }
        stashLegacyStack(navController)
        if (navController.currentBackStackEntry?.id == entry.id) navController.popBackStack()
        applyPendingAlias(navController, container, code)
    }
}
private const val LEGACY_OPERATION_PREFIX = "wp3.legacy."
internal const val LEGACY_OPERATION_TICK = "wp3.legacy.tick"
private fun stashLegacyOperation(
    navController: NavHostController,
    entry: androidx.navigation.NavBackStackEntry,
    code: String,
) {
    val keys = when (code) {
        "shop" -> listOf(ShopViewModel.KEY_CATEGORY, ShopViewModel.KEY_ITEM, ShopViewModel.KEY_OP)
        "owned" -> listOf(InventoryViewModel.KEY_CATEGORY, InventoryViewModel.KEY_ITEM, InventoryViewModel.KEY_OP)
        else -> return
    }
    val home = runCatching { navController.getBackStackEntry<Home>() }.getOrNull() ?: return
    keys.forEach { key ->
        val value = entry.savedStateHandle.get<String>(key)?.takeIf { it.isNotBlank() } ?: return@forEach
        home.savedStateHandle[LEGACY_OPERATION_PREFIX + key] = value
    }
    home.savedStateHandle[LEGACY_OPERATION_TICK] = (home.savedStateHandle.get<Int>(LEGACY_OPERATION_TICK) ?: 0) + 1
}
private fun stashLegacyStack(navController: NavHostController) {
    navController.currentBackStack.value.forEach { stacked ->
        val code = when {
            stacked.destination.hasRoute<Shop>() -> "shop"
            stacked.destination.hasRoute<Inventory>() -> "owned"
            else -> null
        } ?: return@forEach
        stashLegacyOperation(navController, stacked, code)
    }
}
internal fun NavHostController.takeLegacyOperation(key: String): String? {
    val home = runCatching { getBackStackEntry<Home>() }.getOrNull() ?: return null
    val stored = home.savedStateHandle.get<String>(LEGACY_OPERATION_PREFIX + key) ?: return null
    home.savedStateHandle.remove<String>(LEGACY_OPERATION_PREFIX + key)
    return stored
}
internal fun applyPendingAlias(navController: NavHostController, container: AppContainer, alias: String): Boolean {
    when (alias) {
        "schedule" -> navController.openTab(AppTab.Planner, plannerSection = PlannerSection.Schedule)
        "alarms" -> navController.openTab(AppTab.Planner, plannerSection = PlannerSection.Alarms)
        "shop" -> navController.openTab(AppTab.Corner, cornerSection = CornerSection.Shop)
        "owned" -> navController.openTab(AppTab.Corner, cornerSection = CornerSection.Owned)
        "house" -> navController.openTab(
            AppTab.Corner,
            cornerSection = CornerSection.Owned,
            inventoryCategory = ShopCategory.DECORATION,
        )
        "chat" -> {
            if (container.chatOpens.value == null) {
                container.chatOpens.value = ChatOpenRequest(
                    token = container.timeEnvironment.clock.now().toEpochMilliseconds().let { if (it == 0L) 1L else it },
                    draft = null,
                )
            }
            navController.openTab(AppTab.Today)
        }
        else -> return false
    }
    return true
}
