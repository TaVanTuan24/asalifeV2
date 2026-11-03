package io.github.tavantuan24.asalife.app

import io.github.tavantuan24.asalife.domain.repository.ProfileRepository
import io.github.tavantuan24.asalife.domain.time.TimeEnvironment
import io.github.tavantuan24.asalife.platform.AlarmScheduler
import io.github.tavantuan24.asalife.platform.CompanionChatGateway
import io.github.tavantuan24.asalife.platform.OverlayController
import io.github.tavantuan24.asalife.platform.SpeechEngine

class AppContainer(
    val profileRepository: ProfileRepository,
    val timeEnvironment: TimeEnvironment,
    val alarmScheduler: AlarmScheduler,
    val overlayController: OverlayController,
    val speechEngine: SpeechEngine,
    val companionChatGateway: CompanionChatGateway,
)
