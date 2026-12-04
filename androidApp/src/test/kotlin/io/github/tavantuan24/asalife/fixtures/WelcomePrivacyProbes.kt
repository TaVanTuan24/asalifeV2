package io.github.tavantuan24.asalife.fixtures

import io.github.tavantuan24.asalife.alarm.AndroidAlarmPermissions
import io.github.tavantuan24.asalife.domain.schedule.InterpretOutcome
import io.github.tavantuan24.asalife.domain.schedule.ScheduleInterpreter
import io.github.tavantuan24.asalife.nudge.AndroidNotificationConsent
import io.github.tavantuan24.asalife.overlay.AndroidOverlayPermissions
import io.github.tavantuan24.asalife.platform.AlarmPermissionMonitor
import io.github.tavantuan24.asalife.platform.AlarmPermissionSnapshot
import io.github.tavantuan24.asalife.platform.ChatMessage
import io.github.tavantuan24.asalife.platform.ChatResult
import io.github.tavantuan24.asalife.platform.CompanionChatGateway
import io.github.tavantuan24.asalife.platform.CompanionContext
import io.github.tavantuan24.asalife.platform.NotificationConsent
import io.github.tavantuan24.asalife.platform.NudgeEnqueue
import io.github.tavantuan24.asalife.platform.NudgeScheduler
import io.github.tavantuan24.asalife.platform.OverlayPermissionMonitor
import io.github.tavantuan24.asalife.platform.OverlayPermissionSnapshot
import io.github.tavantuan24.asalife.platform.SpeechEngine
import io.github.tavantuan24.asalife.platform.SpeechResult
import java.net.Proxy
import java.net.ProxySelector
import java.net.SocketAddress
import java.net.URI

class WelcomeProbeOverrides(
    val chat: CompanionChatGateway,
    val deleteRemote: suspend (String) -> Boolean,
    val schedule: ScheduleInterpreter,
    val speech: SpeechEngine,
    val alarms: AlarmPermissionMonitor,
    val overlay: OverlayPermissionMonitor,
    val consent: NotificationConsent,
    val scheduler: NudgeScheduler,
)

internal class RecordingChatGateway(
    private val calls: MutableList<String>,
) : CompanionChatGateway {
    override suspend fun reply(messages: List<ChatMessage>, context: CompanionContext): ChatResult {
        calls += "chat.reply"
        return ChatResult.Failure("recorded")
    }
}

internal class RecordingScheduleInterpreter(
    private val calls: MutableList<String>,
) : ScheduleInterpreter {
    override suspend fun interpret(text: String): InterpretOutcome {
        calls += "schedule.interpret"
        return InterpretOutcome.Failed("recorded")
    }
}

internal class RecordingSpeechEngine(
    private val calls: MutableList<String>,
) : SpeechEngine {
    override suspend fun speak(text: String): SpeechResult {
        calls += "speech.speak"
        return SpeechResult.Failure("recorded")
    }

    override fun stop() {
        calls += "speech.stop"
    }
}

internal class RecordingAlarmPermissions(
    private val delegate: AlarmPermissionMonitor,
    private val calls: MutableList<String>,
) : AlarmPermissionMonitor {
    override fun current(): AlarmPermissionSnapshot = delegate.current()

    override fun openExactAlarmSettings() {
        calls += "alarm.openExactAlarmSettings"
        delegate.openExactAlarmSettings()
    }

    override fun openNotificationSettings() {
        calls += "alarm.openNotificationSettings"
        delegate.openNotificationSettings()
    }

    override fun openFullScreenIntentSettings() {
        calls += "alarm.openFullScreenIntentSettings"
        delegate.openFullScreenIntentSettings()
    }

    override fun openBatterySettings() {
        calls += "alarm.openBatterySettings"
        delegate.openBatterySettings()
    }

    override fun requestNotifications() {
        calls += "alarm.requestNotifications"
        delegate.requestNotifications()
    }
}

internal class RecordingOverlayPermissions(
    private val delegate: OverlayPermissionMonitor,
    private val calls: MutableList<String>,
) : OverlayPermissionMonitor {
    override fun current(): OverlayPermissionSnapshot = delegate.current()

    override suspend fun requestOverlayPermission(): io.github.tavantuan24.asalife.platform.OverlayPermissionResult {
        calls += "overlay.openOverlaySettings"
        return delegate.requestOverlayPermission()
    }

    override fun requestNotifications() {
        calls += "overlay.requestNotifications"
        delegate.requestNotifications()
    }
}

internal class RecordingNotificationConsent(
    private val delegate: NotificationConsent,
    private val calls: MutableList<String>,
) : NotificationConsent {
    override fun granted(): Boolean = delegate.granted()

    override fun request(onResult: (Boolean) -> Unit) {
        calls += "consent.request"
        delegate.request(onResult)
    }
}

internal class RecordingNudgeScheduler(
    private val calls: MutableList<String>,
) : NudgeScheduler {
    override fun enqueue(delayMillis: Long, kind: String, policy: NudgeEnqueue) {
        calls += "nudge.enqueue"
    }

    override fun cancel() {
        calls += "nudge.cancel"
    }
}

/**
 * Probes are installed while the process starts, before the activity launches.
 */
class RecordingWelcomeApplication : FreshInstallApplication() {
    val calls: MutableList<String> = mutableListOf()
    val network: MutableList<URI> = mutableListOf()
    private var previousSelector: ProxySelector? = null
    private var probeInstalled = false

    override fun onCreate() {
        installNetworkProbe()
        super.onCreate()
    }

    fun restoreNetwork() {
        if (!probeInstalled) return
        ProxySelector.setDefault(previousSelector)
        probeInstalled = false
    }

    override fun welcomeProbes(): WelcomeProbeOverrides {
        return WelcomeProbeOverrides(
            chat = RecordingChatGateway(calls),
            deleteRemote = {
                calls += "chat.delete"
                false
            },
            schedule = RecordingScheduleInterpreter(calls),
            speech = RecordingSpeechEngine(calls),
            alarms = RecordingAlarmPermissions(AndroidAlarmPermissions(this), calls),
            overlay = RecordingOverlayPermissions(AndroidOverlayPermissions(this), calls),
            consent = RecordingNotificationConsent(AndroidNotificationConsent(this), calls),
            scheduler = RecordingNudgeScheduler(calls),
        )
    }

    private fun installNetworkProbe() {
        if (probeInstalled) return
        probeInstalled = true
        val fallback = ProxySelector.getDefault()
        previousSelector = fallback
        ProxySelector.setDefault(object : ProxySelector() {
            override fun select(uri: URI?): List<Proxy> {
                if (uri != null) network += uri
                return fallback?.select(uri) ?: listOf(Proxy.NO_PROXY)
            }

            override fun connectFailed(uri: URI?, sa: SocketAddress?, ioe: java.io.IOException?) {
                fallback?.connectFailed(uri, sa, ioe)
            }
        })
    }
}

class RecordingHomeApplication : TestAsaLifeApplication() {
    val calls: MutableList<String> = mutableListOf()
    val network: MutableList<URI> = mutableListOf()
    private var previousSelector: ProxySelector? = null
    private var probeInstalled = false

    override fun onCreate() {
        installNetworkProbe()
        super.onCreate()
    }

    fun restoreNetwork() {
        if (!probeInstalled) return
        ProxySelector.setDefault(previousSelector)
        probeInstalled = false
    }

    override fun welcomeProbes(): WelcomeProbeOverrides {
        return WelcomeProbeOverrides(
            chat = RecordingChatGateway(calls),
            deleteRemote = {
                calls += "chat.delete"
                false
            },
            schedule = RecordingScheduleInterpreter(calls),
            speech = RecordingSpeechEngine(calls),
            alarms = RecordingAlarmPermissions(AndroidAlarmPermissions(this), calls),
            overlay = RecordingOverlayPermissions(AndroidOverlayPermissions(this), calls),
            consent = RecordingNotificationConsent(AndroidNotificationConsent(this), calls),
            scheduler = RecordingNudgeScheduler(calls),
        )
    }

    private fun installNetworkProbe() {
        if (probeInstalled) return
        probeInstalled = true
        val fallback = ProxySelector.getDefault()
        previousSelector = fallback
        ProxySelector.setDefault(object : ProxySelector() {
            override fun select(uri: URI?): List<Proxy> {
                if (uri != null) network += uri
                return fallback?.select(uri) ?: listOf(Proxy.NO_PROXY)
            }

            override fun connectFailed(uri: URI?, sa: SocketAddress?, ioe: java.io.IOException?) {
                fallback?.connectFailed(uri, sa, ioe)
            }
        })
    }
}
