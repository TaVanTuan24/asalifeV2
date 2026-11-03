package io.github.tavantuan24.asalife.di

import android.content.Context
import io.github.tavantuan24.asalife.app.AppContainer
import io.github.tavantuan24.asalife.data.local.AsaLifeDatabase
import io.github.tavantuan24.asalife.data.local.createAndroidDatabase
import io.github.tavantuan24.asalife.data.repository.RoomProfileRepository
import io.github.tavantuan24.asalife.domain.repository.ProfileRepository
import io.github.tavantuan24.asalife.domain.time.TimeEnvironment
import io.github.tavantuan24.asalife.domain.time.createAndroidTimeEnvironment
import io.github.tavantuan24.asalife.platform.AlarmScheduler
import io.github.tavantuan24.asalife.platform.CompanionChatGateway
import io.github.tavantuan24.asalife.platform.OverlayController
import io.github.tavantuan24.asalife.platform.SpeechEngine
import java.io.Closeable
import java.io.File
import kotlin.coroutines.CoroutineContext
import kotlinx.coroutines.Dispatchers

class AndroidAppContainer(
    context: Context,
    databaseFile: File = context.applicationContext.getDatabasePath("asalife.db"),
    val timeEnvironment: TimeEnvironment = createAndroidTimeEnvironment(),
    queryContext: CoroutineContext = Dispatchers.IO,
) : Closeable {
    val database: AsaLifeDatabase = createAndroidDatabase(
        context = context,
        databaseFile = databaseFile,
        queryContext = queryContext,
    )
    val profileRepository: ProfileRepository = RoomProfileRepository(database, timeEnvironment)
    val alarmScheduler: AlarmScheduler = AndroidSprint0AlarmScheduler()
    val overlayController: OverlayController = AndroidSprint0OverlayController()
    val speechEngine: SpeechEngine = AndroidSprint0SpeechEngine()
    val companionChatGateway: CompanionChatGateway = AndroidSprint0CompanionChatGateway()
    val container: AppContainer = AppContainer(
        profileRepository = profileRepository,
        timeEnvironment = timeEnvironment,
        alarmScheduler = alarmScheduler,
        overlayController = overlayController,
        speechEngine = speechEngine,
        companionChatGateway = companionChatGateway,
    )

    override fun close() {
        database.close()
    }
}
