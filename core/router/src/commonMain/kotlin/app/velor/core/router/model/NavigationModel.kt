package app.velor.core.router.model

import androidx.navigation3.runtime.NavKey
import app.velor.core.router.enums.NavigationMode

data class NavigationModel(
    val navKey: NavKey,
    val navigationMode: NavigationMode? = null
)
