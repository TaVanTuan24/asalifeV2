package io.github.tavantuan24.asalife.platform

class UnsupportedAlarmScheduler(
    private val reason: UnsupportedReason,
) : AlarmScheduler {
    override suspend fun schedule(rule: AlarmRule): ScheduleResult = ScheduleResult.Unsupported(reason)

    override suspend fun scheduleSnooze(
        alarmId: String,
        triggerAtEpochMillis: Long,
        originEpochMillis: Long,
    ): ScheduleResult = ScheduleResult.Unsupported(reason)

    override suspend fun cancel(alarmId: String) = Unit

    override fun capability(): AlarmCapability = AlarmCapability.Unavailable(reason)
}

class UnsupportedOverlayController(
    private val reason: UnsupportedReason,
) : OverlayController {
    override fun isAvailable(): Boolean = false

    override suspend fun enable(): OverlayResult = OverlayResult.Unsupported(reason)

    override suspend fun disable() = Unit
}

class UnsupportedSpeechEngine(
    private val reason: UnsupportedReason,
) : SpeechEngine {
    override suspend fun speak(text: String): SpeechResult = SpeechResult.Unsupported(reason)

    override fun stop() = Unit
}

class UnsupportedCompanionChatGateway(
    private val reason: UnsupportedReason,
) : CompanionChatGateway {
    override suspend fun reply(messages: List<ChatMessage>, context: CompanionContext): ChatResult =
        ChatResult.Unsupported(reason)
}
