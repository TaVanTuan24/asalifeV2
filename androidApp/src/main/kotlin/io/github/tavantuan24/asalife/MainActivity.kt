package io.github.tavantuan24.asalife

import io.github.tavantuan24.asalife.widget.TodayWidgetProvider
import io.github.tavantuan24.asalife.widget.WidgetIntents
import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.SideEffect
import androidx.lifecycle.Lifecycle
import androidx.navigation.NavHostController
import androidx.navigation.compose.rememberNavController
import io.github.tavantuan24.asalife.alarm.AlarmRingingNow
import io.github.tavantuan24.asalife.alarm.AndroidAlarmPermissions
import io.github.tavantuan24.asalife.app.App
import io.github.tavantuan24.asalife.app.ChatOpenRequest
import io.github.tavantuan24.asalife.di.AndroidTimeChanges
import io.github.tavantuan24.asalife.domain.nudge.NudgeDrafts
import io.github.tavantuan24.asalife.nudge.NudgeIntents
import io.github.tavantuan24.asalife.domain.overlay.BubbleRoutes
import io.github.tavantuan24.asalife.live2d.Live2DStageCache
import io.github.tavantuan24.asalife.overlay.AndroidOverlayPermissions
import io.github.tavantuan24.asalife.overlay.FloatingAsaStartup
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    var navController: NavHostController? = null
        private set

    private var timeChanges: AndroidTimeChanges? = null
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var offeredRing: AlarmRingingNow.Ring? = null
    /** Bumped by every new offer, null and pause; only the newest posted offer may launch. */
    private var offerGeneration = 0
    private var watchingRing = false
    private val ringListener: (AlarmRingingNow.Ring?) -> Unit = { ring -> offerRingingScreen(ring) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val app = application as AsaLifeApplication
        val container = app.appContainer
        (container.alarmPermissions as? AndroidAlarmPermissions)?.host = this
        val owned = app.realContainerOrNull()
        (owned?.overlayPermissions as? AndroidOverlayPermissions)?.let { overlay ->
            overlay.host = this
            overlay.settingsLauncher = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) {
                overlay.onSettingsReturned()
            }
        }
        val consent = owned?.notificationConsent
        if (consent != null) {
            consent.launcher = registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
                consent.onResult(granted)
            }
        }
        deliverRoute(intent)
        deliverChat(intent)
        setContent {
            val controller = rememberNavController()
            SideEffect { navController = controller }
            App(container = container, navController = controller) { dark ->
                // System bar icons follow the in-app theme choice, not only the device setting.
                val style = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT) { dark }
                enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        deliverRoute(intent)
        deliverChat(intent)
    }

    fun deliverChat(intent: Intent?) {
        if (intent?.getBooleanExtra(WidgetIntents.EXTRA_OPEN_CHAT, false) == true) {
            intent.removeExtra(WidgetIntents.EXTRA_OPEN_CHAT)
            val app = application as? AsaLifeApplication ?: return
            app.appContainer.chatOpens.value = ChatOpenRequest(token = System.nanoTime(), draft = null)
            return
        }
        val kind = NudgeIntents.kindOf(intent) ?: return
        intent?.removeExtra(NudgeIntents.EXTRA_KIND)
        val draft = NudgeDrafts.forKind(kind) ?: return
        val app = application as? AsaLifeApplication ?: return
        app.appContainer.chatOpens.value = ChatOpenRequest(token = System.nanoTime(), draft = draft)
    }

    fun deliverRoute(intent: Intent?) {
        val route = BubbleRoutes.parse(intent?.getStringExtra(BubbleRoutes.EXTRA)) ?: return
        val app = application as? AsaLifeApplication ?: return
        val owned = app.realContainerOrNull() ?: return
        owned.overlayRouteRequests.value = route
        intent?.removeExtra(BubbleRoutes.EXTRA)
    }

    override fun onDestroy() {
        val app = application as? AsaLifeApplication
        val permissions = app?.appContainer?.alarmPermissions as? AndroidAlarmPermissions
        if (permissions?.host === this) permissions.host = null
        val overlay = app?.realContainerOrNull()?.overlayPermissions as? AndroidOverlayPermissions
        if (overlay?.host === this) {
            overlay.host = null
            overlay.settingsLauncher = null
        }
        scope.cancel()
        // The kept Home stage holds this Activity; a new Activity builds its own.
        Live2DStageCache.releaseFor(this)
        super.onDestroy()
    }

    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        (application as? AsaLifeApplication)?.realContainerOrNull()?.onTrimMemory(level)
        if (io.github.tavantuan24.asalife.tts.ami.amiShouldReleaseOnTrim(level)) Live2DStageCache.trim()
    }

    override fun onStart() {
        super.onStart()
        val app = application as AsaLifeApplication
        scope.launch { runCatching { FloatingAsaStartup.sync(this@MainActivity) } }
        if (timeChanges == null) {
            timeChanges = AndroidTimeChanges(this) {
                app.appContainer.notifyTimeChanged()
            }
        }
        timeChanges?.register()
        app.realContainerOrNull()?.preloadAmiSessions()
    }

    override fun onResume() {
        super.onResume()
        if (!watchingRing) {
            offeredRing = null
            AlarmRingingNow.addCurrentListener(ringListener)
            watchingRing = true
        }
        // Already ringing when the app becomes visible, and any ring that starts after this.
        offerRingingScreen(AlarmRingingNow.current())
    }

    override fun onPause() {
        if (watchingRing) {
            AlarmRingingNow.removeCurrentListener(ringListener)
            watchingRing = false
        }
        offeredRing = null
        offerGeneration++
        super.onPause()
    }

    /**
     * Notifications off hide the ring notification, so this screen is the only
     * stop control. The open is posted: starting an activity from inside
     * onResume crashed the framework on API 37. A direct listener avoids
     * collecting on the main dispatcher, which kept Compose frames running.
     */
    private fun offerRingingScreen(ring: AlarmRingingNow.Ring?) {
        if (ring == null) {
            offeredRing = null
            offerGeneration++
            return
        }
        if (ring == offeredRing) return
        offeredRing = ring
        val target = ring
        val generation = ++offerGeneration
        // State is still STARTED inside onResume; the lifecycle reaches RESUMED after this returns.
        window.decorView.post {
            if (generation != offerGeneration) return@post
            if (isFinishing || isDestroyed) return@post
            if (!lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) return@post
            val latest = AlarmRingingNow.current()
            if (latest != target) return@post
            runCatching { startActivity(AlarmRingingNow.ringingScreen(this, latest)) }
        }
    }

    override fun onStop() {
        timeChanges?.unregister()
        (application as? AsaLifeApplication)?.realContainerOrNull()?.releaseAmiSessions()
        // Tasks, xu and alarms only change inside the app, so leaving it is the moment to redraw.
        TodayWidgetProvider.refresh(this)
        super.onStop()
    }
}
