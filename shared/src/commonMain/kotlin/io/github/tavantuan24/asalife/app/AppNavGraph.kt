package io.github.tavantuan24.asalife.app

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.compose.currentStateAsState
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavDestination
import androidx.navigation.NavBackStackEntry
import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.core.tween
import io.github.tavantuan24.asalife.app.components.AsaMotionSpec
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import io.github.tavantuan24.asalife.domain.overlay.BubbleRoutes
import io.github.tavantuan24.asalife.feature.home.ChatActionCallbacks
import io.github.tavantuan24.asalife.feature.overlay.FloatingAsaConsentViewModel
import io.github.tavantuan24.asalife.feature.overlay.FloatingAsaViewModel
import io.github.tavantuan24.asalife.platform.OverlayPermissionResult
import io.github.tavantuan24.asalife.feature.overlay.OverlayConsentScreen
import io.github.tavantuan24.asalife.feature.chat.ChatViewModel
import io.github.tavantuan24.asalife.feature.chat.HomeChatViewModelKey
import io.github.tavantuan24.asalife.feature.home.HomeScreen
import io.github.tavantuan24.asalife.platform.CharacterRenderMode
import io.github.tavantuan24.asalife.platform.Live2DHomeRequest
import io.github.tavantuan24.asalife.feature.home.HomeViewModel
import io.github.tavantuan24.asalife.feature.quest.QuestsScreen
import io.github.tavantuan24.asalife.feature.quest.QuestsViewModel
import io.github.tavantuan24.asalife.feature.settings.AmiVoiceChoice
import io.github.tavantuan24.asalife.feature.settings.SettingsScreen
import io.github.tavantuan24.asalife.feature.settings.SettingsViewModel
import io.github.tavantuan24.asalife.feature.settings.SettingsChatState
import io.github.tavantuan24.asalife.app.theme.AsaV2Theme
import io.github.tavantuan24.asalife.feature.onboarding.StartDestination
import io.github.tavantuan24.asalife.feature.onboarding.StartupScreen
import io.github.tavantuan24.asalife.feature.onboarding.StartupViewModel
import io.github.tavantuan24.asalife.feature.onboarding.WelcomeScreen
import io.github.tavantuan24.asalife.feature.onboarding.WelcomeViewModel
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.first
import io.github.tavantuan24.asalife.resources.retry
import io.github.tavantuan24.asalife.app.components.CloseOnBack

@Composable
fun AppNavGraph(
    container: AppContainer,
    navController: NavHostController = rememberNavController(),
) {
    val backStackEntry by navController.currentBackStackEntryAsState()
    val destination = backStackEntry?.destination
    val selectedTab = destination.toAppTab()
    val overlayRoute by container.overlayRoutes.collectAsStateWithLifecycle()
    val chatRequest by container.chatOpens.collectAsStateWithLifecycle()
    var pendingAlias by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf<String?>(null) }
    val rootLifecycle = backStackEntry?.lifecycle ?: LocalLifecycleOwner.current.lifecycle
    val rootState by rootLifecycle.currentStateAsState()
    // Every new activity starts Home's Live2D again unless its stage was kept; a kept stage
    // reports ready on the first frame, so the cover then leaves at once.
    val launchCover = androidx.compose.runtime.remember(container) {
        LaunchCoverState(needed = container.characterRenderer.isAvailable())
    }
    // Outfit changed in Cửa hàng while Live2D shows on Home: its model loads in a pop-up over everything.
    var outfitLoad by androidx.compose.runtime.remember { mutableStateOf<io.github.tavantuan24.asalife.feature.corner.OutfitLoad?>(null) }
    Wp3Owners(container, navController, destination)
    LaunchedEffect(overlayRoute, chatRequest, backStackEntry?.id, pendingAlias) {
        val homeReady = runCatching { navController.getBackStackEntry<Home>() }.isSuccess
        if (!homeReady) return@LaunchedEffect
        pendingAlias?.let { alias ->
            if (applyPendingAlias(navController, container, alias)) pendingAlias = null
        }
        val route = container.overlayRoutes.value
        if (route != null) {
            val handled = when (route) {
                BubbleRoutes.HOME -> {
                    navController.openTab(AppTab.Today)
                    true
                }
                BubbleRoutes.QUESTS -> {
                    navController.openTab(AppTab.SmallTasks)
                    true
                }
                BubbleRoutes.ALARMS -> {
                    navController.openTab(AppTab.Planner, plannerSection = PlannerSection.Alarms)
                    true
                }
                BubbleRoutes.SCHEDULE -> {
                    navController.openTab(AppTab.Planner, plannerSection = PlannerSection.Schedule)
                    true
                }
                else -> false
            }
            if (handled && container.overlayRoutes.value == route) {
                container.overlayRoutes.value = null
            }
        }
        if (container.chatOpens.value != null) {
            val onHome = navController.currentBackStackEntry?.destination?.hasRoute<Home>() == true
            if (!onHome) navController.openTab(AppTab.Today)
        }
    }
    CloseOnBack(
        enabled = selectedTab != null && selectedTab != AppTab.Today && rootState == Lifecycle.State.RESUMED,
    ) { navController.openTab(AppTab.Today) }
    Box(Modifier.fillMaxSize()) {
    Scaffold(
        // TalkBack stays on the launch screen until the app under it is ready.
        modifier = if (launchCover.showing) Modifier.clearAndSetSemantics { } else Modifier,
        bottomBar = {
            if (selectedTab != null) {
                AsaV2Theme(darkTheme = io.github.tavantuan24.asalife.app.theme.asaDarkTheme()) {
                    AsaBottomBar(selected = selectedTab, onSelect = { navController.openTab(it) })
                }
            }
        },
    ) { innerPadding ->
        val motionOn = io.github.tavantuan24.asalife.app.components.rememberMotionOn()
        NavHost(
            navController = navController,
            startDestination = Startup,
            modifier = Modifier.fillMaxSize().testTag("app_nav_host"),
            enterTransition = { asaEnter(motionOn, pop = false) },
            exitTransition = { asaExit(motionOn, pop = false) },
            popEnterTransition = { asaEnter(motionOn, pop = true) },
            popExitTransition = { asaExit(motionOn, pop = true) },
        ) {
            composable<Startup> {
                val viewModel = viewModel { StartupViewModel(container.profileRepository, container.settingsRepository) }
                val startDestination by viewModel.destination.collectAsStateWithLifecycle()
                var routed by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(false) }
                LaunchedEffect(startDestination) {
                    // A read error needs its Thử lại button, not the launch screen over it.
                    if (startDestination == StartDestination.Error) launchCover.dismiss()
                    if (routed) return@LaunchedEffect
                    if (startDestination != StartDestination.Home && startDestination != StartDestination.Onboarding) return@LaunchedEffect
                    routed = true
                    val route = if (startDestination == StartDestination.Onboarding) Onboarding else Home
                    navController.navigate(route) {
                        popUpTo(Startup) { inclusive = true }
                        launchSingleTop = true
                    }
                }
                AsaV2Theme(darkTheme = io.github.tavantuan24.asalife.app.theme.asaDarkTheme()) {
                    StartupScreen(
                        destination = startDestination,
                        onRetry = viewModel::retry,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            }
            composable<Onboarding> { entry ->
                val viewModel = viewModel(viewModelStoreOwner = entry) {
                    WelcomeViewModel(
                        profiles = container.profileRepository,
                        settings = container.settingsRepository,
                        savedState = entry.savedStateHandle,
                    )
                }
                val state by viewModel.state.collectAsStateWithLifecycle()
                var leftWelcome by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(false) }
                LaunchedEffect(state.completed) {
                    if (!state.completed || leftWelcome) return@LaunchedEffect
                    leftWelcome = true
                    navController.navigate(Home) {
                        popUpTo(Onboarding) { inclusive = true }
                        launchSingleTop = true
                    }
                }
                AsaV2Theme(darkTheme = io.github.tavantuan24.asalife.app.theme.asaDarkTheme()) {
                    WelcomeScreen(
                        state = state,
                        onExpandName = viewModel::expandName,
                        onCollapseName = viewModel::collapseName,
                        onNameChange = viewModel::onNameChange,
                        onContinue = viewModel::continueToApp,
                        onContinueWithoutName = viewModel::continueWithoutName,
                        onRetryInitialization = viewModel::retryInitialization,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            }
            composable<ProfileWizard> { entry ->
                ProfileEditorDestination(
                    container = container,
                    savedState = entry.savedStateHandle,
                    onFinished = { navController.popBackStack() },
                    onBack = { navController.popBackStack() },
                )
            }
            composable<AsaMemory> {
                val memoryViewModel = viewModel {
                    io.github.tavantuan24.asalife.feature.settings.AsaMemoryViewModel(
                        container.chatMemoryStore,
                        clock = { kotlin.time.Clock.System.now().toEpochMilliseconds() },
                    )
                }
                val memoryState by memoryViewModel.state.collectAsStateWithLifecycle()
                io.github.tavantuan24.asalife.feature.settings.AsaMemoryScreen(
                    state = memoryState,
                    onBack = { navController.popBackStack() },
                    onEdit = memoryViewModel::edit,
                    onDelete = memoryViewModel::delete,
                    onClearAll = memoryViewModel::clearAll,
                    modifier = Modifier.fillMaxSize(),
                )
            }
            composable<ProfileEditor> { entry ->
                ProfileEditorDestination(
                    container = container,
                    savedState = entry.savedStateHandle,
                    onFinished = { navController.popBackStack() },
                    onBack = { navController.popBackStack() },
                )
            }
            composable<Home> { entry ->
                val viewModel = viewModel(viewModelStoreOwner = entry) {
                    HomeViewModel(
                        repository = container.profileRepository,
                        characterController = container.character,
                        timeChanges = container.timeChanges,
                        sounds = container.soundPlayer,
                        settings = container.settingsRepository,
                        quests = container.questRepository,
                        dayObserver = container.localDayObserver,
                    )
                }
                val state by viewModel.state.collectAsStateWithLifecycle()
                val todayTasks by viewModel.tasks.collectAsStateWithLifecycle()
                val character by viewModel.character.collectAsStateWithLifecycle()
                val renderMode by viewModel.renderMode.collectAsStateWithLifecycle()
                val live2dFailed by viewModel.live2dFailed.collectAsStateWithLifecycle()
                val chatLaunch by container.chatOpens.collectAsStateWithLifecycle()
                val chatViewModel: ChatViewModel = viewModel(
                    viewModelStoreOwner = entry,
                    key = HomeChatViewModelKey,
                ) {
                    container.createChatViewModel()
                }
                val chatState by chatViewModel.state.collectAsStateWithLifecycle()
                val live2dAvailable = androidx.compose.runtime.remember(container) {
                    container.characterRenderer.isAvailable()
                }
                var live2dOnHome by androidx.compose.runtime.remember { mutableStateOf(false) }
                val homeLoaded = state is io.github.tavantuan24.asalife.feature.home.HomeUiState.Content
                val homeFailed = state is io.github.tavantuan24.asalife.feature.home.HomeUiState.Error
                LaunchedEffect(homeLoaded, homeFailed, live2dOnHome) {
                    if (!launchCover.showing || !(homeLoaded || homeFailed)) return@LaunchedEffect
                    // Home decides Live2D or sprite while laying out; give it two frames to start the stage.
                    // Sprite Asa, or Live2D turned off mid-load: nothing left to wait for.
                    repeat(2) { androidx.compose.runtime.withFrameNanos { } }
                    if (homeFailed || !live2dOnHome) launchCover.dismiss()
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
                // Auto-read stops when Asa's chat is no longer on screen.
                DisposableEffect(lifecycle, chatViewModel) {
                    val observer = LifecycleEventObserver { _, event ->
                        if (event == Lifecycle.Event.ON_STOP) chatViewModel.stopSpeech()
                    }
                    lifecycle.addObserver(observer)
                    onDispose {
                        lifecycle.removeObserver(observer)
                        chatViewModel.stopSpeech()
                    }
                }
                // Home draws behind the status bar; the tab bar and side bars stay padded out.
                val layoutDirection = LocalLayoutDirection.current
                val homePadding = PaddingValues(
                    start = innerPadding.calculateStartPadding(layoutDirection),
                    end = innerPadding.calculateEndPadding(layoutDirection),
                    bottom = innerPadding.calculateBottomPadding(),
                )
                Box(Modifier.padding(homePadding).consumeWindowInsets(homePadding).fillMaxSize()) {
                AsaV2Theme(darkTheme = io.github.tavantuan24.asalife.app.theme.asaDarkTheme()) {
                HomeScreen(
                    state = state,
                    onRetry = viewModel::retry,
                    onOpenSettings = { navController.navigate(Settings) },
                    onTapAsa = viewModel::onTapAsa,
                    onTapAsaLive2d = viewModel::onTapAsaLive2d,
                    character = character,
                    motionAllowed = lifecycleState == Lifecycle.State.RESUMED,
                    modifier = Modifier.fillMaxSize(),
                    characterRenderMode = renderMode,
                    live2dAvailable = live2dAvailable,
                    live2dFailed = live2dFailed,
                    onLive2dFailed = viewModel::markLive2dFailed,
                    live2dContent = { motionAllowed, onTap, onFailed ->
                        DisposableEffect(Unit) {
                            live2dOnHome = true
                            onDispose { live2dOnHome = false }
                        }
                        container.live2dHome(
                            Live2DHomeRequest(
                                motionAllowed = motionAllowed,
                                onTap = onTap,
                                onFailed = {
                                    launchCover.dismiss()
                                    onFailed()
                                },
                                outfitAssetKey = (state as? io.github.tavantuan24.asalife.feature.home.HomeUiState.Content)?.equippedOutfitAssetKey,
                                onProgress = if (launchCover.showing) launchCover::report else null,
                                reaction = chatState.reaction,
                            ),
                        )
                    },
                    chatState = chatState,
                    onChatDraftChange = chatViewModel::onDraftChange,
                    onChatSend = chatViewModel::send,
                    onChatRetry = chatViewModel::retry,
                    onChatSpeak = chatViewModel::speak,
                    onChatStopSpeech = chatViewModel::stopSpeech,
                    chatActions = ChatActionCallbacks(
                        onConfirm = chatViewModel::confirmAction,
                        onDismiss = chatViewModel::dismissAction,
                        onUndoMemory = chatViewModel::undoMemory,
                        onEdit = { id ->
                            when (val action = chatState.lines.firstOrNull { it.id == id }?.action) {
                                is io.github.tavantuan24.asalife.domain.chat.ChatAlarmAction -> {
                                    container.chatAlarmEdits.value = action
                                    navController.openTab(AppTab.Planner, plannerSection = PlannerSection.Alarms)
                                }
                                is io.github.tavantuan24.asalife.domain.chat.ChatScheduleAction -> {
                                    container.chatScheduleEdits.value = action
                                    navController.openTab(AppTab.Planner, plannerSection = PlannerSection.Schedule)
                                }
                                null -> Unit
                            }
                        },
                    ),
                    chatLaunchToken = chatLaunch?.token ?: 0L,
                    onChatLaunch = {
                        chatViewModel.applyNudgeDraft(container.chatOpens.value?.draft)
                        container.chatOpens.value = null
                    },
                    tasks = todayTasks,
                    onOpenTasks = { navController.openTab(AppTab.SmallTasks) },
                    onOpenCorner = { navController.openTab(AppTab.Corner) },
                )
                }
                }
            }
            composable<Quests> {
                val owner = navController.getBackStackEntry<Home>()
                val viewModel = viewModel<QuestsViewModel>(viewModelStoreOwner = owner, key = "wp3.dailyQuests") {
                    dailyQuestsViewModel(container)
                }
                val state by viewModel.state.collectAsStateWithLifecycle()
                val focusViewModel = container.focus?.let { controller ->
                    viewModel(viewModelStoreOwner = owner, key = "focus") { io.github.tavantuan24.asalife.feature.focus.FocusViewModel(controller, container.notificationConsent) }
                }
                val focusState = focusViewModel?.state?.collectAsStateWithLifecycle()?.value
                Box(Modifier.padding(innerPadding).consumeWindowInsets(innerPadding).fillMaxSize()) {
                    AsaV2Theme(darkTheme = io.github.tavantuan24.asalife.app.theme.asaDarkTheme()) {
                        QuestsScreen(
                            state = state,
                            onComplete = viewModel::onComplete,
                            onRetry = viewModel::retry,
                            onSaveGoal = viewModel::onSaveGoal,
                            focus = focusState,
                            onFocus = { focusViewModel?.onAction(it) },
                        )
                    }
                }
            }
            composable<Planner> { entry ->
                PlannerDestination(container, navController, entry, innerPadding)
            }
            composable<AsaCorner> { entry ->
                CornerDestination(container, navController, entry, innerPadding) { outfitLoad = it }
            }
            composable<Shop> { entry ->
                LegacyAlias(navController, container, entry, "shop") { pendingAlias = it }
            }
            composable<Inventory> { entry ->
                LegacyAlias(navController, container, entry, "owned") { pendingAlias = it }
            }
            composable<Schedule> { entry ->
                LegacyAlias(navController, container, entry, "schedule") { pendingAlias = it }
            }
            composable<House> { entry ->
                LegacyAlias(navController, container, entry, "house") { pendingAlias = it }
            }
            composable<Chat> { entry ->
                LegacyAlias(navController, container, entry, "chat") { pendingAlias = it }
            }
            composable<Alarms> { entry ->
                LegacyAlias(navController, container, entry, "alarms") { pendingAlias = it }
            }
            composable<Settings> { entry ->
                TabContent(innerPadding) {
                val repository = container.settingsRepository
                val preferences = container.overlayPreferences
                val homeEntry = runCatching { navController.getBackStackEntry<Home>() }.getOrNull()
                val chatViewModel = if (homeEntry == null) {
                    null
                } else {
                    viewModel<ChatViewModel>(viewModelStoreOwner = homeEntry, key = HomeChatViewModelKey) {
                        container.createChatViewModel()
                    }
                }
                val chatState = if (chatViewModel == null) {
                    null
                } else {
                    chatViewModel.state.collectAsStateWithLifecycle().value
                }
                val floatingViewModel = if (preferences == null) {
                    null
                } else {
                    viewModel(viewModelStoreOwner = entry) {
                        FloatingAsaViewModel(
                            profiles = container.profileRepository,
                            preferences = preferences,
                            overlay = container.overlayController,
                            permissions = container.overlayPermissions,
                        )
                    }
                }
                val floatingState = if (floatingViewModel == null) {
                    null
                } else {
                    floatingViewModel.state.collectAsStateWithLifecycle().value
                }
                LaunchedEffect(floatingViewModel) {
                    floatingViewModel?.openConsent?.collect {
                        navController.navigate(OverlayConsent) { launchSingleTop = true }
                    }
                }
                val lifecycleOwner = LocalLifecycleOwner.current
                DisposableEffect(lifecycleOwner, floatingViewModel) {
                    val observer = LifecycleEventObserver { _, event ->
                        if (event == Lifecycle.Event.ON_RESUME) floatingViewModel?.onResume()
                    }
                    lifecycleOwner.lifecycle.addObserver(observer)
                    onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
                }
                val live2dAvailable = androidx.compose.runtime.remember(container) {
                    container.characterRenderer.isAvailable()
                }
                val live2dModelName = container.characterRenderer.preferredModel()?.displayName
                val amiSettings = container.amiVoice
                val amiState = if (amiSettings == null) {
                    null
                } else {
                    amiSettings.state.collectAsStateWithLifecycle().value
                }
                val chatSettings = chatState?.let { state ->
                    SettingsChatState(
                        autoRead = state.autoRead,
                        onlineAvailable = state.onlineAvailable,
                        shareProfile = state.shareProfile,
                        deleteOutcome = state.deleteOutcome,
                        preferencesStatus = state.preferencesStatus,
                        reportable = io.github.tavantuan24.asalife.feature.settings.reportableReplies(state.lines),
                        reportNotice = state.notice?.takeIf {
                            it == io.github.tavantuan24.asalife.feature.chat.ChatNotice.REPORTED ||
                                it == io.github.tavantuan24.asalife.feature.chat.ChatNotice.REPORT_FAILED
                        },
                    )
                }
                val chatSettingsCallbacks = SettingsChatCallbacks(
                    onAutoRead = { enabled -> chatViewModel?.setAutoRead(enabled) },
                    onDelete = { chatViewModel?.deleteHistory() },
                    onShareProfile = { on -> chatViewModel?.setShareProfile(on) },
                    onRetryPreferences = { chatViewModel?.retryChatPreferences() },
                    onReport = { id -> chatViewModel?.report(id) },
                )
                AsaV2Theme(darkTheme = io.github.tavantuan24.asalife.app.theme.asaDarkTheme()) {
                if (repository == null) {
                    SettingsScreen(
                        soundEnabled = true,
                        onSoundChange = {},
                        onBack = { navController.popBackStack() },
                        floating = floatingState,
                        onFloatingChange = { enabled -> floatingViewModel?.onToggle(enabled) },
                        onBubbleSize = { size -> floatingViewModel?.setSize(size) },
                        characterRenderMode = io.github.tavantuan24.asalife.platform.CharacterRenderMode.SPRITE,
                        live2dModelName = live2dModelName,
                        live2dAvailable = live2dAvailable,
                        chat = chatSettings,
                        onPersonalityChange = null,
                        onChatAutoRead = chatSettingsCallbacks.onAutoRead,
                        onChatDeleteHistory = chatSettingsCallbacks.onDelete,
                        onChatShareProfile = chatSettingsCallbacks.onShareProfile,
                        onChatRetryPreferences = chatSettingsCallbacks.onRetryPreferences,
                        onChatReport = chatSettingsCallbacks.onReport,
                        appVersion = container.appVersion,
                        wallpaperSettings = container.wallpaperSettings,
                        ami = amiState,
                        onAmiWifiOnly = { enabled -> amiSettings?.setWifiOnly(enabled) },
                        onAmiDownload = { amiSettings?.startDownload() },
                        onAmiPause = { amiSettings?.pauseDownload() },
                        onAmiResume = { amiSettings?.resumeDownload() },
                        onAmiCancel = { amiSettings?.cancelDownload() },
                        onAmiDelete = { amiSettings?.deletePack() },
                        onAmiVoice = { choice: AmiVoiceChoice -> amiSettings?.selectVoice(choice) },
                        onAmiSource = { template -> amiSettings?.setSourceTemplate(template) },
                        onAmiBenchmark = { amiSettings?.benchmark() },
                        onAmiPreload = { amiSettings?.preload() },
                        onAmiQuality = { amiSettings?.selectQuality(it) },
                        onAmiFastDownload = { amiSettings?.startFastDownload() },
                        onAmiFastCancel = { amiSettings?.cancelFastDownload() },
                        onAmiFastDelete = { amiSettings?.deleteFastPack() },
                    )
                } else {
                    val viewModel = viewModel(viewModelStoreOwner = entry) {
                        SettingsViewModel(
                            container.profileRepository,
                            repository,
                            container.soundGate,
                            container.nudgeSettings,
                            container.scheduleReminders,
                            container.scheduleNow,
                        )
                    }
                    val soundEnabled by viewModel.soundEnabled.collectAsStateWithLifecycle()
                    val characterMode by viewModel.renderMode.collectAsStateWithLifecycle()
                    val nudgesEnabled by viewModel.nudgesEnabled.collectAsStateWithLifecycle()
                    val nudgeDenied by viewModel.nudgeDenied.collectAsStateWithLifecycle()
                    val nudgeFrequency by viewModel.nudgeFrequency.collectAsStateWithLifecycle()
                    val personality by viewModel.personality.collectAsStateWithLifecycle()
                    val personalityCustom by viewModel.personalityCustom.collectAsStateWithLifecycle()
                    val scheduleReminder by viewModel.scheduleReminder.collectAsStateWithLifecycle()
                    val scheduleNow by viewModel.scheduleNow.collectAsStateWithLifecycle()
                    val themeChoice by viewModel.themeChoice.collectAsStateWithLifecycle()
                    val displayName by viewModel.displayName.collectAsStateWithLifecycle()
                    val saveFailed by viewModel.saveFailed.collectAsStateWithLifecycle()
                    SettingsScreen(
                        soundEnabled = soundEnabled,
                        onSoundChange = viewModel::setSound,
                        onBack = { navController.popBackStack() },
                        floating = floatingState,
                        onFloatingChange = { enabled -> floatingViewModel?.onToggle(enabled) },
                        onBubbleSize = { size -> floatingViewModel?.setSize(size) },
                        characterRenderMode = characterMode,
                        live2dModelName = live2dModelName,
                        live2dAvailable = live2dAvailable,
                        onCharacterRenderMode = viewModel::setCharacterRenderMode,
                        chat = chatSettings,
                        personality = personality,
                        personalityCustom = personalityCustom,
                        onPersonalityChange = viewModel::setPersonality,
                        onPersonalityCustomSave = viewModel::setPersonalityCustom,
                        onChatAutoRead = chatSettingsCallbacks.onAutoRead,
                        onChatDeleteHistory = chatSettingsCallbacks.onDelete,
                        onChatShareProfile = chatSettingsCallbacks.onShareProfile,
                        onChatRetryPreferences = chatSettingsCallbacks.onRetryPreferences,
                        onChatReport = chatSettingsCallbacks.onReport,
                        showProfile = true,
                        displayName = displayName,
                        onOpenProfile = {
                            navController.navigate(ProfileEditor) {
                                launchSingleTop = true
                            }
                        },
                        onOpenMemory = {
                            navController.navigate(AsaMemory) {
                                launchSingleTop = true
                            }
                        },
                        nudgesEnabled = nudgesEnabled,
                        onNudgesChange = viewModel::setNudges,
                        nudgePermissionDenied = nudgeDenied,
                        nudgeFrequency = nudgeFrequency,
                        onNudgeFrequency = viewModel::setNudgeFrequency,
                        scheduleReminder = scheduleReminder,
                        onScheduleReminder = viewModel::setScheduleReminder,
                        scheduleNow = scheduleNow,
                        onScheduleNow = viewModel::setScheduleNow,
                        themeChoice = themeChoice,
                        onThemeChoice = viewModel::setThemeChoice,
                        saveFailed = saveFailed,
                        appVersion = container.appVersion,
                        wallpaperSettings = container.wallpaperSettings,
                        ami = amiState,
                        onAmiWifiOnly = { enabled -> amiSettings?.setWifiOnly(enabled) },
                        onAmiDownload = { amiSettings?.startDownload() },
                        onAmiPause = { amiSettings?.pauseDownload() },
                        onAmiResume = { amiSettings?.resumeDownload() },
                        onAmiCancel = { amiSettings?.cancelDownload() },
                        onAmiDelete = { amiSettings?.deletePack() },
                        onAmiVoice = { choice: AmiVoiceChoice -> amiSettings?.selectVoice(choice) },
                        onAmiSource = { template -> amiSettings?.setSourceTemplate(template) },
                        onAmiBenchmark = { amiSettings?.benchmark() },
                        onAmiPreload = { amiSettings?.preload() },
                        onAmiQuality = { amiSettings?.selectQuality(it) },
                        onAmiFastDownload = { amiSettings?.startFastDownload() },
                        onAmiFastCancel = { amiSettings?.cancelFastDownload() },
                        onAmiFastDelete = { amiSettings?.deleteFastPack() },
                    )
                }
                }
                }
            }
            composable<OverlayConsent> { entry ->
                TabContent(innerPadding) {
                val preferences = container.overlayPreferences
                val settingsEntry = runCatching { navController.getBackStackEntry<Settings>() }.getOrNull()
                val floatingViewModel = if (settingsEntry == null || preferences == null) {
                    null
                } else {
                    viewModel(viewModelStoreOwner = settingsEntry) {
                        FloatingAsaViewModel(
                            profiles = container.profileRepository,
                            preferences = preferences,
                            overlay = container.overlayController,
                            permissions = container.overlayPermissions,
                        )
                    }
                }
                val consent = viewModel(viewModelStoreOwner = entry) {
                    FloatingAsaConsentViewModel(container.overlayPermissions)
                }
                LaunchedEffect(consent) {
                    consent.result.collect { result ->
                        if (result != null && navController.currentBackStackEntry == entry) {
                            floatingViewModel?.onConsentResult(result)
                            navController.popBackStack()
                        }
                    }
                }
                AsaV2Theme(darkTheme = io.github.tavantuan24.asalife.app.theme.asaDarkTheme()) {
                    val chosenSize = floatingViewModel?.state?.collectAsStateWithLifecycle()?.value?.size
                    OverlayConsentScreen(
                        size = chosenSize ?: io.github.tavantuan24.asalife.domain.overlay.BubbleSize.M,
                        onAllow = consent::requestPermission,
                        onLater = {
                            floatingViewModel?.onConsentResult(OverlayPermissionResult.DENIED)
                            navController.popBackStack()
                        },
                        onBack = { navController.popBackStack() },
                    )
                }
                }
            }
        }
    }
    outfitLoad?.let { load ->
        OutfitLoadingHost(
            container = container,
            load = load,
            onClose = { goHome ->
                outfitLoad = null
                if (goHome) navController.openTab(AppTab.Today)
            },
        )
    }
    // Only Home waits for Asa; a first screen anywhere else (welcome, a deep link) shows at once.
    LaunchedEffect(destination, launchCover.showing) {
        if (destination != null && !destination.hasRoute<Startup>() && !destination.hasRoute<Home>()) launchCover.dismiss()
    }
    AsaV2Theme(darkTheme = io.github.tavantuan24.asalife.app.theme.asaDarkTheme()) {
        LaunchCoverHost(launchCover)
    }
    }
}
/**
 * Tab to tab: a quick fade with a small nudge toward the tab's side of the bar. Into a screen
 * (Cài đặt, an editor): it slides in from the right, and Back slides it out again.
 */
private fun AnimatedContentTransitionScope<NavBackStackEntry>.asaEnter(motionOn: Boolean, pop: Boolean): EnterTransition {
    if (!motionOn) return EnterTransition.None
    val from = initialState.destination.toAppTab()
    val to = targetState.destination.toAppTab()
    val fade = fadeIn(tween(AsaMotionSpec.STANDARD, easing = AsaMotionSpec.Easing))
    return when {
        initialState.destination.hasRoute<Startup>() -> fade
        from != null && to != null -> {
            val side = if (to.ordinal >= from.ordinal) 1 else -1
            fade + slideInHorizontally(tween(AsaMotionSpec.STANDARD, easing = AsaMotionSpec.Easing)) { side * it / 12 }
        }
        pop -> fade + slideInHorizontally(tween(AsaMotionSpec.GENTLE, easing = AsaMotionSpec.Easing)) { -it / 6 }
        else -> fade + slideInHorizontally(tween(AsaMotionSpec.GENTLE, easing = AsaMotionSpec.Easing)) { it }
    }
}
private fun AnimatedContentTransitionScope<NavBackStackEntry>.asaExit(motionOn: Boolean, pop: Boolean): ExitTransition {
    if (!motionOn) return ExitTransition.None
    val from = initialState.destination.toAppTab()
    val to = targetState.destination.toAppTab()
    val fade = fadeOut(tween(AsaMotionSpec.QUICK, easing = AsaMotionSpec.Easing))
    return when {
        initialState.destination.hasRoute<Startup>() -> fade
        from != null && to != null -> {
            val side = if (to.ordinal >= from.ordinal) 1 else -1
            fade + slideOutHorizontally(tween(AsaMotionSpec.STANDARD, easing = AsaMotionSpec.Easing)) { -side * it / 12 }
        }
        pop -> fade + slideOutHorizontally(tween(AsaMotionSpec.GENTLE, easing = AsaMotionSpec.Easing)) { it }
        else -> fade + slideOutHorizontally(tween(AsaMotionSpec.GENTLE, easing = AsaMotionSpec.Easing)) { -it / 6 }
    }
}
private fun NavDestination?.toAppTab(): AppTab? = when {
    this?.hasRoute<Home>() == true -> AppTab.Today
    this?.hasRoute<Quests>() == true -> AppTab.SmallTasks
    this?.hasRoute<Planner>() == true -> AppTab.Planner
    this?.hasRoute<AsaCorner>() == true -> AppTab.Corner
    else -> null
}
