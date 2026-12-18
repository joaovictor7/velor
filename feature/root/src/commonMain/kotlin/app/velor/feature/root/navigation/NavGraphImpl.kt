package app.velor.feature.root.navigation

import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavKey
import app.velor.core.router.interfaces.NavGraph
import app.velor.core.router.navkey.root.RootNavKey
import app.velor.feature.root.presentation.ui.root.RootScreen
import app.velor.feature.root.presentation.ui.root.viewmodel.RootViewModel
import kotlinx.serialization.modules.PolymorphicModuleBuilder
import org.koin.compose.viewmodel.koinViewModel

internal class NavGraphImpl : NavGraph {
    override fun EntryProviderScope<NavKey>.registerEntries() {
        entry<RootNavKey> { _ ->
            val viewModel = koinViewModel<RootViewModel>()
            val uiState by viewModel.uiState.collectAsStateWithLifecycle()
            RootScreen(
                uiState = uiState,
                uiEvent = viewModel.uiEvent,
                onExecuteIntent = viewModel::executeIntent,
            )
        }
    }

    override fun PolymorphicModuleBuilder<NavKey>.registerNavKeys() {
        subclass(RootNavKey::class, RootNavKey.serializer())
    }
}
