package io.github.tavantuan24.asalife.platform

enum class NudgeEnqueue {
    REPLACE,
    APPEND,
    KEEP,
}

interface NudgeScheduler {
    fun enqueue(delayMillis: Long, kind: String, policy: NudgeEnqueue)

    fun cancel()

    fun hasPending(): Boolean = false
}

object NoOpNudgeScheduler : NudgeScheduler {
    override fun enqueue(delayMillis: Long, kind: String, policy: NudgeEnqueue) = Unit

    override fun cancel() = Unit
}

interface NotificationConsent {
    fun granted(): Boolean

    fun request(onResult: (Boolean) -> Unit)

    /** True when [request] shows the system prompt in place; false when it would only open settings. */
    fun canPrompt(): Boolean = false
}

object UnavailableNotificationConsent : NotificationConsent {
    override fun granted(): Boolean = false

    override fun request(onResult: (Boolean) -> Unit) {
        onResult(false)
    }
}
