package app.velor.feature.categories.di

import app.velor.core.designsystem.component.toast.ToastCenterMessenger
import app.velor.core.domain.finance.usecase.ObserveTagsUseCase
import app.velor.core.domain.finance.usecase.ObserveUnsentCategoriesUseCase
import app.velor.core.domain.finance.usecase.ObserveUnsentTagsUseCase
import app.velor.core.router.interfaces.NavGraph
import app.velor.core.router.interfaces.SettingsEntryProvider
import app.velor.core.router.navkey.categories.CategoryEditNavKey
import app.velor.core.router.navkey.tags.TagEditNavKey
import app.velor.core.ui.util.AsyncTaskUtils
import app.velor.feature.categories.analytic.screen.CategoriesScreenAnalytic
import app.velor.feature.categories.analytic.screen.CategoryEditScreenAnalytic
import app.velor.feature.categories.analytic.screen.TagEditScreenAnalytic
import app.velor.feature.categories.analytic.screen.TagsScreenAnalytic
import app.velor.feature.categories.navigation.CategoriesNavGraph
import app.velor.feature.categories.navigation.CategoriesSettingsEntries
import app.velor.feature.categories.navigation.TagsSettingsEntries
import app.velor.feature.categories.presentation.ui.categories.viewmodel.CategoriesViewModel
import app.velor.feature.categories.presentation.ui.edit.viewmodel.CategoryEditViewModel
import app.velor.feature.categories.presentation.ui.tagedit.viewmodel.TagEditViewModel
import app.velor.feature.categories.presentation.ui.tags.viewmodel.TagsViewModel
import org.koin.core.module.dsl.viewModel
import org.koin.core.qualifier.named
import org.koin.dsl.module

val featureCategoriesModule = module {
    factory<NavGraph>(named("feature_categories")) { CategoriesNavGraph() }
    factory<SettingsEntryProvider>(named("settings_entries_categories")) {
        CategoriesSettingsEntries()
    }
    viewModel {
        CategoriesViewModel(
            analyticSender = get(),
            categories = get(),
            unsentIds = get<ObserveUnsentCategoriesUseCase>().invoke(),
            asyncTaskUtils = AsyncTaskUtils(get(), CategoriesScreenAnalytic),
        )
    }
    viewModel { params ->
        val key = params.get<CategoryEditNavKey>()
        CategoryEditViewModel(
            categoryId = key.categoryId,
            initialIncome = key.incomeFlow,
            newCategoryId = key.newCategoryId,
            analyticSender = get(),
            categories = get(),
            saveCategory = get(),
            deleteCategory = get(),
            categoryUsage = get(),
            messenger = ToastCenterMessenger(get()),
            clock = get(),
            ids = get(),
            asyncTaskUtils = AsyncTaskUtils(get(), CategoryEditScreenAnalytic),
        )
    }
    factory<SettingsEntryProvider>(named("settings_entries_tags")) { TagsSettingsEntries() }
    viewModel {
        TagsViewModel(
            analyticSender = get(),
            tags = get<ObserveTagsUseCase>().invoke(),
            unsentIds = get<ObserveUnsentTagsUseCase>().invoke(),
            asyncTaskUtils = AsyncTaskUtils(get(), TagsScreenAnalytic),
        )
    }
    viewModel { params ->
        TagEditViewModel(
            tagId = params.get<TagEditNavKey>().tagId,
            analyticSender = get(),
            tags = get(),
            saveTag = get(),
            deleteTag = get(),
            restoreTag = get(),
            tagUsage = get(),
            messenger = ToastCenterMessenger(get()),
            ids = get(),
            asyncTaskUtils = AsyncTaskUtils(get(), TagEditScreenAnalytic),
        )
    }
}
