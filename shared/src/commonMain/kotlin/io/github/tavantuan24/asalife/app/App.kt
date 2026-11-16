package io.github.tavantuan24.asalife.app

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.navigation.NavHostController
import androidx.navigation.compose.rememberNavController
import io.github.tavantuan24.asalife.app.theme.AsaTheme
import io.github.tavantuan24.asalife.app.theme.AsaThemeChoice
import io.github.tavantuan24.asalife.app.theme.LocalAsaDarkTheme
import io.github.tavantuan24.asalife.app.theme.isDark
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map

@OptIn(ExperimentalCoroutinesApi::class)
@Composable
fun App(
    container: AppContainer,
    navController: NavHostController = rememberNavController(),
    onDarkTheme: (Boolean) -> Unit = {},
) {
    // Read-only: follows the profile once it exists and never creates one.
    val stored by produceState<String?>(null, container) {
        val repository = container.settingsRepository ?: return@produceState
        container.profileRepository.observeHome()
            .map { it?.profile?.id }
            .distinctUntilChanged()
            .flatMapLatest { id -> if (id == null) emptyFlow() else repository.observeThemeChoice(id) }
            .collect { value = it }
    }
    val dark = AsaThemeChoice.fromStored(stored).isDark()
    LaunchedEffect(dark) { onDarkTheme(dark) }
    CompositionLocalProvider(LocalAsaDarkTheme provides dark) {
        AsaTheme {
            AppNavGraph(container = container, navController = navController)
        }
    }
}
