package app.velor.feature.categories.navigation

import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavKey
import app.velor.core.router.extension.navigateBack
import app.velor.core.router.extension.navigateTo
import app.velor.core.router.extension.removeAboveRoot
import app.velor.core.router.interfaces.NavGraph
import app.velor.core.router.navkey.categories.CategoriesNavKey
import app.velor.core.router.navkey.categories.CategoryEditNavKey
import app.velor.core.router.navkey.tags.TagEditNavKey
import app.velor.core.router.navkey.tags.TagReportNavKey
import app.velor.core.router.navkey.tags.TagsNavKey
import app.velor.core.router.navstack.LocalMainNavBackStack
import app.velor.feature.categories.presentation.ui.categories.CategoriesScreen
import app.velor.feature.categories.presentation.ui.categories.viewmodel.CategoriesViewModel
import app.velor.feature.categories.presentation.ui.edit.CategoryEditScreen
import app.velor.feature.categories.presentation.ui.edit.viewmodel.CategoryEditViewModel
import app.velor.feature.categories.presentation.ui.tagedit.TagEditScreen
import app.velor.feature.categories.presentation.ui.tagedit.viewmodel.TagEditViewModel
import app.velor.feature.categories.presentation.ui.tags.TagsScreen
import app.velor.feature.categories.presentation.ui.tags.viewmodel.TagsViewModel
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
                parameters = { parametersOf(key) },
            )
            val uiState by viewModel.uiState.collectAsStateWithLifecycle()
            LaunchedEffect(viewModel) { viewModel.sendOpenScreenAnalytic() }
            CategoryEditScreen(
                uiState = uiState,
                onExecuteIntent = viewModel::executeIntent,
                onBack = navBackStack::navigateBack,
            )
        }
        entry<TagsNavKey> { _ ->
            val navBackStack = LocalMainNavBackStack.current
            val viewModel = koinViewModel<TagsViewModel>()
            val uiState by viewModel.uiState.collectAsStateWithLifecycle()
            LaunchedEffect(viewModel) { viewModel.sendOpenScreenAnalytic() }
            TagsScreen(
                uiState = uiState,
                uiEvent = viewModel.uiEvent,
                onExecuteIntent = viewModel::executeIntent,
                onNavigate = navBackStack::navigateTo,
                onBack = navBackStack::navigateBack,
            )
        }
        entry<TagEditNavKey> { key ->
            val navBackStack = LocalMainNavBackStack.current
            val viewModel = koinViewModel<TagEditViewModel>(
                parameters = { parametersOf(key) },
            )
            val uiState by viewModel.uiState.collectAsStateWithLifecycle()
            LaunchedEffect(viewModel) { viewModel.sendOpenScreenAnalytic() }
            TagEditScreen(
                uiState = uiState,
                onExecuteIntent = viewModel::executeIntent,
                onClosed = {
                    navBackStack.navigateBack()
                    key.tagId?.takeIf { uiState.deleted }?.let { navBackStack.removeAboveRoot(TagReportNavKey(it)) }
                },
            )
        }
    }

    override fun PolymorphicModuleBuilder<NavKey>.registerNavKeys() {
        subclass(CategoriesNavKey::class, CategoriesNavKey.serializer())
        subclass(CategoryEditNavKey::class, CategoryEditNavKey.serializer())
        subclass(TagsNavKey::class, TagsNavKey.serializer())
        subclass(TagEditNavKey::class, TagEditNavKey.serializer())
    }
}
