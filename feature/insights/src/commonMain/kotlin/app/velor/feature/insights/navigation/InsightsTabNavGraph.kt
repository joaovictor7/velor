package app.velor.feature.insights.navigation

import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavKey
import app.velor.core.router.enums.RootTabSlot
import app.velor.core.router.extension.navigateTo
import app.velor.core.router.interfaces.RootFeatureNavGraph
import app.velor.core.router.model.RootTab
import app.velor.core.router.navkey.insights.InsightsTabNavKey
import app.velor.core.router.navstack.LocalMainNavBackStack
import app.velor.feature.insights.presentation.ui.insights.InsightsScreen
import app.velor.feature.insights.presentation.ui.insights.viewmodel.InsightsViewModel
import kotlinx.serialization.modules.PolymorphicModuleBuilder
import org.koin.compose.viewmodel.koinViewModel

internal class InsightsTabNavGraph : RootFeatureNavGraph {

    override val tabs = listOf(RootTab(RootTabSlot.ANALYTICS, InsightsTabNavKey))

    override fun EntryProviderScope<NavKey>.registerEntries() {
        entry<InsightsTabNavKey> { _ ->
            val mainBackStack = LocalMainNavBackStack.current
            val viewModel = koinViewModel<InsightsViewModel>()
            val uiState by viewModel.uiState.collectAsStateWithLifecycle()
            LaunchedEffect(viewModel) { viewModel.sendOpenScreenAnalytic() }
            InsightsScreen(
                uiState = uiState,
                uiEvent = viewModel.uiEvent,
                onExecuteIntent = viewModel::executeIntent,
                onNavigate = mainBackStack::navigateTo,
                categoryPane = { key, onSeeCategory ->
                    CategoryPaneHost(key, onSeeCategory, mainBackStack::navigateTo)
                },
            )
        }
    }

    override fun PolymorphicModuleBuilder<NavKey>.registerNavKeys() {
        subclass(InsightsTabNavKey::class, InsightsTabNavKey.serializer())
    }
}
