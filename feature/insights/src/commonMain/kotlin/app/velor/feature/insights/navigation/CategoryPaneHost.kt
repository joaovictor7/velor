package app.velor.feature.insights.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.velor.core.router.model.NavigationModel
import app.velor.core.router.navkey.insights.CategoryInsightNavKey
import app.velor.core.ui.util.UiEventsObserver
import app.velor.feature.insights.presentation.ui.category.CategoryPane
import app.velor.feature.insights.presentation.ui.category.viewmodel.CategoryInsightIntent
import app.velor.feature.insights.presentation.ui.category.viewmodel.CategoryInsightUiEvent
import app.velor.feature.insights.presentation.ui.category.viewmodel.CategoryInsightUiState
import app.velor.feature.insights.presentation.ui.category.viewmodel.CategoryInsightViewModel
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

private const val PANE_VIEW_MODEL_KEY = "insights_category_pane"

@Composable
internal fun CategoryPaneHost(
    navKey: CategoryInsightNavKey,
    onSeeCategory: () -> Unit,
    onNavigate: (NavigationModel) -> Unit,
) {
    val viewModel = koinViewModel<CategoryInsightViewModel>(
        key = PANE_VIEW_MODEL_KEY,
        parameters = { parametersOf(navKey) },
    )
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    LaunchedEffect(viewModel, navKey) { viewModel.executeIntent(CategoryInsightIntent.Show(navKey)) }
    UiEventsObserver(viewModel.uiEvent) {
        when (it) {
            is CategoryInsightUiEvent.NavigateTo -> onNavigate(it.navigationModel)
        }
    }
    CategoryPane(
        // The state of the category shown before must not reach the screen.
        uiState = if (uiState.categoryId == navKey.categoryId) uiState else CategoryInsightUiState(),
        onExecuteIntent = viewModel::executeIntent,
        onSeeCategory = onSeeCategory,
    )
}
