package app.velor.feature.root.presentation.model

import app.velor.feature.root.presentation.enums.NavigationFeature

internal data class BottomFeatureNavigationModel(
    val feature: NavigationFeature,
    val selected: Boolean = false
)
