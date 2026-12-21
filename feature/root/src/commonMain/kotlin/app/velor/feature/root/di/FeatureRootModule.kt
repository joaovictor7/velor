package app.velor.feature.root.di

import app.velor.core.common.provider.NetworkProvider
import app.velor.core.domain.finance.repository.FinanceStorageAvailability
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
        val hasFinanceStorage = get<FinanceStorageAvailability>().isAvailable()
        RootViewModel(
            analyticSender = get(),
            navGraphs = getAll(),
            financeStorage = if (hasFinanceStorage) get() else null,
            seedDefaultCategoriesUseCase = if (hasFinanceStorage) get() else null,
            completeMonthlyOccurrences = if (hasFinanceStorage) get() else null,
            clock = if (hasFinanceStorage) get() else null,
            signOutUseCase = get(),
            defaultCategoryNames = get(),
            asyncTaskUtils = AsyncTaskUtils(get(), RootScreenAnalytic),
            recordLastAccess = if (hasFinanceStorage) get() else null,
            syncAttention = getOrNull<ObserveSyncStatusUseCase>()?.observe()?.map { it.needsAttention },
            isOnline = { get<NetworkProvider>().internetIsConnected },
        )
    }
}
