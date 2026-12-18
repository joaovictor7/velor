package app.velor.core.domain.model

import app.velor.core.domain.enums.Theme

data class AppThemeModel(
    val theme: Theme = Theme.AUTO,
    val statusBarsTheme: Theme = theme,
    val dynamicColor: Boolean = false
)