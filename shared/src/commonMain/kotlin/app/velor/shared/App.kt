package app.velor.shared

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.velor.core.domain.enums.Theme
import app.velor.shared.presentation.ui.main.MainScreen
import app.velor.shared.presentation.ui.main.viewmodel.MainIntent
import app.velor.shared.presentation.ui.main.viewmodel.MainViewModel
import org.koin.compose.viewmodel.koinViewModel

@Composable
fun App(
    onTheme: (Theme) -> Unit = {},
    onReady: () -> Unit = {},
) {
    val viewModel = koinViewModel<MainViewModel>()
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    LifecycleResumeEffect(viewModel) {
        viewModel.executeIntent(MainIntent.Resumed)
        onPauseOrDispose {}
    }
    LaunchedEffect(uiState.appTheme.theme) {
        onTheme(uiState.appTheme.theme)
    }
    LaunchedEffect(uiState.showSplashScreen) {
        if (!uiState.showSplashScreen) onReady()
    }
    MainScreen(
        uiState = uiState,
        uiEvent = viewModel.uiEvent,
        onExecuteIntent = viewModel::executeIntent,
    )
}
