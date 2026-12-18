package app.velor.feature.root.presentation.ui.root.viewmodel

import androidx.navigation3.runtime.NavKey
import app.velor.core.router.interfaces.NavGraph
import app.velor.feature.root.presentation.enums.NavigationFeature
import app.velor.feature.root.presentation.model.BottomFeatureNavigationModel

internal data class RootUiState(
    val firstNavKey: NavKey? = null,
    val navGraphs: List<NavGraph> = emptyList(),
    val bottomNavigationFeatures: List<BottomFeatureNavigationModel> = emptyList(),
    val isBackEnabled: Boolean = false,
) {

    fun initUiState(
        firstNavKey: NavKey?,
        navGraphs: List<NavGraph>,
        bottomNavigationFeatures: List<BottomFeatureNavigationModel>,
    ) = copy(
        firstNavKey = firstNavKey,
        navGraphs = navGraphs,
        bottomNavigationFeatures = bottomNavigationFeatures,
    )

    fun setBackEnabled(enabled: Boolean) = copy(isBackEnabled = enabled)

    fun setSelectedBottomNavigationFeature(feature: NavigationFeature) = copy(
        bottomNavigationFeatures = bottomNavigationFeatures.map {
            it.copy(selected = feature == it.feature)
        }
    )
}
