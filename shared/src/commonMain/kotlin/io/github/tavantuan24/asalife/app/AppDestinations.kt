package io.github.tavantuan24.asalife.app

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.compose.currentStateAsState
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavHostController
import io.github.tavantuan24.asalife.feature.alarm.AlarmStatusButton
import io.github.tavantuan24.asalife.feature.alarm.AlarmsRoute
import io.github.tavantuan24.asalife.platform.CharacterRenderMode
import io.github.tavantuan24.asalife.platform.Live2DHomeRequest
import io.github.tavantuan24.asalife.feature.corner.InventoryViewModel
import io.github.tavantuan24.asalife.feature.quest.QuestsViewModel
import io.github.tavantuan24.asalife.app.theme.AsaV2Theme
import androidx.lifecycle.createSavedStateHandle
import io.github.tavantuan24.asalife.feature.corner.ShopCategory
import io.github.tavantuan24.asalife.feature.onboarding.ProfileForm
import io.github.tavantuan24.asalife.feature.onboarding.ProfileFormViewModel
import io.github.tavantuan24.asalife.feature.detail.DetailScreen
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.flow.first
import io.github.tavantuan24.asalife.feature.corner.ShopViewModel
import io.github.tavantuan24.asalife.feature.corner.isUnresolved
import io.github.tavantuan24.asalife.feature.corner.CornerSelection
import io.github.tavantuan24.asalife.feature.corner.restoreCornerCategory
import io.github.tavantuan24.asalife.resources.Res
import io.github.tavantuan24.asalife.resources.retry
import io.github.tavantuan24.asalife.resources.wp8_profile_load_failed
import io.github.tavantuan24.asalife.resources.onboarding_body
import io.github.tavantuan24.asalife.resources.profile_editor_title
import io.github.tavantuan24.asalife.resources.wp4_preference_unsaved
import io.github.tavantuan24.asalife.feature.schedule.ScheduleUiState
import io.github.tavantuan24.asalife.feature.schedule.ScheduleViewModel
import org.jetbrains.compose.resources.stringResource

/** Loads [load]'s Live2D model under the pop-up, then hands the stage to Home (one frame after closing). */
@Composable
internal fun OutfitLoadingHost(container: AppContainer, load: io.github.tavantuan24.asalife.feature.corner.OutfitLoad, onClose: (goHome: Boolean) -> Unit) {
    var progress by androidx.compose.runtime.remember(load) { mutableStateOf(0) }
    var done by androidx.compose.runtime.remember(load) { mutableStateOf(false) }
    var closing by androidx.compose.runtime.remember(load) { mutableStateOf<Boolean?>(null) }
    io.github.tavantuan24.asalife.feature.corner.OutfitLoadingTimeout(load) { done = true }
    // Home takes the kept stage only once the pop-up's view has left the window.
    closing?.let { goHome ->
        LaunchedEffect(goHome) {
            androidx.compose.runtime.withFrameNanos { }
            onClose(goHome)
        }
        return
    }
    io.github.tavantuan24.asalife.feature.corner.OutfitLoadingOverlay(
        load = load,
        progress = progress,
        done = done,
        onSeeAsa = { closing = true },
        onDismiss = { closing = false },
    ) {
        container.live2dHome(
            Live2DHomeRequest(
                motionAllowed = true,
                onTap = {},
                // A failed load leaves Home to fall back to the sprite; nothing to wait for.
                onFailed = { done = true },
                outfitAssetKey = load.assetKey,
                onProgress = { percent ->
                    progress = percent
                    if (percent >= 100) done = true
                },
            ),
        )
    }
}
@Composable
internal fun ProfileEditorDestination(
    container: AppContainer,
    savedState: androidx.lifecycle.SavedStateHandle,
    onFinished: () -> Unit,
    onBack: () -> Unit,
) {
    val viewModel = viewModel {
        ProfileFormViewModel(
            container.profileRepository,
            finishOnboarding = false,
            allowSkip = false,
            savedState = savedState,
        )
    }
    val revision by viewModel.revision.collectAsStateWithLifecycle()
    val saving by viewModel.saving.collectAsStateWithLifecycle()
    val saveFailed by viewModel.saveFailed.collectAsStateWithLifecycle()
    LaunchedEffect(viewModel) {
        viewModel.finished.collect { onFinished() }
    }
    DetailScreen(
        title = stringResource(Res.string.profile_editor_title),
        body = stringResource(Res.string.onboarding_body),
        onBack = onBack,
        modifier = Modifier.fillMaxSize(),
        extra = {
            androidx.compose.foundation.layout.Column {
                if (viewModel.loadFailed) {
                    androidx.compose.foundation.layout.Column(
                        Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                        verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(8.dp),
                    ) {
                        androidx.compose.material3.Text(
                            stringResource(Res.string.wp8_profile_load_failed),
                            color = androidx.compose.material3.MaterialTheme.colorScheme.error,
                            modifier = Modifier
                                .testTag("profile_load_error")
                                .semantics { liveRegion = androidx.compose.ui.semantics.LiveRegionMode.Polite },
                        )
                        androidx.compose.material3.OutlinedButton(
                            onClick = viewModel::retryLoad,
                            modifier = Modifier.heightIn(min = 48.dp).testTag("profile_load_retry"),
                        ) {
                            androidx.compose.material3.Text(stringResource(Res.string.retry))
                        }
                    }
                }
                ProfileForm(
                    draft = viewModel.draft,
                    errors = viewModel.errors,
                    onDraftChange = viewModel::onDraftChange,
                    onSave = viewModel::save,
                    showFallbackAffordance = !viewModel.nameProvided,
                    confirmFallbackName = viewModel.confirmFallbackName,
                    onConfirmFallbackName = viewModel::onConfirmFallbackName,
                    saving = saving,
                    saveFailed = saveFailed,
                    enabled = viewModel.baselineReady,
                    modifier = Modifier.padding(horizontal = 16.dp).then(if (revision >= 0) Modifier else Modifier),
                )
            }
        },
    )
}
@Composable
internal fun TabContent(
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
internal fun dailyQuestsViewModel(container: AppContainer) = QuestsViewModel(
    profileRepository = container.profileRepository,
    questRepository = container.questRepository,
    completeQuest = container.completeQuest,
    observeWallet = container.observeWallet,
    localDayObserver = container.localDayObserver,
    timeChanges = container.timeChanges,
    character = container.character,
    sounds = container.soundPlayer,
)
@Composable
internal fun PlannerDestination(
    container: AppContainer,
    navController: NavHostController,
    entry: androidx.navigation.NavBackStackEntry,
    padding: PaddingValues,
) {
    val stored by entry.savedStateHandle.getStateFlow(PLANNER_SECTION_KEY, "")
        .collectAsStateWithLifecycle()
    val section = if (stored.isEmpty()) PlannerSection.Schedule else plannerSectionOrDefault(stored)
    val scope = rememberCoroutineScope()
    val writes = remember { Mutex() }
    var preferenceWarning by remember { mutableStateOf(false) }
    LaunchedEffect(entry.id) {
        val settings = container.settingsRepository ?: return@LaunchedEffect
        val userId = runCatching { container.profileRepository.initialize().id }.getOrNull() ?: return@LaunchedEffect
        // getStateFlow already inserts the empty sentinel, so contains() cannot see a cold entry.
        if (entry.savedStateHandle.get<String>(PLANNER_SECTION_KEY).orEmpty().isNotEmpty()) return@LaunchedEffect
        val raw = runCatching { settings.observePlannerSection(userId).first() }.getOrNull()
        if (entry.savedStateHandle.get<String>(PLANNER_SECTION_KEY).orEmpty().isNotEmpty()) return@LaunchedEffect
        if (raw != null) {
            entry.savedStateHandle[PLANNER_SECTION_KEY] = rememberedPlannerSection(raw)
        }
    }
    LaunchedEffect(stored) {
        if (entry.savedStateHandle.get<Boolean>(PLANNER_PERSIST_KEY) != true) return@LaunchedEffect
        if (stored.isEmpty()) return@LaunchedEffect
        val settings = container.settingsRepository ?: return@LaunchedEffect
        val userId = runCatching { container.profileRepository.initialize().id }.getOrNull() ?: return@LaunchedEffect
        scope.launch {
            val saved = persistPlannerSection(writes) { settings.setPlannerSection(userId, rememberedPlannerSection(stored)) }
            preferenceWarning = !saved
        }
    }
    val scheduleViewModel = if (section == PlannerSection.Schedule) {
        viewModel<ScheduleViewModel>(
            viewModelStoreOwner = entry,
            key = "wp3.schedule",
        ) {
            ScheduleViewModel(
                userId = { container.profileRepository.initialize().id },
                repository = container.scheduleRepository,
                interpreter = container.scheduleInterpreter,
                time = container.timeEnvironment,
                settings = container.settingsRepository,
                timeChanges = container.timeChanges,
                interpretationAvailable = container.scheduleInterpretationAvailable,
                savedStateHandle = entry.savedStateHandle,
            )
        }
    } else null
    val scheduleState = scheduleViewModel?.state?.collectAsStateWithLifecycle()?.value
    Box(Modifier.padding(padding).consumeWindowInsets(padding).fillMaxSize()) {
        PlannerHost(
            section = section,
            onSectionChange = { chosen ->
                entry.savedStateHandle[PLANNER_SECTION_KEY] = chosen.name
                entry.savedStateHandle[PLANNER_PERSIST_KEY] = true
            },
            schedule = {
                if (scheduleViewModel != null && scheduleState != null) {
                    ScheduleBody(container, scheduleViewModel, scheduleState, navController)
                }
            },
            alarms = { AlarmsRoute(container = container) },
            showSections = scheduleState?.editor == null,
            trailing = { if (section == PlannerSection.Alarms) AlarmStatusButton(container) },
        )
        if (preferenceWarning) {
            androidx.compose.material3.Text(
                text = stringResource(Res.string.wp4_preference_unsaved),
                modifier = Modifier.padding(16.dp).testTag("planner_preference_warning"),
            )
        }
    }
}
@Composable
private fun ScheduleBody(
    container: AppContainer,
    viewModel: ScheduleViewModel,
    state: ScheduleUiState,
    navController: NavHostController,
) {
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    DisposableEffect(lifecycle, viewModel) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) viewModel.refreshTime()
        }
        lifecycle.addObserver(observer)
        onDispose { lifecycle.removeObserver(observer) }
    }
    val chatEdit by container.chatScheduleEdits.collectAsStateWithLifecycle()
    // Waits for the schedule to load, so an edit from chat finds its block.
    LaunchedEffect(chatEdit, state.ready) {
        val edit = chatEdit ?: return@LaunchedEffect
        if (!state.ready) return@LaunchedEffect
        container.chatScheduleEdits.value = null
        viewModel.editFromChat(edit)
    }
    io.github.tavantuan24.asalife.feature.schedule.ScheduleScreen(
        state = state,
        onBack = { navController.openTab(AppTab.Today) },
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
        onRetry = viewModel::retry,
        onAcceptPhraseConsent = viewModel::acceptPhraseConsent,
        onDeclinePhraseConsent = viewModel::declinePhraseConsent,
        onConfirmAmbiguity = viewModel::confirmAmbiguity,
        onRequestReplace = viewModel::requestReplace,
        onCancelReplace = viewModel::cancelReplace,
    )
}
@Composable
internal fun CornerDestination(
    container: AppContainer,
    navController: NavHostController,
    entry: androidx.navigation.NavBackStackEntry,
    padding: PaddingValues,
    onOutfitModelChanged: (io.github.tavantuan24.asalife.feature.corner.OutfitLoad) -> Unit,
) {
    val handle = entry.savedStateHandle
    val sectionName by handle.getStateFlow(CORNER_SECTION_KEY, CornerSection.Owned.name)
        .collectAsStateWithLifecycle()
    val request by handle.getStateFlow(CORNER_CATEGORY_REQUEST_KEY, "")
        .collectAsStateWithLifecycle()
    val savedCategory by handle.getStateFlow<String?>(CORNER_CATEGORY_KEY, null).collectAsStateWithLifecycle()
    val savedSelected by handle.getStateFlow<String?>(CORNER_SELECTED_KEY, null).collectAsStateWithLifecycle()
    val savedDetail by handle.getStateFlow<String?>(CORNER_DETAIL_KEY, null).collectAsStateWithLifecycle()
    val section = cornerSectionOrDefault(sectionName)
    val inventoryViewModel = viewModel<InventoryViewModel>(viewModelStoreOwner = entry, key = "wp3.inventory") {
        InventoryViewModel(
            profileRepository = container.profileRepository,
            shopRepository = container.shopRepository,
            equipItem = container.equipItem,
            consumeItem = container.consumeItem,
            characterController = container.character,
            timeChanges = container.timeChanges,
            savedStateHandle = createSavedStateHandle(),
        )
    }
    val shopViewModel = viewModel<ShopViewModel>(viewModelStoreOwner = entry, key = "wp3.shop") {
        ShopViewModel(
            profileRepository = container.profileRepository,
            shopRepository = container.shopRepository,
            purchaseItem = container.purchaseItem,
            observeWallet = container.observeWallet,
            savedStateHandle = createSavedStateHandle(),
            character = container.character,
            sounds = container.soundPlayer,
        )
    }
    fun legacyCategory(): String? =
        if (section == CornerSection.Shop) shopViewModel.savedCategory() else inventoryViewModel.savedCategory()
    fun applyCategory(category: ShopCategory) {
        handle[CORNER_CATEGORY_KEY] = category.name
        shopViewModel.selectCategory(category.name)
        inventoryViewModel.selectCategory(category.name)
    }
    // One-shot route request, then the saved WP5 choice, then an older per-screen choice.
    LaunchedEffect(request) {
        applyCategory(restoreCornerCategory(request, handle[CORNER_CATEGORY_KEY], legacyCategory()))
        if (request.isNotBlank()) {
            handle[CORNER_CATEGORY_REQUEST_KEY] = ""
            handle[CORNER_DETAIL_KEY] = null
        }
    }
    val legacyTick by navController.getBackStackEntry<Home>().savedStateHandle
        .getStateFlow(LEGACY_OPERATION_TICK, 0)
        .collectAsStateWithLifecycle()
    LaunchedEffect(legacyTick) {
        if (legacyTick == 0) return@LaunchedEffect
        val shopCategory = navController.takeLegacyOperation(ShopViewModel.KEY_CATEGORY)
        val ownedCategory = navController.takeLegacyOperation(InventoryViewModel.KEY_CATEGORY)
        shopViewModel.adoptLegacy(
            shopCategory,
            navController.takeLegacyOperation(ShopViewModel.KEY_ITEM),
            navController.takeLegacyOperation(ShopViewModel.KEY_OP),
        )
        inventoryViewModel.adoptLegacy(
            ownedCategory,
            navController.takeLegacyOperation(InventoryViewModel.KEY_ITEM),
            navController.takeLegacyOperation(InventoryViewModel.KEY_OP),
        )
        // An older route that carried a category acts like a one-shot request for the section it opened.
        val routed = if (section == CornerSection.Owned) ownedCategory ?: shopCategory else shopCategory ?: ownedCategory
        if (routed != null) {
            applyCategory(restoreCornerCategory(routed, handle[CORNER_CATEGORY_KEY], null))
        } else if (handle.get<String>(CORNER_CATEGORY_KEY) == null) {
            applyCategory(restoreCornerCategory(null, null, legacyCategory()))
        }
    }
    // Reaction deadlines follow the destination's real visibility, not the preview's.
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val lifecycleState by lifecycle.currentStateAsState()
    DisposableEffect(lifecycle, inventoryViewModel) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> inventoryViewModel.onResume()
                Lifecycle.Event.ON_PAUSE -> inventoryViewModel.onPause()
                else -> Unit
            }
        }
        lifecycle.addObserver(observer)
        if (lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) inventoryViewModel.onResume()
        onDispose {
            lifecycle.removeObserver(observer)
            inventoryViewModel.onPause()
        }
    }
    // Same rule as Home: the pop-up shows only when Home would draw the new outfit with Live2D.
    val live2dAvailable = androidx.compose.runtime.remember(container) { container.characterRenderer.isAvailable() }
    val storedRenderMode by androidx.compose.runtime.produceState<CharacterRenderMode?>(null, container) {
        val settings = container.settingsRepository
        if (settings == null) {
            value = CharacterRenderMode.SPRITE
            return@produceState
        }
        val profile = container.profileRepository.initialize()
        settings.observeCharacterRenderMode(profile.id).collect { value = CharacterRenderMode.fromStored(it) }
    }
    val renderModeNow = androidx.compose.runtime.rememberUpdatedState(storedRenderMode)
    val reportOutfitChange = androidx.compose.runtime.rememberUpdatedState(onOutfitModelChanged)
    LaunchedEffect(inventoryViewModel) {
        var before: io.github.tavantuan24.asalife.domain.model.CompanionEquipment? = null
        inventoryViewModel.state.collect { state ->
            val after = when (state) {
                is io.github.tavantuan24.asalife.feature.corner.InventoryUiState.Content -> state.equipment
                is io.github.tavantuan24.asalife.feature.corner.InventoryUiState.Empty -> state.equipment
                else -> return@collect
            }
            val mode = renderModeNow.value
            if (
                io.github.tavantuan24.asalife.feature.corner.outfitModelChanged(before, after) && mode != null &&
                io.github.tavantuan24.asalife.platform.resolveHomeCharacter(mode, live2dAvailable, after) == CharacterRenderMode.LIVE2D
            ) {
                reportOutfitChange.value(io.github.tavantuan24.asalife.feature.corner.OutfitLoad(after.outfitAssetKey, after.outfitName))
            }
            before = after
        }
    }
    val shopState by shopViewModel.state.collectAsStateWithLifecycle()
    val inventoryState by inventoryViewModel.state.collectAsStateWithLifecycle()
    val purchaseState by shopViewModel.purchaseState.collectAsStateWithLifecycle()
    val inventoryBlocked by inventoryViewModel.mutationsBlocked.collectAsStateWithLifecycle()
    val character by inventoryViewModel.character.collectAsStateWithLifecycle()
    val retainedShop by shopViewModel.lastConfirmedShop.collectAsStateWithLifecycle()
    val retainedInventory by inventoryViewModel.lastConfirmedShop.collectAsStateWithLifecycle()
    val selection = CornerSelection(
        section = section,
        category = restoreCornerCategory(null, savedCategory, legacyCategory()),
        selectedItemId = savedSelected,
        detailItemId = savedDetail,
    )
    Box(Modifier.padding(padding).consumeWindowInsets(padding).fillMaxSize()) {
        AsaV2Theme(darkTheme = io.github.tavantuan24.asalife.app.theme.asaDarkTheme()) {
            AsaCornerHost(
                selection = selection,
                shopState = shopState,
                inventoryState = inventoryState,
                purchaseState = purchaseState,
                inventoryMutationsBlocked = inventoryBlocked,
                character = character,
                onSelectionChange = { next ->
                    if (next.section != selection.section) handle[CORNER_SECTION_KEY] = next.section.name
                    if (next.category != selection.category) applyCategory(next.category)
                    if (next.selectedItemId != selection.selectedItemId) handle[CORNER_SELECTED_KEY] = next.selectedItemId
                    if (next.detailItemId != selection.detailItemId) handle[CORNER_DETAIL_KEY] = next.detailItemId
                },
                // Each command re-reads the other section's lock at the moment of the tap.
                onBuy = { id -> if (!inventoryViewModel.mutationsBlocked.value) shopViewModel.buy(id) },
                onEquip = { id -> if (!shopViewModel.purchaseState.value.isUnresolved) inventoryViewModel.equip(id) },
                onConsume = { id -> if (!shopViewModel.purchaseState.value.isUnresolved) inventoryViewModel.consume(id) },
                onRetryShop = shopViewModel::retry,
                onRetryInventory = inventoryViewModel::retry,
                onTapAsa = inventoryViewModel::onTapAsa,
                onOpenSmallTasks = { navController.openTab(AppTab.SmallTasks) },
                motionAllowed = lifecycleState == Lifecycle.State.RESUMED,
                retainedShop = retainedShop,
                retainedInventory = retainedInventory,
                onClearPurchaseFeedback = shopViewModel::clearResolvedPurchaseFeedback,
                savedScroll = { key ->
                    handle.get<String>(CORNER_SCROLL_KEY_PREFIX + key)?.split(',')?.let { parts ->
                        val index = parts.getOrNull(0)?.toIntOrNull()
                        val offset = parts.getOrNull(1)?.toIntOrNull()
                        if (index != null && offset != null) CornerScroll(index, offset) else null
                    }
                },
                onScrolled = { key, scroll -> handle[CORNER_SCROLL_KEY_PREFIX + key] = "${scroll.index},${scroll.offset}" },
            )
        }
    }
}
internal class SettingsChatCallbacks(
    val onAutoRead: (Boolean) -> Unit,
    val onDelete: () -> Unit,
    val onShareProfile: (Boolean) -> Unit,
    val onRetryPreferences: () -> Unit,
    val onReport: (String) -> Unit,
)
