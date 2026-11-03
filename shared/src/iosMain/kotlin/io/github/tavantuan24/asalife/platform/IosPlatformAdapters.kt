package io.github.tavantuan24.asalife.platform

class IosUnsupportedAlarmScheduler :
    AlarmScheduler by UnsupportedAlarmScheduler(UnsupportedReason.PLATFORM_UNSUPPORTED)

class IosUnsupportedOverlayController :
    OverlayController by UnsupportedOverlayController(UnsupportedReason.PLATFORM_UNSUPPORTED)

class IosUnsupportedSpeechEngine :
    SpeechEngine by UnsupportedSpeechEngine(UnsupportedReason.PLATFORM_UNSUPPORTED)

class IosUnsupportedRemoteChatGateway :
    CompanionChatGateway by UnsupportedCompanionChatGateway(UnsupportedReason.PLATFORM_UNSUPPORTED)
