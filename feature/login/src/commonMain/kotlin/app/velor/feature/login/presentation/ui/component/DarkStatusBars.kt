package app.velor.feature.login.presentation.ui.component

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import app.velor.core.domain.enums.Theme
import app.velor.core.domain.repository.SystemBarsThemeRepository
import org.koin.compose.koinInject

private var activeOverrides = 0

@Composable
internal fun DarkStatusBars() {
    val repository = koinInject<SystemBarsThemeRepository>()
    DisposableEffect(repository) {
        activeOverrides++
        repository.setStatusBarsTheme(Theme.DARK)
        onDispose {
            activeOverrides--
            if (activeOverrides == 0) repository.setStatusBarsTheme(null)
        }
    }
}
