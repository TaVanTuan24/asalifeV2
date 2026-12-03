package io.github.tavantuan24.asalife.app

import io.github.tavantuan24.asalife.domain.repository.AlarmRepository
import io.github.tavantuan24.asalife.domain.repository.CompanionRepository
import io.github.tavantuan24.asalife.domain.repository.OverlayPreferencesRepository
import io.github.tavantuan24.asalife.domain.repository.ProfileRepository
import io.github.tavantuan24.asalife.domain.repository.QuestRepository
import io.github.tavantuan24.asalife.data.remote.ScheduleInterpreter
import io.github.tavantuan24.asalife.data.remote.UnavailableScheduleInterpreter
import io.github.tavantuan24.asalife.domain.repository.MemoryScheduleRepository
import io.github.tavantuan24.asalife.domain.repository.ScheduleRepository
import io.github.tavantuan24.asalife.domain.repository.SettingsRepository
import io.github.tavantuan24.asalife.domain.repository.ShopRepository
import io.github.tavantuan24.asalife.domain.repository.WalletRepository
import io.github.tavantuan24.asalife.domain.time.LocalDayObserver
import io.github.tavantuan24.asalife.domain.time.TimeEnvironment
import io.github.tavantuan24.asalife.domain.usecase.ClaimAlarmRewardUseCase
import io.github.tavantuan24.asalife.domain.usecase.CompleteQuestUseCase
import io.github.tavantuan24.asalife.domain.usecase.RescheduleAllAlarmsUseCase
import io.github.tavantuan24.asalife.domain.usecase.ConsumeItemUseCase
import io.github.tavantuan24.asalife.domain.usecase.EquipItemUseCase
import io.github.tavantuan24.asalife.domain.usecase.ObserveWalletUseCase
import io.github.tavantuan24.asalife.domain.usecase.PurchaseItemUseCase
import io.github.tavantuan24.asalife.data.remote.ChatContextLoader
import io.github.tavantuan24.asalife.domain.repository.MemoryChatHistoryStore
import io.github.tavantuan24.asalife.feature.chat.ChatViewModel
import io.github.tavantuan24.asalife.feature.home.AsaInteractionController
import io.github.tavantuan24.asalife.platform.CompanionContext
import io.github.tavantuan24.asalife.platform.ScriptedCompanionChatGateway
import io.github.tavantuan24.asalife.platform.AlarmPermissionMonitor
import io.github.tavantuan24.asalife.platform.AlarmScheduler
import io.github.tavantuan24.asalife.platform.OverlayPermissionMonitor
import io.github.tavantuan24.asalife.platform.UnavailableAlarmPermissionMonitor
import io.github.tavantuan24.asalife.platform.UnavailableOverlayPermissionMonitor
import io.github.tavantuan24.asalife.platform.CompanionChatGateway
import io.github.tavantuan24.asalife.platform.OverlayController
import io.github.tavantuan24.asalife.platform.MemorySoundGate
import io.github.tavantuan24.asalife.platform.NoOpSoundPlayer
import io.github.tavantuan24.asalife.platform.SoundGate
import io.github.tavantuan24.asalife.platform.SoundPlayer
import io.github.tavantuan24.asalife.platform.CharacterRendererFactory
import io.github.tavantuan24.asalife.platform.Live2DHomeRequest
import io.github.tavantuan24.asalife.platform.SpeechEngine
import io.github.tavantuan24.asalife.platform.UnavailableCharacterRendererFactory
import io.github.tavantuan24.asalife.platform.NoOpNudgeScheduler
import io.github.tavantuan24.asalife.platform.NudgeScheduler
import io.github.tavantuan24.asalife.platform.NotificationConsent
import io.github.tavantuan24.asalife.platform.UnavailableNotificationConsent
import io.github.tavantuan24.asalife.feature.nudge.NudgeSettingsController
import io.github.tavantuan24.asalife.feature.settings.AmiVoiceSettings
import androidx.compose.runtime.Composable
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asSharedFlow

class AppContainer(
    val profileRepository: ProfileRepository,
    val questRepository: QuestRepository,
    val walletRepository: WalletRepository,
    val shopRepository: ShopRepository,
    val companionRepository: CompanionRepository,
    val observeWallet: ObserveWalletUseCase,
    val completeQuest: CompleteQuestUseCase,
    val purchaseItem: PurchaseItemUseCase,
    val equipItem: EquipItemUseCase,
    val consumeItem: ConsumeItemUseCase,
    val character: AsaInteractionController,
    val localDayObserver: LocalDayObserver,
    val timeEnvironment: TimeEnvironment,
    val alarmScheduler: AlarmScheduler,
    val overlayController: OverlayController,
    val speechEngine: SpeechEngine,
    val companionChatGateway: CompanionChatGateway,
    val settingsRepository: SettingsRepository? = null,
    val soundGate: SoundGate = MemorySoundGate(),
    val soundPlayer: SoundPlayer = NoOpSoundPlayer,
    val alarmRepository: AlarmRepository? = null,
    val claimAlarmReward: ClaimAlarmRewardUseCase? = null,
    val rescheduleAlarms: RescheduleAllAlarmsUseCase? = null,
    val alarmPermissions: AlarmPermissionMonitor = UnavailableAlarmPermissionMonitor,
    val overlayPermissions: OverlayPermissionMonitor = UnavailableOverlayPermissionMonitor,
    val overlayPreferences: OverlayPreferencesRepository? = null,
    val overlayRoutes: MutableStateFlow<String?> = MutableStateFlow(null),
    val characterRenderer: CharacterRendererFactory = UnavailableCharacterRendererFactory(),
    val live2dHome: @Composable (Live2DHomeRequest) -> Unit = { request -> request.onFailed() },
    val chatOpens: MutableStateFlow<ChatOpenRequest?> = MutableStateFlow(null),
    /** A card from chat the user wants to adjust; the alarm editor opens on it. */
    val chatAlarmEdits: MutableStateFlow<io.github.tavantuan24.asalife.domain.chat.ChatAlarmAction?> = MutableStateFlow(null),
    /** Same for a schedule card; the Lịch editor opens on it. */
    val chatScheduleEdits: MutableStateFlow<io.github.tavantuan24.asalife.domain.chat.ChatScheduleAction?> = MutableStateFlow(null),
    /** What Asa remembers; the Android container passes the Room store. */
    val chatMemoryStore: io.github.tavantuan24.asalife.domain.repository.ChatMemoryStore =
        io.github.tavantuan24.asalife.domain.repository.MemoryChatMemoryStore(),
    val notificationConsent: NotificationConsent = UnavailableNotificationConsent,
    val nudgeScheduler: NudgeScheduler = NoOpNudgeScheduler,
    val nudgeSettings: NudgeSettingsController? = null,
    val focus: io.github.tavantuan24.asalife.feature.focus.FocusController? = null,
    val scheduleReminders: io.github.tavantuan24.asalife.feature.schedule.ScheduleReminderController? = null,
    val scheduleNow: io.github.tavantuan24.asalife.feature.schedule.ScheduleNowController? = null,
    val createChatViewModel: () -> ChatViewModel = {
        ChatViewModel(
            history = MemoryChatHistoryStore(),
            contextLoader = ChatContextLoader {
                CompanionContext("Bạn", 0L, null, "Chưa có nhiệm vụ")
            },
            gateway = ScriptedCompanionChatGateway(),
            speech = speechEngine,
            deleteRemote = { true },
        )
    },
    val scheduleRepository: ScheduleRepository = MemoryScheduleRepository(),
    val scheduleInterpreter: ScheduleInterpreter = UnavailableScheduleInterpreter(),
    val scheduleInterpretationAvailable: Boolean = false,
    /** True only for builds with a configured chat backend; release builds stay offline. */
    val chatOnlineAvailable: Boolean = false,
    val appVersion: String = "",
    val amiVoice: AmiVoiceSettings? = null,
    val wallpaperSettings: (@Composable () -> Unit)? = null,
) {
    private val timeChangeEvents = MutableSharedFlow<Unit>(extraBufferCapacity = 8)
    val timeChanges: Flow<Unit> = timeChangeEvents.asSharedFlow()

    /** The launch screen that waits for Live2D Asa; once per process, and only when Live2D can run. */
    val launchCover: LaunchCoverState by lazy { LaunchCoverState(needed = characterRenderer.isAvailable()) }

    fun notifyTimeChanged() {
        timeChangeEvents.tryEmit(Unit)
    }
}
