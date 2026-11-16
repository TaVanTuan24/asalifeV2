package io.github.tavantuan24.asalife.overlay

import android.app.AppOpsManager
import android.app.KeyguardManager
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.content.res.Configuration
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.provider.Settings
import android.view.WindowManager
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.ProcessLifecycleOwner
import io.github.tavantuan24.asalife.AsaLifeApplication
import io.github.tavantuan24.asalife.MainActivity
import io.github.tavantuan24.asalife.domain.overlay.BubbleActionResult
import io.github.tavantuan24.asalife.domain.overlay.BubbleEdge
import io.github.tavantuan24.asalife.domain.overlay.BubbleFreePosition
import io.github.tavantuan24.asalife.domain.overlay.BubbleQuickAction
import io.github.tavantuan24.asalife.domain.overlay.BubbleQuickActions
import io.github.tavantuan24.asalife.domain.overlay.BubbleRoutes
import io.github.tavantuan24.asalife.domain.overlay.FloatingAsaEvent
import io.github.tavantuan24.asalife.domain.overlay.FloatingAsaGreeting
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

class FloatingAsaService : Service() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val mainHandler = Handler(Looper.getMainLooper())
    private val greeting = FloatingAsaGreeting()
    private lateinit var notifier: OverlayNotifier
    internal lateinit var host: OverlayWindowHost
        private set
    private lateinit var foreground: FloatingAsaForegroundController
    private var observeJob: Job? = null
    private var appearanceJob: Job? = null
    @Volatile
    private var userId: String? = null
    private var screenReceiver: BroadcastReceiver? = null
    private var opListener: AppOpsManager.OnOpChangedListener? = null
    private var processObserver: DefaultLifecycleObserver? = null
    private var started = false
    private val writes = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val hub: FloatingAsaHub
        get() = (application as AsaLifeApplication).floatingAsaHub

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        notifier = OverlayNotifier(this)
        notifier.ensureChannel()
        foreground = FloatingAsaForegroundController(hub)
        val windowManager = getSystemService(WindowManager::class.java)
        host = OverlayWindowHost(
            context = this,
            windowManager = windowManager,
            lifecycleOwner = OverlayLifecycleOwner(),
            onRevoked = { revoke() },
            onPlaced = { position -> persist(position) },
            onTap = { onBubbleTap() },
            onAction = { action -> onQuickAction(action) },
        )
        registerScreenReceiver()
        registerAppOps()
        registerProcessLifecycle()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            OverlayIntents.ACTION_STOP -> {
                enterForeground(notifier.ongoing(hidden = true))
                stopFromUser()
                return START_NOT_STICKY
            }
            OverlayIntents.ACTION_HIDE -> {
                if (!ensureForeground()) return START_NOT_STICKY
                foreground.onUserHide()
                host.hide()
                refreshNotification()
                return START_NOT_STICKY
            }
            OverlayIntents.ACTION_SHOW -> {
                if (!started) {
                    if (!ensureForeground()) return START_NOT_STICKY
                } else if (!enterForeground(notifier.ongoing(hidden = !host.isAttached()))) {
                    hub.reduce(FloatingAsaEvent.StartFailed("foreground"))
                    stopSelf()
                    return START_NOT_STICKY
                }
                foreground.onUserShow()
                showIfAllowed()
                refreshNotification()
                return START_NOT_STICKY
            }
        }
        if (!ensureForeground()) return START_NOT_STICKY
        showIfAllowed()
        refreshNotification()
        return START_NOT_STICKY
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        if (!Settings.canDrawOverlays(this)) {
            revoke()
            return
        }
        host.relayout()
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        host.hide()
        refreshNotification()
        super.onTaskRemoved(rootIntent)
    }

    override fun onDestroy() {
        processObserver?.let { ProcessLifecycleOwner.get().lifecycle.removeObserver(it) }
        processObserver = null
        screenReceiver?.let { runCatching { unregisterReceiver(it) } }
        screenReceiver = null
        opListener?.let { listener ->
            runCatching {
                getSystemService(AppOpsManager::class.java).stopWatchingMode(listener)
            }
        }
        opListener = null
        host.destroy()
        hub.reduce(FloatingAsaEvent.ServiceKilled)
        scope.cancel()
        super.onDestroy()
    }

    private suspend fun restoreFromPreferences() {
        val app = application as? AsaLifeApplication ?: return
        val container = app.ownedContainer
        val profile = container.profileRepository.initialize()
        userId = profile.id
        startScheduleAppearance(profile.id)
        val prefs = container.overlayPreferences.read(profile.id)
        host.ui.size = prefs.size
        host.freePosition = BubbleFreePosition(prefs.xFraction, prefs.yFraction)
        host.ui.edge = if (prefs.xFraction >= 0.5f) BubbleEdge.RIGHT else BubbleEdge.LEFT
        showIfAllowed()
        refreshNotification()
        container.overlayPreferences.observe(profile.id).collect { updated ->
            val sizeChanged = host.ui.size != updated.size
            host.ui.size = updated.size
            val moved = updated.xFraction != host.freePosition.xFraction || updated.yFraction != host.freePosition.yFraction
            if (moved) {
                host.freePosition = BubbleFreePosition(updated.xFraction, updated.yFraction)
                host.ui.edge = if (updated.xFraction >= 0.5f) BubbleEdge.RIGHT else BubbleEdge.LEFT
            }
            if (sizeChanged || moved || host.isAttached()) host.relayout()
        }
    }

    private fun startScheduleAppearance(profileId: String) {
        val app = application as? AsaLifeApplication ?: return
        val container = app.ownedContainer
        appearanceJob?.cancel()
        appearanceJob = scope.launch(Dispatchers.Default) {
            runCatching {
                FloatingAsaScheduleMonitor(
                    schedule = container.container.scheduleRepository,
                    equipment = container.companionRepository,
                    alarms = container.alarmRepository,
                    time = container.timeEnvironment,
                    onAppearance = { host.ui.appearance = it },
                ).run(profileId)
            }.onFailure { error ->
                if (error is kotlin.coroutines.cancellation.CancellationException) throw error
                android.util.Log.i(FloatingAsaHub.TAG, "schedule appearance stopped: ${error.javaClass.simpleName}")
            }
        }
    }

    private fun showIfAllowed() {
        if (!Settings.canDrawOverlays(this)) {
            revoke()
            return
        }
        if (foreground.shouldAttach(true)) host.showRemembered() else host.hide()
    }

    internal fun onBubbleTap() {
        // A second tap closes the shortcuts; Asa only greets when they open.
        val opening = !host.ui.panelOpen
        host.ui.panelOpen = opening
        if (opening) host.ui.line = greeting.onTap()
    }

    internal fun onQuickAction(action: BubbleQuickAction) {
        when (val result = BubbleQuickActions.perform(action)) {
            is BubbleActionResult.Open -> {
                host.ui.panelOpen = false
                openRoute(result.route)
            }
            BubbleActionResult.Hide -> {
                foreground.onUserHide()
                host.hide()
                refreshNotification()
            }
            BubbleActionResult.Stop -> stopFromUser()
        }
    }

    private fun openRoute(route: String) {
        val allowed = BubbleRoutes.parse(route) ?: return
        val intent = Intent(this, MainActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            putExtra(BubbleRoutes.EXTRA, allowed)
        }
        runCatching { startActivity(intent) }
    }

    private fun stopFromUser() {
        writeEnabled(false)
        hub.reduce(FloatingAsaEvent.UserClose)
        runCatching { stopForeground(STOP_FOREGROUND_REMOVE) }
        stopSelf()
    }

    private fun persist(position: BubbleFreePosition) {
        val id = userId ?: return
        val app = application as? AsaLifeApplication ?: return
        scope.launch {
            app.ownedContainer.overlayPreferences.setPlacement(id, host.ui.size, position.xFraction, position.yFraction)
        }
    }

    private fun revoke() {
        hub.reduce(FloatingAsaEvent.PermissionRevoked)
        host.hide()
        writeEnabled(false)
        runCatching { stopForeground(STOP_FOREGROUND_REMOVE) }
        stopSelf()
    }

    private fun writeEnabled(enabled: Boolean) {
        val app = application as? AsaLifeApplication ?: return
        writes.launch {
            runCatching {
                val id = userId ?: app.ownedContainer.profileRepository.initialize().id
                userId = id
                app.ownedContainer.overlayPreferences.setEnabled(id, enabled)
            }
        }
    }

    /**
     * A start from [android.content.Context.startForegroundService] must call
     * [startForeground] before any early return. Permission loss after that
     * still posts the notification, then removes it and stops.
     */
    private fun ensureForeground(): Boolean {
        if (!enterForeground(notifier.ongoing(hidden = true))) {
            hub.reduce(FloatingAsaEvent.StartFailed("foreground"))
            stopSelf()
            return false
        }
        if (!Settings.canDrawOverlays(this)) {
            revoke()
            return false
        }
        if (!started) {
            if (ProcessLifecycleOwner.get().lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)) {
                foreground.onProcessStart()
            }
            hub.reduce(FloatingAsaEvent.ServiceStarted)
            started = true
            observeJob = scope.launch { restoreFromPreferences() }
        }
        return true
    }

    private fun refreshNotification() {
        if (!started && !Settings.canDrawOverlays(this)) return
        val hidden = !host.isAttached()
        runCatching {
            val manager = getSystemService(android.app.NotificationManager::class.java)
            manager.notify(OverlayIntents.NOTIFICATION_ID, notifier.ongoing(hidden))
        }
    }

    private fun enterForeground(notification: android.app.Notification): Boolean =
        runCatching {
            if (Build.VERSION.SDK_INT >= 34) {
                startForeground(
                    OverlayIntents.NOTIFICATION_ID,
                    notification,
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE,
                )
            } else {
                startForeground(OverlayIntents.NOTIFICATION_ID, notification)
            }
        }.isSuccess

    private fun registerScreenReceiver() {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context?, intent: Intent?) {
                when (intent?.action) {
                    Intent.ACTION_SCREEN_OFF -> {
                        hub.reduce(FloatingAsaEvent.ScreenOff)
                        host.hide()
                        refreshNotification()
                    }
                    Intent.ACTION_USER_PRESENT -> revealAfterUnlock()
                    Intent.ACTION_SCREEN_ON -> {
                        val locked = getSystemService(KeyguardManager::class.java)?.isKeyguardLocked == true
                        if (!locked) revealAfterUnlock()
                    }
                }
            }
        }
        screenReceiver = receiver
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_SCREEN_OFF)
            addAction(Intent.ACTION_SCREEN_ON)
            addAction(Intent.ACTION_USER_PRESENT)
        }
        if (Build.VERSION.SDK_INT >= 33) {
            registerReceiver(receiver, filter, RECEIVER_NOT_EXPORTED)
        } else {
            registerReceiver(receiver, filter)
        }
    }

    private fun revealAfterUnlock() {
        hub.reduce(FloatingAsaEvent.UserPresent)
        showIfAllowed()
        refreshNotification()
    }

    private fun registerAppOps() {
        val listener = AppOpsManager.OnOpChangedListener { _, _ ->
            mainHandler.post {
                if (!Settings.canDrawOverlays(this)) revoke()
            }
        }
        opListener = listener
        runCatching {
            getSystemService(AppOpsManager::class.java).startWatchingMode(
                AppOpsManager.OPSTR_SYSTEM_ALERT_WINDOW,
                packageName,
                listener,
            )
        }
    }

    private fun registerProcessLifecycle() {
        val observer = object : DefaultLifecycleObserver {
            override fun onStart(owner: LifecycleOwner) {
                foreground.onProcessStart()
                host.hide()
                refreshNotification()
            }

            override fun onStop(owner: LifecycleOwner) {
                foreground.onProcessStop()
                showIfAllowed()
                refreshNotification()
            }
        }
        processObserver = observer
        ProcessLifecycleOwner.get().lifecycle.addObserver(observer)
    }
}
