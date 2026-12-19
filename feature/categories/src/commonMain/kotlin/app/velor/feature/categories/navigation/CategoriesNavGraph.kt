package app.velor.feature.categories.navigation

import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavKey
import app.velor.core.router.extension.navigateBack
import app.velor.core.router.extension.navigateTo
import app.velor.core.router.interfaces.NavGraph
import app.velor.core.router.navkey.categories.CategoriesNavKey
import app.velor.core.router.navkey.categories.CategoryEditNavKey
import app.velor.core.router.navstack.LocalMainNavBackStack
import app.velor.feature.categories.presentation.ui.categories.CategoriesScreen
import app.velor.feature.categories.presentation.ui.categories.viewmodel.CategoriesViewModel
import app.velor.feature.categories.presentation.ui.edit.CategoryEditScreen
import app.velor.feature.categories.presentation.ui.edit.viewmodel.CategoryEditViewModel
import kotlinx.serialization.modules.PolymorphicModuleBuilder
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

internal class CategoriesNavGraph : NavGraph {
    override fun EntryProviderScope<NavKey>.registerEntries() {
        entry<CategoriesNavKey> { _ ->
            val navBackStack = LocalMainNavBackStack.current
            val viewModel = koinViewModel<CategoriesViewModel>()
            val uiState by viewModel.uiState.collectAsStateWithLifecycle()
            LaunchedEffect(viewModel) { viewModel.sendOpenScreenAnalytic() }
            CategoriesScreen(
                uiState = uiState,
                uiEvent = viewModel.uiEvent,
                onExecuteIntent = viewModel::executeIntent,
                onNavigate = navBackStack::navigateTo,
                onBack = navBackStack::navigateBack,
            )
        }
        entry<CategoryEditNavKey> { key ->
            val navBackStack = LocalMainNavBackStack.current
            val viewModel = koinViewModel<CategoryEditViewModel>(
                parameters = { parametersOf(*listOfNotNull(key.categoryId).toTypedArray(), key.incomeFlow) },
            )
            val uiState by viewModel.uiState.collectAsStateWithLifecycle()
            LaunchedEffect(viewModel) { viewModel.sendOpenScreenAnalytic() }
            CategoryEditScreen(
                uiState = uiState,
                onExecuteIntent = viewModel::executeIntent,
                onBack = navBackStack::navigateBack,
            )
        }
    }

    override fun PolymorphicModuleBuilder<NavKey>.registerNavKeys() {
        subclass(CategoriesNavKey::class, CategoriesNavKey.serializer())
        subclass(CategoryEditNavKey::class, CategoryEditNavKey.serializer())
    }
}
