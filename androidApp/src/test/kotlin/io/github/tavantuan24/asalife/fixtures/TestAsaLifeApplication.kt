package io.github.tavantuan24.asalife.fixtures

import io.github.tavantuan24.asalife.AsaLifeApplication
import io.github.tavantuan24.asalife.app.AppContainer
import io.github.tavantuan24.asalife.feature.settings.AmiVoiceSettings
import io.github.tavantuan24.asalife.di.AndroidAppContainer
import io.github.tavantuan24.asalife.domain.model.CompanionEquipment
import io.github.tavantuan24.asalife.domain.model.ConsumeResult
import io.github.tavantuan24.asalife.domain.model.CompleteQuestResult
import io.github.tavantuan24.asalife.domain.model.DailyQuest
import io.github.tavantuan24.asalife.domain.model.EquipResult
import io.github.tavantuan24.asalife.domain.model.HomeSnapshot
import io.github.tavantuan24.asalife.domain.model.PurchaseResult
import io.github.tavantuan24.asalife.domain.model.ShopSnapshot
import io.github.tavantuan24.asalife.domain.model.UserProfile
import io.github.tavantuan24.asalife.domain.model.WalletTransaction
import io.github.tavantuan24.asalife.domain.repository.CompanionRepository
import io.github.tavantuan24.asalife.domain.repository.ProfileRepository
import io.github.tavantuan24.asalife.domain.repository.QuestRepository
import io.github.tavantuan24.asalife.domain.repository.ShopRepository
import io.github.tavantuan24.asalife.domain.repository.WalletRepository
import io.github.tavantuan24.asalife.domain.time.LocalDayObserver
import io.github.tavantuan24.asalife.domain.time.TimeEnvironment
import io.github.tavantuan24.asalife.domain.time.TimeSnapshot
import io.github.tavantuan24.asalife.domain.time.TimeZoneProvider
import io.github.tavantuan24.asalife.domain.usecase.CompleteQuestUseCase
import io.github.tavantuan24.asalife.domain.usecase.ConsumeItemUseCase
import io.github.tavantuan24.asalife.domain.usecase.EquipItemUseCase
import io.github.tavantuan24.asalife.domain.usecase.ObserveWalletUseCase
import io.github.tavantuan24.asalife.domain.usecase.PurchaseItemUseCase
import io.github.tavantuan24.asalife.feature.home.AsaInteractionController
import androidx.work.testing.WorkManagerTestInitHelper
import io.github.tavantuan24.asalife.platform.NoOpNudgeScheduler
import io.github.tavantuan24.asalife.platform.UnsupportedAlarmScheduler
import io.github.tavantuan24.asalife.platform.UnsupportedCompanionChatGateway
import io.github.tavantuan24.asalife.platform.UnsupportedOverlayController
import io.github.tavantuan24.asalife.platform.UnsupportedReason
import io.github.tavantuan24.asalife.platform.UnsupportedSpeechEngine
import java.io.File
import java.nio.file.Files
import android.os.Looper
import org.robolectric.shadows.ShadowLooper
import java.util.concurrent.TimeUnit
import kotlin.time.Clock
import kotlin.time.Instant
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone

open class TestAsaLifeApplication : AsaLifeApplication() {
    protected open val finishOnboarding: Boolean = true
    protected open val scheduleInterpretationAvailable: Boolean = false

    protected open fun scheduleInterpreterOverride(): io.github.tavantuan24.asalife.data.remote.ScheduleInterpreter? = null

    protected open fun welcomeProbes(): WelcomeProbeOverrides? = null

    override fun installWorkManager() {
        if (androidx.work.WorkManager.isInitialized()) return
        WorkManagerTestInitHelper.initializeTestWorkManager(this)
    }

    var epochMillis: Long = 1_793_707_200_000L
    var zoneId: String = "UTC"
    val controlledTime: TimeEnvironment = TimeEnvironment(
        clock = object : Clock {
            override fun now(): Instant = Instant.fromEpochMilliseconds(epochMillis)
        },
        timeZoneProvider = TimeZoneProvider { TimeZone.of(zoneId) },
    )

    var databaseDir: File? = null
        protected set

    override fun createContainer(): AndroidAppContainer {
        val dir = databaseDir ?: Files.createTempDirectory("asalife-ui").toFile().also { databaseDir = it }
        val probes = welcomeProbes()
        val container = AndroidAppContainer(
            context = this,
            databaseFile = File(dir, "asalife.db"),
            timeEnvironment = controlledTime,
            scheduler = probes?.scheduler ?: NoOpNudgeScheduler,
            chatGatewayOverride = probes?.chat,
            deleteRemoteOverride = probes?.deleteRemote,
            scheduleInterpreterOverride = probes?.schedule ?: scheduleInterpreterOverride(),
            speechEngineOverride = probes?.speech,
            alarmPermissionOverride = probes?.alarms,
            overlayPermissionOverride = probes?.overlay,
            notificationConsentOverride = probes?.consent,
            scheduleInterpretationAvailable = scheduleInterpretationAvailable,
            driver = HostSqliteDriver(),
        )
        if (finishOnboarding) {
            runBlocking {
                val profile = container.profileRepository.initialize()
                container.database.profileDao().updateDetails(
                    id = profile.id,
                    displayName = profile.displayName,
                    gender = "FEMALE",
                    ageYears = 21,
                    occupation = "sinh viên",
                    workSchedule = profile.workSchedule,
                    nameProvided = true,
                )
                container.database.settingsDao().setOnboardingComplete(profile.id, true)
                container.database.settingsDao().setProfileIncomplete(profile.id, false)
            }
        }
        return container
    }

    fun deleteDatabaseDir() {
        closeContainer()
        databaseDir?.deleteRecursively()
        databaseDir = null
    }

    override fun closeContainer() {
        // scenario.close() cancels collectors on the main looper. Let that run
        // while the pool is still open so they do not query after close.
        if (Looper.myLooper() == Looper.getMainLooper()) {
            // Bound the idle. An open collector can repost forever, and an
            // unbounded idle then never returns.
            ShadowLooper.idleMainLooper(50, TimeUnit.MILLISECONDS)
        }
        super.closeContainer()
        absorbClosedPoolOnMain()
    }

    /**
     * A query that loses the race with [close] posts "Connection pool is closed"
     * onto the main looper. Robolectric then fails whichever test idles next.
     * Drain that error here and repair the looper.
     */
    private fun absorbClosedPoolOnMain() {
        if (Looper.myLooper() != Looper.getMainLooper()) return
        var drains = 2
        while (drains > 0) {
            drains -= 1
            val error = runCatching { ShadowLooper.idleMainLooper(50, TimeUnit.MILLISECONDS) }.exceptionOrNull()
            if (error == null) continue
            if (!error.isClosedPool()) throw error
            org.robolectric.Shadows.shadowOf(Looper.getMainLooper()).reset()
        }
    }
}

private fun Throwable.isClosedPool(): Boolean {
    var current: Throwable? = this
    while (current != null) {
        if (current.message?.contains("Connection pool is closed") == true) return true
        current = current.cause
    }
    return false
}

open class FreshInstallApplication : TestAsaLifeApplication() {
    override val finishOnboarding: Boolean = false
}

class MissingAgeApplication : TestAsaLifeApplication() {
    override fun createContainer(): AndroidAppContainer {
        val container = super.createContainer()
        runBlocking {
            val database = container.database
            val profile = database.profileDao().findProfile()!!
            database.profileDao().updateDetails(
                id = profile.id,
                displayName = "Lan",
                gender = "FEMALE",
                ageYears = null,
                occupation = "sinh viên",
                workSchedule = null,
                nameProvided = true,
            )
            database.settingsDao().setOnboardingComplete(profile.id, true)
            database.settingsDao().setProfileIncomplete(profile.id, true)
        }
        return container
    }
}

class CompleteProfileApplication : TestAsaLifeApplication() {
    override fun createContainer(): AndroidAppContainer {
        val container = super.createContainer()
        runBlocking {
            val database = container.database
            val profile = database.profileDao().findProfile()!!
            database.profileDao().updateDetails(
                id = profile.id,
                displayName = "Lan",
                gender = "FEMALE",
                ageYears = 21,
                occupation = "sinh viên",
                workSchedule = "ca sáng",
                nameProvided = true,
            )
            database.settingsDao().setOnboardingComplete(profile.id, true)
            database.settingsDao().setProfileIncomplete(profile.id, false)
        }
        return container
    }
}

/**
 * Screenshot tests replace the activity content and must not open SQLite.
 * A second Robolectric sandbox cannot load the bundled native library again.
 */
class RenderHostApplication : AsaLifeApplication() {
    override fun usesRealDatabase(): Boolean = false

    override fun startUnlockedWork() {
        // Screenshot hosts must not open Room. A second Robolectric sandbox
        // cannot load the bundled SQLite native library again.
    }

    override fun installWorkManager() {
        if (androidx.work.WorkManager.isInitialized()) return
        WorkManagerTestInitHelper.initializeTestWorkManager(this)
    }

    override val appContainer: AppContainer = presentationContainer(
        object : ProfileRepository {
            private val profile = UserProfile(id = "render", displayName = "Bạn", preferredMode = "UNSET", createdAt = 0L)
            override suspend fun initialize(): UserProfile = profile
            override fun observeHome(): Flow<HomeSnapshot?> = flowOf(HomeSnapshot(profile, 50L))
        },
    )
}

fun presentationContainer(
    profileRepository: ProfileRepository,
    amiVoice: AmiVoiceSettings? = null,
): AppContainer {
    val wallet = object : WalletRepository {
        override fun observeBalance(userId: String): Flow<Long> = flowOf(0L)
        override fun observeHistory(userId: String): Flow<List<WalletTransaction>> = emptyFlow()
    }
    val quests = object : QuestRepository {
        override suspend fun prepareDay(userId: String): TimeSnapshot = error("unused")
        override fun observeDay(userId: String, date: LocalDate): Flow<List<DailyQuest>> = emptyFlow()
        override suspend fun complete(
            userId: String,
            questId: String,
            displayedDate: LocalDate,
            attemptId: String,
        ): CompleteQuestResult = error("unused")
    }
    val shop = object : ShopRepository {
        override fun observeShop(userId: String): Flow<ShopSnapshot> = flowOf(
            ShopSnapshot(0L, emptyList(), emptyList(), CompanionEquipment()),
        )
        override suspend fun purchase(userId: String, itemId: String, operationId: String): PurchaseResult =
            error("unused")

        override suspend fun consume(userId: String, itemId: String, operationId: String): ConsumeResult =
            error("unused")
    }
    val companion = object : CompanionRepository {
        override fun observeEquipment(userId: String): Flow<CompanionEquipment> = flowOf(CompanionEquipment())
        override suspend fun equip(userId: String, itemId: String): EquipResult = error("unused")
    }
    val time = TimeEnvironment(Clock.System, TimeZoneProvider { TimeZone.UTC })
    val reason = UnsupportedReason.NOT_IN_SPRINT
    return AppContainer(
        profileRepository = profileRepository,
        questRepository = quests,
        walletRepository = wallet,
        shopRepository = shop,
        companionRepository = companion,
        observeWallet = ObserveWalletUseCase(wallet),
        completeQuest = CompleteQuestUseCase(quests),
        purchaseItem = PurchaseItemUseCase(shop),
        equipItem = EquipItemUseCase(companion),
        consumeItem = ConsumeItemUseCase(shop),
        character = AsaInteractionController(time),
        localDayObserver = LocalDayObserver(time),
        timeEnvironment = time,
        alarmScheduler = UnsupportedAlarmScheduler(reason),
        overlayController = UnsupportedOverlayController(reason),
        speechEngine = UnsupportedSpeechEngine(reason),
        companionChatGateway = UnsupportedCompanionChatGateway(reason),
        amiVoice = amiVoice,
    )
}
