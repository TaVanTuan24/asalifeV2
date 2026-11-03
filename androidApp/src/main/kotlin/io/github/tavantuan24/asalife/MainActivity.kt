package io.github.tavantuan24.asalife

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.SideEffect
import androidx.navigation.NavHostController
import androidx.navigation.compose.rememberNavController
import io.github.tavantuan24.asalife.app.App

class MainActivity : ComponentActivity() {
    var navController: NavHostController? = null
        private set

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val container = (application as AsaLifeApplication).appContainer
        setContent {
            val controller = rememberNavController()
            SideEffect { navController = controller }
            App(container = container, navController = controller)
        }
    }
}
