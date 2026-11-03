package io.github.tavantuan24.asalife.app

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.RowScope
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.compose.currentStateAsState
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavDestination
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import io.github.tavantuan24.asalife.feature.alarm.AlarmsScreen
import io.github.tavantuan24.asalife.feature.chat.ChatScreen
import io.github.tavantuan24.asalife.feature.home.HomeScreen
import io.github.tavantuan24.asalife.feature.home.HomeViewModel
import io.github.tavantuan24.asalife.feature.inventory.InventoryScreen
import io.github.tavantuan24.asalife.feature.inventory.InventoryViewModel
import io.github.tavantuan24.asalife.feature.quest.QuestsScreen
import io.github.tavantuan24.asalife.feature.quest.QuestsViewModel
import io.github.tavantuan24.asalife.feature.settings.SettingsScreen
import io.github.tavantuan24.asalife.feature.shop.ShopScreen
import io.github.tavantuan24.asalife.feature.shop.ShopViewModel
import io.github.tavantuan24.asalife.resources.Res
import io.github.tavantuan24.asalife.resources.tab_chat
import io.github.tavantuan24.asalife.resources.tab_home
import io.github.tavantuan24.asalife.resources.tab_quests
import io.github.tavantuan24.asalife.resources.tab_shop
import org.jetbrains.compose.resources.stringResource

@Composable
fun AppNavGraph(
    container: AppContainer,
    navController: NavHostController = rememberNavController(),
) {
    val backStackEntry by navController.currentBackStackEntryAsState()
    val destination = backStackEntry?.destination
    val showBottomBar = destination.isTab()
    Scaffold(
        bottomBar = {
            if (showBottomBar) {
                NavigationBar {
                    TabItem(this, navController, destination, Home, stringResource(Res.string.tab_home), "tab_home") { TabGlyph(TabGlyphKind.Home, MaterialTheme.colorScheme.onSurfaceVariant) }
                    TabItem(this, navController, destination, Quests, stringResource(Res.string.tab_quests), "tab_quests") { TabGlyph(TabGlyphKind.Quests, MaterialTheme.colorScheme.onSurfaceVariant) }
                    TabItem(this, navController, destination, Shop, stringResource(Res.string.tab_shop), "tab_shop") { TabGlyph(TabGlyphKind.Shop, MaterialTheme.colorScheme.onSurfaceVariant) }
                    TabItem(this, navController, destination, Chat, stringResource(Res.string.tab_chat), "tab_chat") { TabGlyph(TabGlyphKind.Chat, MaterialTheme.colorScheme.onSurfaceVariant) }
                }
            }
        },
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = Home,
            modifier = Modifier.padding(innerPadding).consumeWindowInsets(innerPadding),
        ) {
            composable<Home> { entry ->
                val viewModel = viewModel(viewModelStoreOwner = entry) {
                    HomeViewModel(
                        repository = container.profileRepository,
                        characterController = container.character,
                        timeChanges = container.timeChanges,
                    )
                }
                val state by viewModel.state.collectAsStateWithLifecycle()
                val character by viewModel.character.collectAsStateWithLifecycle()
                val lifecycle = LocalLifecycleOwner.current.lifecycle
                val lifecycleState by lifecycle.currentStateAsState()
                DisposableEffect(lifecycle, viewModel) {
                    val observer = LifecycleEventObserver { _, event ->
                        when (event) {
                            Lifecycle.Event.ON_RESUME -> viewModel.onResume()
                            Lifecycle.Event.ON_PAUSE -> viewModel.onPause()
                            else -> Unit
                        }
                    }
                    lifecycle.addObserver(observer)
                    if (lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) {
                        viewModel.onResume()
                    }
                    onDispose {
                        lifecycle.removeObserver(observer)
                        viewModel.onPause()
                    }
                }
                HomeScreen(
                    state = state,
                    onRetry = viewModel::retry,
                    onOpenAlarms = { navController.navigate(Alarms) },
                    onOpenSettings = { navController.navigate(Settings) },
                    onOpenInventory = {
                        navController.navigate(Inventory) { launchSingleTop = true }
                    },
                    onTapAsa = viewModel::onTapAsa,
                    character = character,
                    motionAllowed = lifecycleState == Lifecycle.State.RESUMED,
                )
            }
            composable<Quests> { entry ->
                val viewModel = viewModel(viewModelStoreOwner = entry) {
                    QuestsViewModel(
                        profileRepository = container.profileRepository,
                        questRepository = container.questRepository,
                        completeQuest = container.completeQuest,
                        observeWallet = container.observeWallet,
                        localDayObserver = container.localDayObserver,
                        timeChanges = container.timeChanges,
                        character = container.character,
                    )
                }
                val lifecycle = LocalLifecycleOwner.current.lifecycle
                DisposableEffect(lifecycle, viewModel) {
                    val observer = LifecycleEventObserver { _, event ->
                        when (event) {
                            Lifecycle.Event.ON_RESUME -> viewModel.onResume()
                            Lifecycle.Event.ON_PAUSE -> viewModel.onPause()
                            else -> Unit
                        }
                    }
                    lifecycle.addObserver(observer)
                    if (lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) {
                        viewModel.onResume()
                    }
                    onDispose {
                        lifecycle.removeObserver(observer)
                        viewModel.onPause()
                    }
                }
                val state by viewModel.state.collectAsStateWithLifecycle()
                QuestsScreen(
                    state = state,
                    onComplete = viewModel::onComplete,
                    onRetry = viewModel::retry,
                )
            }
            composable<Shop> { entry ->
                val viewModel = viewModel(viewModelStoreOwner = entry) {
                    ShopViewModel(
                        profileRepository = container.profileRepository,
                        shopRepository = container.shopRepository,
                        purchaseItem = container.purchaseItem,
                        equipItem = container.equipItem,
                        observeWallet = container.observeWallet,
                        savedStateHandle = entry.savedStateHandle,
                        character = container.character,
                    )
                }
                val state by viewModel.state.collectAsStateWithLifecycle()
                ShopScreen(
                    state = state,
                    onBuy = viewModel::buy,
                    onEquip = viewModel::equip,
                    onRetry = viewModel::retry,
                    onOpenInventory = {
                        navController.navigate(Inventory) { launchSingleTop = true }
                    },
                    onSelectCategory = viewModel::selectCategory,
                )
            }
            composable<Inventory> { entry ->
                val viewModel = viewModel(viewModelStoreOwner = entry) {
                    InventoryViewModel(
                        profileRepository = container.profileRepository,
                        shopRepository = container.shopRepository,
                        equipItem = container.equipItem,
                        consumeItem = container.consumeItem,
                        characterController = container.character,
                        timeChanges = container.timeChanges,
                        savedStateHandle = entry.savedStateHandle,
                    )
                }
                val lifecycle = LocalLifecycleOwner.current.lifecycle
                val lifecycleState by lifecycle.currentStateAsState()
                DisposableEffect(lifecycle, viewModel) {
                    val observer = LifecycleEventObserver { _, event ->
                        when (event) {
                            Lifecycle.Event.ON_RESUME -> viewModel.onResume()
                            Lifecycle.Event.ON_PAUSE -> viewModel.onPause()
                            else -> Unit
                        }
                    }
                    lifecycle.addObserver(observer)
                    if (lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) {
                        viewModel.onResume()
                    }
                    onDispose {
                        lifecycle.removeObserver(observer)
                        viewModel.onPause()
                    }
                }
                val state by viewModel.state.collectAsStateWithLifecycle()
                val character by viewModel.character.collectAsStateWithLifecycle()
                InventoryScreen(
                    state = state,
                    character = character,
                    onConsume = viewModel::consume,
                    onEquip = viewModel::equip,
                    onRetry = viewModel::retry,
                    onTapAsa = viewModel::onTapAsa,
                    onSelectCategory = viewModel::selectCategory,
                    onBack = { navController.popBackStack() },
                    motionAllowed = lifecycleState == Lifecycle.State.RESUMED,
                )
            }
            composable<Chat> { ChatScreen() }
            composable<Alarms> { AlarmsScreen(onBack = { navController.popBackStack() }) }
            composable<Settings> { SettingsScreen(onBack = { navController.popBackStack() }) }
        }
    }
}

private fun NavDestination?.isTab(): Boolean =
    this?.hasRoute<Home>() == true ||
        this?.hasRoute<Quests>() == true ||
        this?.hasRoute<Shop>() == true ||
        this?.hasRoute<Chat>() == true

@Composable
private fun <T : Any> TabItem(
    rowScope: RowScope,
    navController: NavHostController,
    destination: NavDestination?,
    route: T,
    label: String,
    testTag: String,
    icon: @Composable () -> Unit,
) {
    val selected = when (route) {
        is Home -> destination?.hasRoute<Home>() == true
        is Quests -> destination?.hasRoute<Quests>() == true
        is Shop -> destination?.hasRoute<Shop>() == true
        is Chat -> destination?.hasRoute<Chat>() == true
        else -> false
    }
    with(rowScope) {
        NavigationBarItem(
        modifier = Modifier.testTag(testTag),
        selected = selected,
        onClick = {
            navController.navigate(route) {
                popUpTo(navController.graph.findStartDestination().id) {
                    saveState = true
                }
                launchSingleTop = true
                restoreState = true
            }
        },
        icon = icon,
        label = { Text(label) },
        alwaysShowLabel = true,
        )
    }
}

private enum class TabGlyphKind { Home, Quests, Shop, Chat }

@Composable
private fun TabGlyph(kind: TabGlyphKind, color: Color) {
    Canvas(Modifier.size(24.dp)) {
        when (kind) {
            TabGlyphKind.Home -> {
                drawLine(color, Offset(size.width * 0.2f, size.height * 0.48f), Offset(size.width * 0.5f, size.height * 0.22f), strokeWidth = 4f)
                drawLine(color, Offset(size.width * 0.5f, size.height * 0.22f), Offset(size.width * 0.8f, size.height * 0.48f), strokeWidth = 4f)
                drawRoundRect(
                    color = color,
                    topLeft = Offset(size.width * 0.28f, size.height * 0.48f),
                    size = Size(size.width * 0.44f, size.height * 0.34f),
                    cornerRadius = CornerRadius(4f, 4f),
                    style = Stroke(width = 4f),
                )
            }
            TabGlyphKind.Quests -> {
                drawRoundRect(
                    color = color,
                    topLeft = Offset(size.width * 0.22f, size.height * 0.18f),
                    size = Size(size.width * 0.56f, size.height * 0.64f),
                    cornerRadius = CornerRadius(4f, 4f),
                    style = Stroke(width = 4f),
                )
                drawLine(color, Offset(size.width * 0.34f, size.height * 0.4f), Offset(size.width * 0.66f, size.height * 0.4f), strokeWidth = 3f)
                drawLine(color, Offset(size.width * 0.34f, size.height * 0.58f), Offset(size.width * 0.58f, size.height * 0.58f), strokeWidth = 3f)
            }
            TabGlyphKind.Shop -> {
                drawRoundRect(
                    color = color,
                    topLeft = Offset(size.width * 0.22f, size.height * 0.38f),
                    size = Size(size.width * 0.56f, size.height * 0.4f),
                    cornerRadius = CornerRadius(6f, 6f),
                    style = Stroke(width = 4f),
                )
                drawLine(color, Offset(size.width * 0.32f, size.height * 0.38f), Offset(size.width * 0.38f, size.height * 0.22f), strokeWidth = 4f)
                drawLine(color, Offset(size.width * 0.38f, size.height * 0.22f), Offset(size.width * 0.62f, size.height * 0.22f), strokeWidth = 4f)
                drawLine(color, Offset(size.width * 0.62f, size.height * 0.22f), Offset(size.width * 0.68f, size.height * 0.38f), strokeWidth = 4f)
            }
            TabGlyphKind.Chat -> {
                drawRoundRect(
                    color = color,
                    topLeft = Offset(size.width * 0.16f, size.height * 0.2f),
                    size = Size(size.width * 0.68f, size.height * 0.46f),
                    cornerRadius = CornerRadius(10f, 10f),
                    style = Stroke(width = 4f),
                )
                drawLine(color, Offset(size.width * 0.32f, size.height * 0.66f), Offset(size.width * 0.28f, size.height * 0.82f), strokeWidth = 4f)
            }
        }
    }
}
