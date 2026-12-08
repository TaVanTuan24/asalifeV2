package io.github.tavantuan24.asalife.di

import android.content.Context
import androidx.sqlite.SQLiteDriver
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import io.github.tavantuan24.asalife.app.AppContainer
import io.github.tavantuan24.asalife.data.local.AsaLifeDatabase
import io.github.tavantuan24.asalife.data.local.createAndroidDatabase
import io.github.tavantuan24.asalife.alarm.AndroidAlarmPermissions
import io.github.tavantuan24.asalife.alarm.AndroidAlarmScheduler
import io.github.tavantuan24.asalife.alarm.SystemExactAlarmAccess
import io.github.tavantuan24.asalife.data.repository.RoomAlarmRepository
import io.github.tavantuan24.asalife.data.repository.RoomCompanionRepository
import io.github.tavantuan24.asalife.data.repository.RoomProfileRepository
import io.github.tavantuan24.asalife.data.repository.RoomQuestRepository
import io.github.tavantuan24.asalife.data.repository.RoomSettingsRepository
import io.github.tavantuan24.asalife.data.repository.RoomShopRepository
import io.github.tavantuan24.asalife.data.repository.RoomWalletRepository
import io.github.tavantuan24.asalife.domain.repository.CompanionRepository
import io.github.tavantuan24.asalife.domain.repository.ProfileRepository
import io.github.tavantuan24.asalife.domain.repository.QuestRepository
import io.github.tavantuan24.asalife.domain.repository.ShopRepository
import io.github.tavantuan24.asalife.domain.repository.WalletRepository
import io.github.tavantuan24.asalife.domain.time.LocalDayObserver
import io.github.tavantuan24.asalife.domain.time.TimeEnvironment
import io.github.tavantuan24.asalife.domain.time.createAndroidTimeEnvironment
import io.github.tavantuan24.asalife.domain.usecase.ClaimAlarmRewardUseCase
import io.github.tavantuan24.asalife.domain.usecase.CompleteQuestUseCase
import io.github.tavantuan24.asalife.domain.usecase.RescheduleAllAlarmsUseCase
import io.github.tavantuan24.asalife.domain.usecase.ConsumeItemUseCase
import io.github.tavantuan24.asalife.domain.usecase.EquipItemUseCase
import io.github.tavantuan24.asalife.domain.usecase.ObserveWalletUseCase
import io.github.tavantuan24.asalife.domain.usecase.PurchaseItemUseCase
import io.github.tavantuan24.asalife.feature.home.AsaInteractionController
import android.app.AlarmManager
import io.github.tavantuan24.asalife.data.repository.RoomNudgeRepository
import io.github.tavantuan24.asalife.data.repository.RoomOverlayPreferencesRepository
import io.github.tavantuan24.asalife.feature.nudge.NudgeSettingsController
import io.github.tavantuan24.asalife.nudge.AndroidNotificationConsent
import io.github.tavantuan24.asalife.nudge.AndroidNudgeScheduler
import io.github.tavantuan24.asalife.nudge.SecureNudgeRandom
import io.github.tavantuan24.asalife.platform.NudgeScheduler
import io.github.tavantuan24.asalife.feature.focus.FocusController
import io.github.tavantuan24.asalife.focus.AndroidFocusScheduler
import io.github.tavantuan24.asalife.platform.FocusScheduler
import io.github.tavantuan24.asalife.overlay.AndroidOverlayController
import io.github.tavantuan24.asalife.overlay.AndroidOverlayPermissions
import io.github.tavantuan24.asalife.overlay.FloatingAsaHub
import io.github.tavantuan24.asalife.BuildConfig
import io.github.tavantuan24.asalife.data.remote.BackendChatGateway
import io.github.tavantuan24.asalife.data.remote.HttpScheduleInterpreter
import io.github.tavantuan24.asalife.domain.schedule.ScheduleInterpreter
import io.github.tavantuan24.asalife.data.repository.RoomScheduleRepository
import io.github.tavantuan24.asalife.data.remote.RepositoryChatContextLoader
import io.github.tavantuan24.asalife.data.remote.AndroidChatClients
import io.github.tavantuan24.asalife.data.repository.RoomChatHistoryStore
import io.github.tavantuan24.asalife.data.repository.RoomChatMemoryStore
import io.github.tavantuan24.asalife.data.remote.ChatSummarizer
import io.github.tavantuan24.asalife.domain.chat.ChatActionApplier
import io.github.tavantuan24.asalife.feature.chat.ChatViewModel
import io.github.tavantuan24.asalife.tts.SpeechMouth
import io.github.tavantuan24.asalife.platform.ChatIds
import io.github.tavantuan24.asalife.platform.CompanionChatGateway
import io.github.tavantuan24.asalife.platform.ScriptedCompanionChatGateway
import io.github.tavantuan24.asalife.feature.settings.AmiVoiceChoice
import io.github.tavantuan24.asalife.tts.AndroidSpeechEngine
import io.github.tavantuan24.asalife.tts.ami.AMI_RELEASE_GRACE_MS
import io.github.tavantuan24.asalife.tts.ami.AmiEngines
import io.github.tavantuan24.asalife.tts.ami.AmiReleaseScheduler
import io.github.tavantuan24.asalife.tts.ami.AmiVoiceController
import io.github.tavantuan24.asalife.tts.ami.AndroidPcmPlayer
import io.github.tavantuan24.asalife.tts.ami.SelectingSpeechEngine
import io.github.tavantuan24.asalife.platform.AlarmPermissionMonitor
import io.github.tavantuan24.asalife.platform.NotificationConsent
import io.github.tavantuan24.asalife.platform.OverlayPermissionMonitor
import io.github.tavantuan24.asalife.platform.AndroidSoundPlayer
import io.github.tavantuan24.asalife.platform.MemorySoundGate
import io.github.tavantuan24.asalife.live2d.AndroidCharacterRendererFactory
import io.github.tavantuan24.asalife.live2d.Live2DStage
import io.github.tavantuan24.asalife.wallpaper.AsaWallpaperSettings
import io.github.tavantuan24.asalife.platform.Live2DHomeRequest
import io.github.tavantuan24.asalife.platform.SpeechEngine
import java.io.Closeable
import java.io.File
import kotlin.coroutines.CoroutineContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow

class AndroidAppContainer(
    context: Context,
    databaseFile: File = context.applicationContext.getDatabasePath("asalife.db"),
    val timeEnvironment: TimeEnvironment = createAndroidTimeEnvironment(),
    queryContext: CoroutineContext = Dispatchers.IO,
    hub: FloatingAsaHub? = null,
    scheduler: NudgeScheduler = AndroidNudgeScheduler(context.applicationContext),
    focusScheduler: FocusScheduler = AndroidFocusScheduler(context.applicationContext),
    focusNotice: io.github.tavantuan24.asalife.platform.FocusNotice =
        io.github.tavantuan24.asalife.focus.AndroidFocusNotice(context.applicationContext),
    reminderScheduler: io.github.tavantuan24.asalife.platform.ScheduleReminderScheduler =
        io.github.tavantuan24.asalife.schedule.AndroidScheduleReminderScheduler(context.applicationContext),
    scheduleNowNotifier: io.github.tavantuan24.asalife.platform.ScheduleNowNotifier =
        io.github.tavantuan24.asalife.schedule.AndroidScheduleNowNotifier(context.applicationContext),
    chatGatewayOverride: CompanionChatGateway? = null,
    deleteRemoteOverride: (suspend (String) -> Boolean)? = null,
    scheduleInterpreterOverride: ScheduleInterpreter? = null,
    speechEngineOverride: SpeechEngine? = null,
    alarmPermissionOverride: AlarmPermissionMonitor? = null,
    overlayPermissionOverride: OverlayPermissionMonitor? = null,
    notificationConsentOverride: NotificationConsent? = null,
    scheduleInterpretationAvailable: Boolean = false,
    driver: SQLiteDriver = BundledSQLiteDriver(),
) : Closeable {
    val database: AsaLifeDatabase = createAndroidDatabase(
        context = context,
        databaseFile = databaseFile,
        queryContext = queryContext,
        time = timeEnvironment,
        driver = driver,
    )
    val profileRepository: ProfileRepository = RoomProfileRepository(database, timeEnvironment)
    val questRepository: QuestRepository = RoomQuestRepository(database, timeEnvironment)
    val walletRepository: WalletRepository = RoomWalletRepository(database)
    val shopRepository: ShopRepository = RoomShopRepository(database, timeEnvironment)
    val companionRepository: CompanionRepository = RoomCompanionRepository(database, timeEnvironment)
    val observeWallet: ObserveWalletUseCase = ObserveWalletUseCase(walletRepository)
    val completeQuest: CompleteQuestUseCase = CompleteQuestUseCase(questRepository)
    val purchaseItem: PurchaseItemUseCase = PurchaseItemUseCase(shopRepository)
    val equipItem: EquipItemUseCase = EquipItemUseCase(companionRepository)
    val consumeItem: ConsumeItemUseCase = ConsumeItemUseCase(shopRepository)
    val character: AsaInteractionController = AsaInteractionController(timeEnvironment)
    val localDayObserver: LocalDayObserver = LocalDayObserver(timeEnvironment)
    val alarmPermissions: AlarmPermissionMonitor =
        alarmPermissionOverride ?: AndroidAlarmPermissions(context.applicationContext)
    val alarmScheduler = AndroidAlarmScheduler(
        context = context.applicationContext,
        time = timeEnvironment,
        exactAccess = SystemExactAlarmAccess(context.applicationContext.getSystemService(AlarmManager::class.java)),
    )
    val alarmRepository = RoomAlarmRepository(database, timeEnvironment)
    val claimAlarmReward = ClaimAlarmRewardUseCase(alarmRepository)
    val rescheduleAlarms = RescheduleAllAlarmsUseCase(alarmRepository, alarmScheduler)
    val overlayPermissions: OverlayPermissionMonitor =
        overlayPermissionOverride ?: AndroidOverlayPermissions(context.applicationContext)
    val overlayPreferences = RoomOverlayPreferencesRepository(database)
    val overlayRouteRequests = MutableStateFlow<String?>(null)
    val overlayController = AndroidOverlayController(
        context = context.applicationContext,
        hub = hub ?: (context.applicationContext as io.github.tavantuan24.asalife.AsaLifeApplication).floatingAsaHub,
        permissions = overlayPermissions,
        profiles = profileRepository,
        preferences = overlayPreferences,
    )
    val speechEngineImpl: AndroidSpeechEngine = AndroidSpeechEngine(context.applicationContext)
    private val pcmPlayer = AndroidPcmPlayer().also { SpeechMouth.pcm = it::mouthLevel }
    val speechSelector: SelectingSpeechEngine = SelectingSpeechEngine(
        system = speechEngineImpl,
        player = pcmPlayer,
        voice = { amiVoiceController?.state?.value?.voice ?: AmiVoiceChoice.SYSTEM },
        packReady = { amiVoiceController?.state?.value?.packReady == true },
        synthesize = { text, cancelled -> AmiEngines.synthesize(context.applicationContext, text, cancelled) },
        streamSynthesize = { text, cancelled, onPcm, timing ->
            AmiEngines.synthesize(context.applicationContext, text, cancelled, onPcm, timing)
        },
        shutdownSystem = { speechEngineImpl.shutdown() },
    )
    val speechEngine: SpeechEngine = speechEngineOverride ?: speechSelector
    val amiVoiceController: AmiVoiceController? = AmiVoiceController.create(
        context.applicationContext,
        showSourceField = BuildConfig.DEBUG,
    )
    private val chatClients = AndroidChatClients(BuildConfig.CHAT_APP_KEY)
    val chatHistoryStore = RoomChatHistoryStore(
        database = database,
        userId = { profileRepository.initialize().id },
        newId = { ChatIds.new() },
    )
    val chatMemoryStore = RoomChatMemoryStore(database, newId = { ChatIds.new() })
    val backendChat = BackendChatGateway(
        clientProvider = { chatClients.get() },
        baseUrl = BuildConfig.CHAT_BACKEND_URL,
        fallback = ScriptedCompanionChatGateway(),
        installId = { chatHistoryStore.installId() },
    )
    val companionChatGateway: CompanionChatGateway = chatGatewayOverride ?: backendChat
    /** A test gateway or a configured backend; release builds have neither. */
    val chatOnlineAvailable: Boolean = chatGatewayOverride != null || BuildConfig.CHAT_BACKEND_URL.isNotBlank()
    val soundGate = MemorySoundGate()
    val soundPlayer = AndroidSoundPlayer(context, soundGate)
    val settingsRepository = RoomSettingsRepository(database)
    val notificationConsent = AndroidNotificationConsent(context.applicationContext)
    val consentMonitor: NotificationConsent = notificationConsentOverride ?: notificationConsent
    val nudgeScheduler: NudgeScheduler = scheduler
    val nudgeRepository = RoomNudgeRepository(database)
    val nudgeSettings = NudgeSettingsController(
        profiles = profileRepository,
        settings = settingsRepository,
        nudges = nudgeRepository,
        scheduler = nudgeScheduler,
        consent = consentMonitor,
        random = SecureNudgeRandom(),
        now = { timeEnvironment.snapshot().instant.toEpochMilliseconds() },
    )
    val scheduleRepository = RoomScheduleRepository(database, timeEnvironment)
    val scheduleReminders = io.github.tavantuan24.asalife.feature.schedule.ScheduleReminderController(
        profiles = profileRepository,
        settings = settingsRepository,
        schedule = scheduleRepository,
        time = timeEnvironment,
        scheduler = reminderScheduler,
        consent = consentMonitor,
    )
    val scheduleNow = io.github.tavantuan24.asalife.feature.schedule.ScheduleNowController(
        profiles = profileRepository,
        settings = settingsRepository,
        schedule = scheduleRepository,
        time = timeEnvironment,
        notifier = scheduleNowNotifier,
        consent = consentMonitor,
    )
    val focus = FocusController(
        profiles = profileRepository,
        settings = settingsRepository,
        quests = questRepository,
        time = timeEnvironment,
        scheduler = focusScheduler,
        notice = focusNotice,
    )
    val characterRenderer = AndroidCharacterRendererFactory(context)
    val container: AppContainer = AppContainer(
        profileRepository = profileRepository,
        questRepository = questRepository,
        walletRepository = walletRepository,
        shopRepository = shopRepository,
        companionRepository = companionRepository,
        observeWallet = observeWallet,
        completeQuest = completeQuest,
        purchaseItem = purchaseItem,
        equipItem = equipItem,
        consumeItem = consumeItem,
        character = character,
        localDayObserver = localDayObserver,
        timeEnvironment = timeEnvironment,
        alarmScheduler = alarmScheduler,
        overlayController = overlayController,
        speechEngine = speechEngine,
        companionChatGateway = companionChatGateway,
        settingsRepository = settingsRepository,
        soundGate = soundGate,
        soundPlayer = soundPlayer,
        alarmRepository = alarmRepository,
        claimAlarmReward = claimAlarmReward,
        rescheduleAlarms = rescheduleAlarms,
        alarmPermissions = alarmPermissions,
        overlayPermissions = overlayPermissions,
        overlayPreferences = overlayPreferences,
        overlayRoutes = overlayRouteRequests,
        characterRenderer = characterRenderer,
        live2dHome = { request: Live2DHomeRequest ->
            Live2DStage(
                model = characterRenderer.modelFor(request.outfitAssetKey),
                motionAllowed = request.motionAllowed,
                onTap = request.onTap,
                onFailed = request.onFailed,
                onProgress = request.onProgress,
                reaction = request.reaction,
            )
        },
        chatOpens = MutableStateFlow(null),
        notificationConsent = consentMonitor,
        nudgeScheduler = nudgeScheduler,
        nudgeSettings = nudgeSettings,
        focus = focus,
        scheduleRepository = scheduleRepository,
        scheduleReminders = scheduleReminders,
        scheduleNow = scheduleNow,
        scheduleInterpreter = scheduleInterpreterOverride ?: HttpScheduleInterpreter(
            clientProvider = { chatClients.get() },
            baseUrl = BuildConfig.CHAT_BACKEND_URL,
            installId = { chatHistoryStore.installId() },
        ),
        scheduleInterpretationAvailable = scheduleInterpretationAvailable,
        amiVoice = amiVoiceController,
        wallpaperSettings = if (BuildConfig.LIVE2D_ENABLED) ({ AsaWallpaperSettings() }) else null,
        createChatViewModel = {
            ChatViewModel(
                history = chatHistoryStore,
                contextLoader = RepositoryChatContextLoader(
                    profiles = profileRepository,
                    quests = questRepository,
                    time = timeEnvironment,
                    alarms = alarmRepository,
                    schedule = scheduleRepository,
                    settings = settingsRepository,
                    memory = chatMemoryStore,
                ),
                gateway = companionChatGateway,
                speech = speechEngine,
                deleteRemote = deleteRemoteOverride ?: backendChat::deleteHistory,
                reportRemote = backendChat::report,
                onlineAvailable = chatOnlineAvailable,
                actions = ChatActionApplier(
                    alarmRepository,
                    rescheduleAlarms,
                    alarmScheduler,
                    alarmPermissions,
                    schedule = scheduleRepository,
                    userId = { profileRepository.initialize().id },
                ),
                memory = chatMemoryStore,
                summarizer = ChatSummarizer(
                    history = chatHistoryStore,
                    memory = chatMemoryStore,
                    remote = backendChat::summarize,
                    clock = { System.currentTimeMillis() },
                ),
            )
        },
        chatOnlineAvailable = chatOnlineAvailable,
        chatMemoryStore = chatMemoryStore,
        appVersion = BuildConfig.VERSION_NAME,
    )

    private val amiReleaseHandler = android.os.Handler(android.os.Looper.getMainLooper())
    private val amiRelease = AmiReleaseScheduler(
        graceMs = AMI_RELEASE_GRACE_MS,
        post = { task, delay -> amiReleaseHandler.postDelayed(task, delay) },
        cancel = { task -> amiReleaseHandler.removeCallbacks(task) },
        release = { AmiEngines.closeIfIdle() },
    )

    /** App in the foreground: keep (or reload) the voice; a pending background release is cancelled. */
    fun preloadAmiSessions() {
        amiRelease.onForeground()
        amiVoiceController?.preloadIfSelected()
    }

    /** App went to the background: release the voice after a grace period, not at once. */
    fun releaseAmiSessions() {
        amiRelease.onBackground()
    }

    fun onTrimMemory(level: Int) {
        amiRelease.onTrimMemory(level)
    }

    override fun close() {
        amiVoiceController?.close()
        AmiEngines.close()
        speechSelector.shutdown()
        chatClients.close()
        soundPlayer.release()
        database.close()
    }
}
