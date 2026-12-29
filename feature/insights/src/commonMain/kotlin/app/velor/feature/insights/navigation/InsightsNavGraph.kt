package app.velor.feature.insights.navigation

import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavKey
import app.velor.core.designsystem.component.scaffold.AppScaffold
import app.velor.core.router.extension.currentNavKey
import app.velor.core.router.extension.navigateBack
import app.velor.core.router.extension.navigateTo
import app.velor.core.router.interfaces.NavGraph
import app.velor.core.router.model.NavigationModel
import app.velor.core.router.navkey.insights.CategoryInsightNavKey
import app.velor.core.router.navkey.insights.InsightsNavKey
import app.velor.core.router.navkey.tags.TagReportNavKey
import app.velor.core.router.navstack.LocalMainNavBackStack
import app.velor.feature.insights.presentation.ui.category.CategoryInsightScreen
import app.velor.feature.insights.presentation.ui.category.viewmodel.CategoryInsightViewModel
import app.velor.feature.insights.presentation.ui.insights.InsightsScreen
import app.velor.feature.insights.presentation.ui.insights.viewmodel.InsightsViewModel
import app.velor.feature.insights.presentation.ui.tag.TagReportScreen
import app.velor.feature.insights.presentation.ui.tag.viewmodel.TagReportViewModel
import kotlinx.serialization.modules.PolymorphicModuleBuilder
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

internal class InsightsNavGraph : NavGraph {

    override fun EntryProviderScope<NavKey>.registerEntries() {
        entry<InsightsNavKey> { insightsKey ->
            val navBackStack = LocalMainNavBackStack.current
            val viewModel = koinViewModel<InsightsViewModel>()
            val uiState by viewModel.uiState.collectAsStateWithLifecycle()
            LaunchedEffect(viewModel) { viewModel.sendOpenScreenAnalytic() }
            val navigate: (NavigationModel) -> Unit = {
                if (navBackStack.currentNavKey == insightsKey) navBackStack.navigateTo(it)
            }
            AppScaffold {
                InsightsScreen(
                    uiState = uiState,
                    uiEvent = viewModel.uiEvent,
                    onExecuteIntent = viewModel::executeIntent,
                    onNavigate = navigate,
                    onBack = navBackStack::navigateBack,
                    categoryPane = { key, onSeeCategory ->
                        CategoryPaneHost(key, onSeeCategory, navigate)
                    },
                )
            }
        }
        entry<CategoryInsightNavKey> { key ->
            val navBackStack = LocalMainNavBackStack.current
            val viewModel = koinViewModel<CategoryInsightViewModel>(parameters = { parametersOf(key) })
            val uiState by viewModel.uiState.collectAsStateWithLifecycle()
            LaunchedEffect(viewModel) { viewModel.sendOpenScreenAnalytic() }
            AppScaffold {
                CategoryInsightScreen(
                    uiState = uiState,
                    uiEvent = viewModel.uiEvent,
                    onExecuteIntent = viewModel::executeIntent,
                    onNavigate = navBackStack::navigateTo,
                    onBack = navBackStack::navigateBack,
                )
            }
        }
        entry<TagReportNavKey> { key ->
            val navBackStack = LocalMainNavBackStack.current
            val viewModel = koinViewModel<TagReportViewModel>(parameters = { parametersOf(key) })
            val uiState by viewModel.uiState.collectAsStateWithLifecycle()
            LaunchedEffect(viewModel) { viewModel.sendOpenScreenAnalytic() }
            TagReportScreen(
                uiState = uiState,
                uiEvent = viewModel.uiEvent,
                onExecuteIntent = viewModel::executeIntent,
                onNavigate = navBackStack::navigateTo,
                onBack = navBackStack::navigateBack,
            )
        }
    }

    override fun PolymorphicModuleBuilder<NavKey>.registerNavKeys() {
        subclass(InsightsNavKey::class, InsightsNavKey.serializer())
        subclass(CategoryInsightNavKey::class, CategoryInsightNavKey.serializer())
        subclass(TagReportNavKey::class, TagReportNavKey.serializer())
    }
}
