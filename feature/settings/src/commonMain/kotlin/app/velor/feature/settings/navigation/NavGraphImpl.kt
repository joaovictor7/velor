package app.velor.feature.settings.navigation

import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavKey
import app.velor.core.router.extension.navigateBack
import app.velor.core.router.extension.navigateTo
import app.velor.core.router.interfaces.NavGraph
import app.velor.core.router.navkey.settings.SettingsNavKey
import app.velor.core.router.navstack.LocalMainNavBackStack
import app.velor.feature.settings.presentation.ui.settings.SettingsScreen
import app.velor.feature.settings.presentation.ui.settings.viewmodel.SettingsViewModel
import kotlinx.serialization.modules.PolymorphicModuleBuilder
import org.koin.compose.viewmodel.koinViewModel

internal class NavGraphImpl : NavGraph {
    override fun EntryProviderScope<NavKey>.registerEntries() {
        entry<SettingsNavKey> { _ ->
            val navBackStack = LocalMainNavBackStack.current
            val viewModel = koinViewModel<SettingsViewModel>()
            val uiState by viewModel.uiState.collectAsStateWithLifecycle()
            LaunchedEffect(viewModel) { viewModel.sendOpenScreenAnalytic() }
            SettingsScreen(
                uiState = uiState,
                uiEvent = viewModel.uiEvent,
                onExecuteIntent = viewModel::executeIntent,
                onNavigate = navBackStack::navigateTo,
                onBack = navBackStack::navigateBack,
            )
        }
    }

    override fun PolymorphicModuleBuilder<NavKey>.registerNavKeys() {
        subclass(SettingsNavKey::class, SettingsNavKey.serializer())
    }
}
