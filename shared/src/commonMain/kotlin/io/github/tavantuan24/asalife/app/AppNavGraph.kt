package io.github.tavantuan24.asalife.app

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.RowScope
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.compose.currentStateAsState
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavDestination
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import io.github.tavantuan24.asalife.domain.model.ProfileCompleteness
import io.github.tavantuan24.asalife.domain.overlay.BubbleRoutes
import io.github.tavantuan24.asalife.feature.alarm.AlarmsRoute
import io.github.tavantuan24.asalife.feature.overlay.FloatingAsaViewModel
import io.github.tavantuan24.asalife.feature.overlay.OverlayConsentScreen
import io.github.tavantuan24.asalife.feature.chat.ChatNotice
import io.github.tavantuan24.asalife.feature.chat.ChatScreen
import io.github.tavantuan24.asalife.feature.chat.ChatViewModel
import io.github.tavantuan24.asalife.feature.chat.HomeChatViewModelKey
import io.github.tavantuan24.asalife.feature.home.HomeScreen
import io.github.tavantuan24.asalife.platform.Live2DHomeRequest
import io.github.tavantuan24.asalife.feature.home.HouseGlyph
import io.github.tavantuan24.asalife.feature.house.HouseScreen
import io.github.tavantuan24.asalife.feature.home.HomeViewModel
import io.github.tavantuan24.asalife.feature.inventory.InventoryScreen
import io.github.tavantuan24.asalife.feature.inventory.InventoryViewModel
import io.github.tavantuan24.asalife.feature.quest.QuestsScreen
import io.github.tavantuan24.asalife.feature.quest.QuestsViewModel
import io.github.tavantuan24.asalife.feature.settings.AmiVoiceChoice
import io.github.tavantuan24.asalife.feature.settings.SettingsScreen
import io.github.tavantuan24.asalife.feature.settings.SettingsViewModel
import io.github.tavantuan24.asalife.feature.onboarding.OnboardingWizardScreen
import io.github.tavantuan24.asalife.feature.onboarding.OnboardingWizardViewModel
import io.github.tavantuan24.asalife.feature.onboarding.ProfileFormViewModel
import io.github.tavantuan24.asalife.feature.onboarding.StartDestination
import io.github.tavantuan24.asalife.feature.onboarding.StartupViewModel
import io.github.tavantuan24.asalife.feature.onboarding.WizardEntry
import io.github.tavantuan24.asalife.feature.detail.DetailScreen
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import io.github.tavantuan24.asalife.feature.shop.ShopScreen
import io.github.tavantuan24.asalife.feature.shop.ShopViewModel
import io.github.tavantuan24.asalife.art.artDrawable
import io.github.tavantuan24.asalife.resources.Res
import io.github.tavantuan24.asalife.resources.onboarding_body
import io.github.tavantuan24.asalife.resources.profile_editor_title
import io.github.tavantuan24.asalife.resources.tab_home_icon
import io.github.tavantuan24.asalife.resources.tab_house_icon
import io.github.tavantuan24.asalife.resources.tab_quests_icon
import io.github.tavantuan24.asalife.resources.tab_shop_icon
import io.github.tavantuan24.asalife.resources.tab_home
import io.github.tavantuan24.asalife.resources.tab_house
import io.github.tavantuan24.asalife.resources.tab_quests
import io.github.tavantuan24.asalife.resources.tab_shop
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

@Composable
fun AppNavGraph(
    container: AppContainer,
    navController: NavHostController = rememberNavController(),
) {
    val backStackEntry by navController.currentBackStackEntryAsState()
    val destination = backStackEntry?.destination
    val showBottomBar = destination.isTab()
    val gateProfile by container.profileRepository.observeProfile()
        .collectAsStateWithLifecycle(initialValue = null)
    LaunchedEffect(destination, gateProfile?.nameProvided, gateProfile?.gender, gateProfile?.ageYears, gateProfile?.occupation) {
        val profile = gateProfile ?: return@LaunchedEffect
        if (!ProfileCompleteness.isIncomplete(profile)) return@LaunchedEffect
        val current = runCatching { container.profileRepository.initialize() }.getOrNull() ?: profile
        if (!ProfileCompleteness.isIncomplete(current)) return@LaunchedEffect
        val allowed = destination?.hasRoute<Onboarding>() == true ||
            destination?.hasRoute<Startup>() == true ||
            destination?.hasRoute<ProfileWizard>() == true
        if (allowed) return@LaunchedEffect
        navController.navigate(Onboarding) {
            popUpTo(navController.graph.id) { inclusive = true }
            launchSingleTop = true
        }
    }
    LaunchedEffect(container) {
        container.chatOpens.collect { request ->
            if (request == null) return@collect
            val onHome = navController.currentBackStackEntry?.destination?.hasRoute<Home>() == true
            if (!onHome) navController.popBackStack(Home, inclusive = false)
        }
    }
    LaunchedEffect(container) {
        container.overlayRoutes.collect { route ->
            when (route) {
                BubbleRoutes.HOME -> navController.popBackStack(Home, inclusive = false)
                BubbleRoutes.QUESTS -> navController.navigate(Quests) { launchSingleTop = true }
                BubbleRoutes.ALARMS -> navController.navigate(Alarms) { launchSingleTop = true }
                else -> return@collect
            }
            container.overlayRoutes.value = null
        }
    }
    Scaffold(
        bottomBar = {
            if (showBottomBar) {
                NavigationBar(
                    containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.86f),
                    contentColor = MaterialTheme.colorScheme.onSurface,
                    tonalElevation = 0.dp,
                ) {
                    TabItem(this, navController, destination, Home, stringResource(Res.string.tab_home), "tab_home") { TabGlyph(TabGlyphKind.Home) }
                    TabItem(this, navController, destination, Quests, stringResource(Res.string.tab_quests), "tab_quests") { TabGlyph(TabGlyphKind.Quests) }
                    TabItem(this, navController, destination, Shop, stringResource(Res.string.tab_shop), "tab_shop") { TabGlyph(TabGlyphKind.Shop) }
                    TabItem(this, navController, destination, House, stringResource(Res.string.tab_house), "tab_house") { TabGlyph(TabGlyphKind.House) }
                }
            }
        },
    ) { innerPadding ->
        // D12: Home draws edge-to-edge under the translucent tab bar. The NavHost
        // itself stays full-size so switching tabs does not resize it mid-transition.
        // Every other route applies the scaffold padding inside its own destination.
        NavHost(
            navController = navController,
            startDestination = Startup,
            modifier = Modifier.fillMaxSize().testTag("app_nav_host"),
        ) {
            composable<Startup> {
                val viewModel = viewModel { StartupViewModel(container.profileRepository, container.settingsRepository) }
                val destination by viewModel.destination.collectAsStateWithLifecycle()
                var routed by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(false) }
                LaunchedEffect(destination) {
                    if (routed || destination == StartDestination.Loading) return@LaunchedEffect
                    routed = true
                    val route = if (destination == StartDestination.Onboarding) Onboarding else Home
                    navController.navigate(route) {
                        popUpTo(Startup) { inclusive = true }
                        launchSingleTop = true
                    }
                }
                Box(Modifier.fillMaxSize().testTag("startup_loading"))
            }
            composable<Onboarding> { entry ->
                WizardDestination(
                    container = container,
                    savedState = entry.savedStateHandle,
                    entryMode = WizardEntry.FIRST_RUN,
                    onFinished = {
                        navController.navigate(Home) {
                            popUpTo(Onboarding) { inclusive = true }
                            launchSingleTop = true
                        }
                    },
                    onLeave = { navController.popBackStack() },
                )
            }
            composable<ProfileWizard> { entry ->
                WizardDestination(
                    container = container,
                    savedState = entry.savedStateHandle,
                    entryMode = WizardEntry.COMPLETE_PROFILE,
                    onFinished = { navController.popBackStack() },
                    onLeave = { navController.popBackStack() },
                )
            }
            composable<ProfileEditor> { entry ->
                val viewModel = viewModel(viewModelStoreOwner = entry) {
                    ProfileFormViewModel(
                        container.profileRepository,
                        finishOnboarding = false,
                        allowSkip = false,
                        savedState = entry.savedStateHandle,
                    )
                }
                val revision by viewModel.revision.collectAsStateWithLifecycle()
                LaunchedEffect(viewModel) {
                    viewModel.finished.collect { navController.popBackStack() }
                }
                DetailScreen(
                    title = stringResource(Res.string.profile_editor_title),
                    body = stringResource(Res.string.onboarding_body),
                    onBack = { navController.popBackStack() },
                    modifier = Modifier.fillMaxSize(),
                    extra = {
                        io.github.tavantuan24.asalife.feature.onboarding.ProfileForm(
                            draft = viewModel.draft,
                            errors = viewModel.errors,
                            onDraftChange = viewModel::onDraftChange,
                            onSave = viewModel::save,
                            showFallbackAffordance = !viewModel.nameProvided,
                            confirmFallbackName = viewModel.confirmFallbackName,
                            onConfirmFallbackName = viewModel::onConfirmFallbackName,
                            modifier = Modifier.padding(horizontal = 16.dp).then(if (revision >= 0) Modifier else Modifier),
                        )
                    },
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
                    )
                }
                val state by viewModel.state.collectAsStateWithLifecycle()
                val character by viewModel.character.collectAsStateWithLifecycle()
                val renderMode by viewModel.renderMode.collectAsStateWithLifecycle()
                val live2dFailed by viewModel.live2dFailed.collectAsStateWithLifecycle()
                val profileIncomplete by viewModel.profileIncomplete.collectAsStateWithLifecycle()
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
                HomeScreen(
                    state = state,
                    onRetry = viewModel::retry,
                    onOpenAlarms = { navController.navigate(Alarms) },
                    onOpenSettings = { navController.navigate(Settings) },
                    onOpenInventory = {
                        navController.navigate(Inventory) { launchSingleTop = true }
                    },
                    onOpenSchedule = { navController.navigate(Schedule) },
                    onTapAsa = viewModel::onTapAsa,
                    character = character,
                    motionAllowed = lifecycleState == Lifecycle.State.RESUMED,
                    bottomChrome = innerPadding.calculateBottomPadding() + 16.dp,
                    modifier = Modifier.fillMaxSize(),
                    characterRenderMode = renderMode,
                    live2dAvailable = live2dAvailable,
                    live2dFailed = live2dFailed,
                    onLive2dFailed = viewModel::markLive2dFailed,
                    live2dContent = { motionAllowed, onTap, onFailed ->
                        container.live2dHome(
                            Live2DHomeRequest(
                                motionAllowed = motionAllowed,
                                onTap = onTap,
                                onFailed = onFailed,
                            ),
                        )
                    },
                    chatState = chatState,
                    onChatDraftChange = chatViewModel::onDraftChange,
                    onChatSend = chatViewModel::send,
                    onChatRetry = chatViewModel::retry,
                    onChatAcceptPrivacy = chatViewModel::acceptPrivacy,
                    onChatDismissPrivacy = chatViewModel::dismissPrivacy,
                    onChatSpeak = chatViewModel::speak,
                    onChatStopSpeech = chatViewModel::stopSpeech,
                    profileIncomplete = profileIncomplete,
                    onCompleteProfile = {
                        navController.navigate(if (profileIncomplete) ProfileWizard else ProfileEditor) {
                            launchSingleTop = true
                        }
                    },
                    chatLaunchToken = chatLaunch?.token ?: 0L,
                    onChatLaunch = {
                        chatViewModel.applyNudgeDraft(container.chatOpens.value?.draft)
                        container.chatOpens.value = null
                    },
                )
            }
            composable<Quests> { entry ->
                TabContent(innerPadding) {
                val viewModel = viewModel(viewModelStoreOwner = entry) {
                    QuestsViewModel(
                        profileRepository = container.profileRepository,
                        questRepository = container.questRepository,
                        completeQuest = container.completeQuest,
                        observeWallet = container.observeWallet,
                        localDayObserver = container.localDayObserver,
                        timeChanges = container.timeChanges,
                        character = container.character,
                        sounds = container.soundPlayer,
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
            }
            composable<Shop> { entry ->
                TabContent(innerPadding) {
                val viewModel = viewModel(viewModelStoreOwner = entry) {
                    ShopViewModel(
                        profileRepository = container.profileRepository,
                        shopRepository = container.shopRepository,
                        purchaseItem = container.purchaseItem,
                        observeWallet = container.observeWallet,
                        savedStateHandle = entry.savedStateHandle,
                        character = container.character,
                        sounds = container.soundPlayer,
                    )
                }
                val state by viewModel.state.collectAsStateWithLifecycle()
                ShopScreen(
                    state = state,
                    onBuy = viewModel::buy,
                    onRetry = viewModel::retry,
                    onOpenInventory = {
                        navController.navigate(Inventory) { launchSingleTop = true }
                    },
                    onSelectCategory = viewModel::selectCategory,
                )
                }
            }
            composable<Inventory> { entry ->
                TabContent(innerPadding) {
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
            }
            composable<Schedule> {
                TabContent(innerPadding) {
                    val viewModel = viewModel {
                        io.github.tavantuan24.asalife.feature.schedule.ScheduleViewModel(
                            userId = { container.profileRepository.initialize().id },
                            repository = container.scheduleRepository,
                            interpreter = container.scheduleInterpreter,
                        )
                    }
                    val state by viewModel.state.collectAsStateWithLifecycle()
                    io.github.tavantuan24.asalife.feature.schedule.ScheduleScreen(
                        state = state,
                        onBack = { navController.popBackStack() },
                        onBeginAdd = viewModel::beginAdd,
                        onBeginEdit = viewModel::beginEdit,
                        onEdit = viewModel::edit,
                        onDismissEditor = viewModel::dismissEditor,
                        onSaveEditor = viewModel::saveEditor,
                        onDelete = viewModel::delete,
                        onOpenAi = viewModel::openAi,
                        onCloseAi = viewModel::closeAi,
                        onPhrase = viewModel::setPhrase,
                        onInterpret = viewModel::interpret,
                        onEditPreview = viewModel::editPreview,
                        onCancelPreview = viewModel::cancelPreview,
                        onConfirmPreview = viewModel::confirmPreview,
                    )
                }
            }
            composable<House> {
                TabContent(innerPadding) { HouseScreen() }
            }
            composable<Chat> {
                TabContent(innerPadding) { ChatScreen() }
            }
            composable<Alarms> {
                TabContent(innerPadding) {
                    AlarmsRoute(container = container, onBack = { navController.popBackStack() })
                }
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
                        chatAutoRead = chatState?.autoRead,
                        onChatAutoRead = { enabled -> chatViewModel?.setAutoRead(enabled) },
                        onChatDeleteHistory = { chatViewModel?.deleteHistory() },
                        chatDeleteFailed = chatState?.notice == ChatNotice.DELETE_FAILED,
                        chatHistoryCleared = chatViewModel?.historyCleared,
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
                        )
                    }
                    val soundEnabled by viewModel.soundEnabled.collectAsStateWithLifecycle()
                    val characterMode by viewModel.renderMode.collectAsStateWithLifecycle()
                    val profileIncomplete by viewModel.profileIncomplete.collectAsStateWithLifecycle()
                    val nudgesEnabled by viewModel.nudgesEnabled.collectAsStateWithLifecycle()
                    val nudgeDenied by viewModel.nudgeDenied.collectAsStateWithLifecycle()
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
                        chatAutoRead = chatState?.autoRead,
                        onChatAutoRead = { enabled -> chatViewModel?.setAutoRead(enabled) },
                        onChatDeleteHistory = { chatViewModel?.deleteHistory() },
                        chatDeleteFailed = chatState?.notice == ChatNotice.DELETE_FAILED,
                        chatHistoryCleared = chatViewModel?.historyCleared,
                        showProfile = true,
                        profileIncomplete = profileIncomplete,
                        onOpenProfile = {
                            navController.navigate(if (profileIncomplete) ProfileWizard else ProfileEditor) {
                                launchSingleTop = true
                            }
                        },
                        nudgesEnabled = nudgesEnabled,
                        onNudgesChange = viewModel::setNudges,
                        nudgePermissionDenied = nudgeDenied,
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
            composable<OverlayConsent> {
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
                val consentLifecycle = LocalLifecycleOwner.current
                DisposableEffect(consentLifecycle, floatingViewModel) {
                    val observer = LifecycleEventObserver { _, event ->
                        if (event == Lifecycle.Event.ON_RESUME) {
                            returnFromOverlaySettings(container, navController, floatingViewModel)
                        }
                    }
                    consentLifecycle.lifecycle.addObserver(observer)
                    if (consentLifecycle.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) {
                        returnFromOverlaySettings(container, navController, floatingViewModel)
                    }
                    onDispose { consentLifecycle.lifecycle.removeObserver(observer) }
                }
                OverlayConsentScreen(
                    onAllow = { container.overlayPermissions.openOverlaySettings() },
                    onLater = {
                        floatingViewModel?.onConsentLater()
                        navController.popBackStack()
                    },
                    onBack = { navController.popBackStack() },
                )
                }
            }
        }
    }
}

@Composable
@Suppress("UNUSED_PARAMETER")
private fun WizardDestination(
    container: AppContainer,
    savedState: androidx.lifecycle.SavedStateHandle,
    entryMode: WizardEntry,
    onFinished: () -> Unit,
    onLeave: () -> Unit,
) {
    val viewModel = viewModel {
        OnboardingWizardViewModel(container.profileRepository, savedState, entryMode)
    }
    val state by viewModel.state.collectAsStateWithLifecycle()
    LaunchedEffect(viewModel) {
        viewModel.finished.collect { onFinished() }
    }
    OnboardingWizardScreen(
        state = state,
        onText = viewModel::onText,
        onGender = viewModel::onGender,
        onNext = viewModel::next,
        onPrevious = viewModel::previous,
        consumesBack = viewModel.consumesSystemBack(),
        onSystemBack = viewModel::onSystemBack,
        modifier = Modifier.fillMaxSize(),
    )
}

@Composable
private fun TabContent(
    padding: PaddingValues,
    content: @Composable () -> Unit,
) {
    Box(
        Modifier
            .padding(padding)
            .consumeWindowInsets(padding)
            .fillMaxSize()
            .testTag("padded_destination"),
    ) {
        content()
    }
}

private fun returnFromOverlaySettings(
    container: AppContainer,
    navController: NavHostController,
    floatingViewModel: FloatingAsaViewModel?,
) {
    if (!container.overlayPermissions.current().canDrawOverlays) return
    navController.popBackStack()
    floatingViewModel?.onResume()
}

private fun NavDestination?.isTab(): Boolean =
    this?.hasRoute<Home>() == true ||
        this?.hasRoute<Quests>() == true ||
        this?.hasRoute<Shop>() == true ||
        this?.hasRoute<House>() == true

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
        is House -> destination?.hasRoute<House>() == true
        else -> false
    }
    with(rowScope) {
        NavigationBarItem(
        modifier = Modifier.testTag(testTag),
        selected = selected,
        onClick = {
            navController.navigate(route) {
                popUpTo<Home> {
                    saveState = true
                }
                launchSingleTop = true
                restoreState = true
            }
        },
        icon = icon,
        label = {
            Text(
                text = label,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                softWrap = false,
            )
        },
        alwaysShowLabel = true,
        )
    }
}

private enum class TabGlyphKind { Home, Quests, Shop, House }

@Composable
private fun TabGlyph(kind: TabGlyphKind) {
    if (kind == TabGlyphKind.House) {
        val description = stringResource(Res.string.tab_house_icon)
        HouseGlyph(
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.size(24.dp).semantics { contentDescription = description },
        )
        return
    }
    val name = when (kind) {
        TabGlyphKind.Home -> "icon_tab_home_256"
        TabGlyphKind.Quests -> "icon_tab_quests_256"
        TabGlyphKind.Shop -> "icon_tab_shop_256"
        TabGlyphKind.House -> "icon_tab_home_256"
    }
    val description = stringResource(
        when (kind) {
            TabGlyphKind.Home -> Res.string.tab_home_icon
            TabGlyphKind.Quests -> Res.string.tab_quests_icon
            TabGlyphKind.Shop -> Res.string.tab_shop_icon
            TabGlyphKind.House -> Res.string.tab_house_icon
        },
    )
    Image(
        painter = painterResource(artDrawable(name)),
        contentDescription = description,
        modifier = Modifier.size(24.dp),
    )
}
