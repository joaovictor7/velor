package app.velor.feature.home.navigation

import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavKey
import app.velor.core.router.enums.RootTabSlot
import app.velor.core.router.extension.navigateTo
import app.velor.core.router.interfaces.RootFeatureNavGraph
import app.velor.core.router.model.RootTab
import app.velor.core.router.navkey.home.HomeNavKey
import app.velor.core.router.navstack.LocalMainNavBackStack
import app.velor.feature.home.presentation.ui.home.HomeScreen
import app.velor.feature.home.presentation.ui.home.viewmodel.HomeViewModel
import kotlinx.serialization.modules.PolymorphicModuleBuilder
import org.koin.compose.viewmodel.koinViewModel

internal class HomeTabNavGraph(enabled: Boolean) : RootFeatureNavGraph {

    override val tabs = if (enabled) listOf(RootTab(RootTabSlot.HOME, HomeNavKey)) else emptyList()

    override fun EntryProviderScope<NavKey>.registerEntries() {
        entry<HomeNavKey> { _ ->
            val mainBackStack = LocalMainNavBackStack.current
            val viewModel = koinViewModel<HomeViewModel>()
            val uiState by viewModel.uiState.collectAsStateWithLifecycle()
            LaunchedEffect(viewModel) { viewModel.sendOpenScreenAnalytic() }
            HomeScreen(
                uiState = uiState,
                uiEvent = viewModel.uiEvent,
                onExecuteIntent = viewModel::executeIntent,
                onNavigate = mainBackStack::navigateTo,
            )
        }
    }

    override fun PolymorphicModuleBuilder<NavKey>.registerNavKeys() {
        subclass(HomeNavKey::class, HomeNavKey.serializer())
    }
}
