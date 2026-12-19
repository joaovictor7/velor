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
fun App(onSystemBarsTheme: (Theme) -> Unit = {}) {
    val viewModel = koinViewModel<MainViewModel>()
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    LifecycleResumeEffect(viewModel) {
        viewModel.executeIntent(MainIntent.FetchRemoteConfig)
        viewModel.executeIntent(MainIntent.Resumed)
        onPauseOrDispose {}
    }
    LaunchedEffect(uiState.appTheme.statusBarsTheme) {
        onSystemBarsTheme(uiState.appTheme.statusBarsTheme)
    }
    MainScreen(
        uiState = uiState,
        uiEvent = viewModel.uiEvent,
    )
}
