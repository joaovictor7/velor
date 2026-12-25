package app.velor.feature.root.di

import app.velor.core.common.provider.NetworkProvider
import app.velor.core.domain.finance.usecase.ObserveSyncStatusUseCase
import app.velor.core.router.interfaces.NavGraph
import app.velor.core.ui.util.AsyncTaskUtils
import app.velor.feature.root.analytic.screen.RootScreenAnalytic
import app.velor.feature.root.navigation.NavGraphImpl
import app.velor.feature.root.presentation.state.DefaultCategoryNameProvider
import app.velor.feature.root.presentation.state.ResourceDefaultCategoryNameProvider
import app.velor.feature.root.presentation.ui.root.viewmodel.RootViewModel
import kotlinx.coroutines.flow.map
import org.koin.core.module.dsl.viewModel
import org.koin.core.qualifier.named
import org.koin.dsl.module

val featureRootModule = module {
    factory<NavGraph>(named("feature_root")) { NavGraphImpl() }
    factory<DefaultCategoryNameProvider> { ResourceDefaultCategoryNameProvider() }
    viewModel {
        RootViewModel(
            analyticSender = get(),
            navGraphs = getAll(),
            financeStorage = get(),
            seedDefaultCategoriesUseCase = get(),
            completeMonthlyOccurrences = get(),
            clock = get(),
            signOutUseCase = get(),
            defaultCategoryNames = get(),
            asyncTaskUtils = AsyncTaskUtils(get(), RootScreenAnalytic),
            recordLastAccess = get(),
            syncAttention = get<ObserveSyncStatusUseCase>().observe().map { it.needsAttention },
            isOnline = { get<NetworkProvider>().internetIsConnected },
        )
    }
}
