package app.velor.shared.presentation.ui.main.viewmodel

import androidx.navigation3.runtime.NavKey
import app.velor.core.domain.model.AppThemeModel
import app.velor.core.router.interfaces.NavGraph

data class MainUiState(
    val firstNavKey: NavKey? = null,
    val navGraphs: List<NavGraph> = emptyList(),
    val appTheme: AppThemeModel = AppThemeModel(),
    val showSplashScreen: Boolean = true,
) {
    internal fun setInitUiState(firstNavKey: NavKey, navGraphs: List<NavGraph>) =
        copy(
            showSplashScreen = false,
            firstNavKey = firstNavKey,
            navGraphs = navGraphs
        )

    internal fun setAppTheme(appTheme: AppThemeModel?) = copy(appTheme = appTheme ?: this.appTheme)
}
