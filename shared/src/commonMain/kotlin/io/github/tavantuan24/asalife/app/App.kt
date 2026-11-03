package io.github.tavantuan24.asalife.app

import androidx.compose.runtime.Composable
import androidx.navigation.NavHostController
import androidx.navigation.compose.rememberNavController
import io.github.tavantuan24.asalife.app.theme.AsaTheme

@Composable
fun App(
    container: AppContainer,
    navController: NavHostController = rememberNavController(),
) {
    AsaTheme {
        AppNavGraph(container = container, navController = navController)
    }
}
