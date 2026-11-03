package io.github.tavantuan24.asalife.di

import io.github.tavantuan24.asalife.platform.AlarmScheduler
import io.github.tavantuan24.asalife.platform.CompanionChatGateway
import io.github.tavantuan24.asalife.platform.OverlayController
import io.github.tavantuan24.asalife.platform.SpeechEngine
import io.github.tavantuan24.asalife.platform.UnsupportedAlarmScheduler
import io.github.tavantuan24.asalife.platform.UnsupportedCompanionChatGateway
import io.github.tavantuan24.asalife.platform.UnsupportedOverlayController
import io.github.tavantuan24.asalife.platform.UnsupportedReason
import io.github.tavantuan24.asalife.platform.UnsupportedSpeechEngine

class AndroidSprint0AlarmScheduler :
    AlarmScheduler by UnsupportedAlarmScheduler(UnsupportedReason.NOT_IN_SPRINT)

class AndroidSprint0OverlayController :
    OverlayController by UnsupportedOverlayController(UnsupportedReason.NOT_IN_SPRINT)

class AndroidSprint0SpeechEngine :
    SpeechEngine by UnsupportedSpeechEngine(UnsupportedReason.NOT_IN_SPRINT)

class AndroidSprint0CompanionChatGateway :
    CompanionChatGateway by UnsupportedCompanionChatGateway(UnsupportedReason.NOT_IN_SPRINT)
