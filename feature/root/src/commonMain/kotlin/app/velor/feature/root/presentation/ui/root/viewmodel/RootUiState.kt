package app.velor.feature.root.presentation.ui.root.viewmodel

import androidx.navigation3.runtime.NavKey
import app.velor.core.router.interfaces.NavGraph
import app.velor.core.router.model.RootTab
import app.velor.feature.root.presentation.state.RootDatabaseState

internal data class RootUiState(
    val database: RootDatabaseState = RootDatabaseState.Opening,
    val navGraphs: List<NavGraph> = emptyList(),
    val tabs: List<RootTab> = emptyList(),
    val launchNavKey: NavKey? = null,
    val recoverConfirmVisible: Boolean = false,
    val isSigningOut: Boolean = false,
    val syncAttention: Boolean = false,
) {
    fun setDatabase(database: RootDatabaseState) = copy(database = database, recoverConfirmVisible = false)

    fun setRecoverConfirmVisible(visible: Boolean) = copy(recoverConfirmVisible = visible)

    fun setSigningOut(signingOut: Boolean) = copy(isSigningOut = signingOut)
}
