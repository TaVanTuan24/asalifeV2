package io.github.tavantuan24.asalife

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.SideEffect
import androidx.navigation.NavHostController
import androidx.navigation.compose.rememberNavController
import io.github.tavantuan24.asalife.alarm.AndroidAlarmPermissions
import io.github.tavantuan24.asalife.app.App
import io.github.tavantuan24.asalife.di.AndroidTimeChanges

class MainActivity : ComponentActivity() {
    var navController: NavHostController? = null
        private set

    private var timeChanges: AndroidTimeChanges? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val app = application as AsaLifeApplication
        val container = app.appContainer
        (container.alarmPermissions as? AndroidAlarmPermissions)?.host = this
        setContent {
            val controller = rememberNavController()
            SideEffect { navController = controller }
            App(container = container, navController = controller)
        }
    }

    override fun onDestroy() {
        val permissions = (application as? AsaLifeApplication)
            ?.appContainer
            ?.alarmPermissions as? AndroidAlarmPermissions
        if (permissions?.host === this) permissions.host = null
        super.onDestroy()
    }

    override fun onStart() {
        super.onStart()
        val app = application as AsaLifeApplication
        if (timeChanges == null) {
            timeChanges = AndroidTimeChanges(this) {
                app.appContainer.notifyTimeChanged()
            }
        }
        timeChanges?.register()
    }

    override fun onStop() {
        timeChanges?.unregister()
        super.onStop()
    }
}
