package io.github.tavantuan24.asalife.fixtures

import io.github.tavantuan24.asalife.AsaLifeApplication
import io.github.tavantuan24.asalife.app.AppContainer
import io.github.tavantuan24.asalife.di.AndroidAppContainer
import io.github.tavantuan24.asalife.domain.model.UserProfile
import io.github.tavantuan24.asalife.domain.repository.ProfileRepository
import io.github.tavantuan24.asalife.domain.time.TimeEnvironment
import io.github.tavantuan24.asalife.domain.time.TimeZoneProvider
import io.github.tavantuan24.asalife.platform.UnsupportedAlarmScheduler
import io.github.tavantuan24.asalife.platform.UnsupportedCompanionChatGateway
import io.github.tavantuan24.asalife.platform.UnsupportedOverlayController
import io.github.tavantuan24.asalife.platform.UnsupportedReason
import io.github.tavantuan24.asalife.platform.UnsupportedSpeechEngine
import java.io.File
import java.nio.file.Files
import kotlin.time.Clock
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.datetime.TimeZone

class TestAsaLifeApplication : AsaLifeApplication() {
    var databaseDir: File? = null
        private set

    override fun createContainer(): AndroidAppContainer {
        val dir = Files.createTempDirectory("asalife-ui").toFile()
        databaseDir = dir
        return AndroidAppContainer(
            context = this,
            databaseFile = File(dir, "asalife.db"),
        )
    }

    fun deleteDatabaseDir() {
        closeContainer()
        databaseDir?.deleteRecursively()
        databaseDir = null
    }
}

/**
 * Screenshot tests replace the activity content and must not open SQLite.
 * A second Robolectric sandbox cannot load the bundled native library again.
 */
class RenderHostApplication : AsaLifeApplication() {
    override val appContainer: AppContainer = fakeContainer()

    private fun fakeContainer(): AppContainer {
        val profile = UserProfile(id = "render", displayName = "Bạn", preferredMode = "UNSET", createdAt = 0L)
        val repository = object : ProfileRepository {
            override suspend fun initialize(): UserProfile = profile
            override fun observeHome(): Flow<io.github.tavantuan24.asalife.domain.model.HomeSnapshot?> =
                flowOf(io.github.tavantuan24.asalife.domain.model.HomeSnapshot(profile, 50L))
        }
        val reason = UnsupportedReason.NOT_IN_SPRINT
        return AppContainer(
            profileRepository = repository,
            timeEnvironment = TimeEnvironment(Clock.System, TimeZoneProvider { TimeZone.UTC }),
            alarmScheduler = UnsupportedAlarmScheduler(reason),
            overlayController = UnsupportedOverlayController(reason),
            speechEngine = UnsupportedSpeechEngine(reason),
            companionChatGateway = UnsupportedCompanionChatGateway(reason),
        )
    }
}
