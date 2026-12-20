package app.velor.feature.home.di

import app.velor.core.common.provider.DispatcherProvider
import app.velor.core.designsystem.component.toast.ToastCenterMessenger
import app.velor.core.domain.finance.repository.FinanceStorageAvailability
import app.velor.core.domain.finance.usecase.ObserveSyncStatusUseCase
import app.velor.core.router.interfaces.RootFeatureNavGraph
import app.velor.core.ui.util.AsyncTaskUtils
import app.velor.feature.home.analytic.screen.HomeScreenAnalytic
import app.velor.feature.home.navigation.HomeTabNavGraph
import app.velor.feature.home.presentation.ui.home.viewmodel.HomeViewModel
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.map
import org.koin.core.module.dsl.viewModel
import org.koin.core.qualifier.named
import org.koin.dsl.module

val featureHomeModule = module {
    factory<RootFeatureNavGraph>(named("feature_home_tab")) {
        HomeTabNavGraph(enabled = get<FinanceStorageAvailability>().isAvailable())
    }
    viewModel {
        HomeViewModel(
            analyticSender = get(),
            observeLedger = get(),
            institutionRepository = get(),
            categories = get(),
            series = get(),
            appPreferences = get(),
            settleEntry = get(),
            ids = get(),
            messenger = ToastCenterMessenger(get()),
            computation = get<DispatcherProvider>().default,
            asyncTaskUtils = AsyncTaskUtils(get(), HomeScreenAnalytic),
            syncAttention = getOrNull<ObserveSyncStatusUseCase>()?.observe()?.map { it.needsAttention } ?: emptyFlow(),
        )
    }
}
