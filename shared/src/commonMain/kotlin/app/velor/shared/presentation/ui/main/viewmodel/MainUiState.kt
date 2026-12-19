package app.velor.shared.presentation.ui.main.viewmodel

import androidx.navigation3.runtime.NavKey
import app.velor.core.domain.model.AppThemeModel
import app.velor.core.router.interfaces.NavGraph

data class MainUiState(
    val firstNavKey: NavKey? = null,
    val navGraphs: List<NavGraph> = emptyList(),
    val appTheme: AppThemeModel = AppThemeModel(),
    val hideValues: Boolean = true,
    val themeResolved: Boolean = false,
) {
    val showSplashScreen: Boolean get() = firstNavKey == null || !themeResolved

    internal fun setFirstNavKey(firstNavKey: NavKey) = copy(firstNavKey = firstNavKey)

    internal fun setHideValues(hideValues: Boolean) = copy(hideValues = hideValues)

    internal fun setAppTheme(appTheme: AppThemeModel) = copy(appTheme = appTheme, themeResolved = true)
}
