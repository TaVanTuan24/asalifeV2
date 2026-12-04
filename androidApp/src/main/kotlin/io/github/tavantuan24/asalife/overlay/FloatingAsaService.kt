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
import io.github.tavantuan24.asalife.domain.overlay.BubbleFreePosition
import io.github.tavantuan24.asalife.domain.overlay.BubbleQuickAction
import io.github.tavantuan24.asalife.domain.overlay.BubbleQuickActions
import io.github.tavantuan24.asalife.domain.overlay.BubbleRoutes
import io.github.tavantuan24.asalife.domain.overlay.FloatingAsaEvent
import io.github.tavantuan24.asalife.feature.overlay.FloatingAsaGreeting
import io.github.tavantuan24.asalife.domain.overlay.FloatingAsaPhase
import kotlinx.coroutines.CancellationException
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
    internal var appearanceJob: Job? = null
        private set
    private var userId: String? = null
    private var screenReceiver: BroadcastReceiver? = null
    private var opListener: AppOpsManager.OnOpChangedListener? = null
    private var processObserver: DefaultLifecycleObserver? = null
    private var started = false
    private var generation: Long? = null
    private var terminating = false
    private val container get() = (application as AsaLifeApplication).ownedContainer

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
            onPlaced = { position -> persist(position) },
            onTap = { onBubbleTap() },
            onAction = { action -> onQuickAction(action) },
            onWindowFailure = ::windowFailed,
        )
        registerScreenReceiver()
        registerAppOps()
        registerProcessLifecycle()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            OverlayIntents.ACTION_STOP -> stop(FloatingAsaEvent.UserClose)
            OverlayIntents.ACTION_HIDE -> {
                foreground.onUserHide()
                updateVisibility()
            }
            OverlayIntents.ACTION_SHOW -> {
                if (!started) {
                    stopSelf()
                } else {
                    foreground.onUserShow()
                    updateVisibility()
                }
            }
            else -> if (!started && !terminating) startSession()
        }
        return START_NOT_STICKY
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        if (!host.relayout()) windowFailed()
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        hideWindow()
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
        mainHandler.removeCallbacksAndMessages(null)
        host.destroy()
        if (generation == hub.generation) hub.reduce(FloatingAsaEvent.ServiceKilled)
        scope.cancel()
        super.onDestroy()
    }

    private fun startSession() {
        val sessionGeneration = hub.generation
        generation = sessionGeneration
        if (!enterForeground(notifier.ongoing(hidden = true))) {
            stop(FloatingAsaEvent.StartFailed("foreground"))
            return
        }
        if (!Settings.canDrawOverlays(this)) {
            revoke()
            return
        }
        if (hub.state.value.phase != FloatingAsaPhase.STARTING) {
            stopSelf()
            return
        }
        started = true
        val locked = getSystemService(KeyguardManager::class.java)?.isKeyguardLocked == true
        val interactive = getSystemService(android.os.PowerManager::class.java)?.isInteractive == true
        if (locked || !interactive) hub.reduce(FloatingAsaEvent.ScreenOff)
        scope.launch {
            try {
                val profile = container.profileRepository.initialize()
                val prefs = container.overlayPreferences.read(profile.id)
                if (terminating) return@launch
                userId = profile.id
                host.ui.size = prefs.size
                host.freePosition = BubbleFreePosition(prefs.xFraction, prefs.yFraction)
                if (!container.overlayController.serviceReady(profile.id, sessionGeneration)) return@launch
                updateVisibility()
                container.overlayPreferences.observe(profile.id).collect { updated ->
                    if (!terminating && host.ui.size != updated.size) {
                        host.ui.size = updated.size
                        if (!host.relayout()) windowFailed()
                    }
                }
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                android.util.Log.w(FloatingAsaHub.TAG, "Could not load overlay preferences", error)
                stop(FloatingAsaEvent.StartFailed("preferences"))
            }
        }
    }

    private fun startScheduleAppearance() {
        val id = userId ?: return
        if (appearanceJob?.isActive == true) return
        appearanceJob = scope.launch(Dispatchers.Default) {
            try {
                FloatingAsaScheduleMonitor(
                    schedule = container.container.scheduleRepository,
                    equipment = container.companionRepository,
                    alarms = container.alarmRepository,
                    time = container.timeEnvironment,
                    onAppearance = { host.ui.appearance = it },
                ).run(id)
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                android.util.Log.i(FloatingAsaHub.TAG, "Could not update overlay appearance", error)
            }
        }
    }

    private fun updateVisibility() {
        if (!started || terminating || generation != hub.generation) return
        if (!Settings.canDrawOverlays(this)) {
            revoke()
            return
        }
        if (foreground.shouldAttach(true)) {
            if (!host.isAttached()) {
                if (!host.showRemembered()) {
                    windowFailed()
                    return
                }
                hub.reduce(FloatingAsaEvent.WindowAttached)
            }
            startScheduleAppearance()
        } else {
            hideWindow()
        }
        refreshNotification()
    }

    private fun hideWindow() {
        appearanceJob?.cancel()
        appearanceJob = null
        host.hide()
        if (generation == hub.generation && hub.state.value.phase == FloatingAsaPhase.SHOWN) {
            hub.reduce(FloatingAsaEvent.WindowDetached)
        }
    }

    internal fun onBubbleTap() {
        if (host.isPanelOpen()) host.closePanel() else host.openPanel(greeting.onTap())
    }

    internal fun onQuickAction(action: BubbleQuickAction) {
        when (val result = BubbleQuickActions.perform(action)) {
            is BubbleActionResult.Open -> {
                host.closePanel()
                openRoute(result.route)
            }
            BubbleActionResult.Hide -> {
                foreground.onUserHide()
                updateVisibility()
            }
            BubbleActionResult.Stop -> stop(FloatingAsaEvent.UserClose)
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

    private fun persist(position: BubbleFreePosition) {
        val id = userId ?: return
        scope.launch {
            try {
                container.overlayController.savePosition(id, position)
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                android.util.Log.w(FloatingAsaHub.TAG, "Could not save bubble position", error)
            }
        }
    }

    private fun revoke() = stop(FloatingAsaEvent.PermissionRevoked)

    private fun windowFailed() {
        if (!Settings.canDrawOverlays(this)) revoke() else stop(FloatingAsaEvent.StartFailed("window"))
    }

    private fun stop(event: FloatingAsaEvent) {
        if (terminating) return
        terminating = true
        hideWindow()
        runCatching { stopForeground(STOP_FOREGROUND_REMOVE) }
        scope.launch { container.overlayController.stop(event, generation) }
    }

    private fun refreshNotification() {
        if (!started || terminating) return
        runCatching {
            val manager = getSystemService(android.app.NotificationManager::class.java)
            manager.notify(OverlayIntents.NOTIFICATION_ID, notifier.ongoing(hidden = !host.isAttached()))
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
                        updateVisibility()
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
        updateVisibility()
    }

    private fun registerAppOps() {
        val listener = AppOpsManager.OnOpChangedListener { _, _ ->
            mainHandler.post {
                if (started && !Settings.canDrawOverlays(this)) revoke()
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
                updateVisibility()
            }

            override fun onStop(owner: LifecycleOwner) {
                foreground.onProcessStop()
                updateVisibility()
            }
        }
        processObserver = observer
        ProcessLifecycleOwner.get().lifecycle.addObserver(observer)
    }
}
