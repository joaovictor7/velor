package app.velor.feature.home.di

import app.velor.core.common.provider.DispatcherProvider
import app.velor.core.designsystem.component.toast.ToastCenterMessenger
import app.velor.core.domain.finance.provider.AlertScheduler
import app.velor.core.domain.finance.usecase.ObserveUnreadAlertCountUseCase
import app.velor.core.domain.finance.usecase.ObserveSyncStatusUseCase
import app.velor.core.router.interfaces.NavGraph
import app.velor.core.router.interfaces.RootFeatureNavGraph
import app.velor.core.ui.util.AsyncTaskUtils
import app.velor.feature.home.analytic.screen.HomeScreenAnalytic
import app.velor.feature.home.analytic.screen.NotificationsScreenAnalytic
import app.velor.feature.home.navigation.HomeNavGraph
import app.velor.feature.home.navigation.HomeTabNavGraph
import app.velor.feature.home.presentation.ui.home.viewmodel.HomeViewModel
import app.velor.feature.home.presentation.ui.notifications.viewmodel.NotificationsViewModel
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.map
import org.koin.core.module.dsl.viewModel
import org.koin.core.qualifier.named
import org.koin.dsl.module

val featureHomeModule = module {
    factory<RootFeatureNavGraph>(named("feature_home_tab")) {
        HomeTabNavGraph()
    }
    factory<NavGraph>(named("feature_home")) { HomeNavGraph() }
    viewModel {
        NotificationsViewModel(
            analyticSender = get(),
            observeAlerts = get(),
            markAllRead = get(),
            clock = get(),
            asyncTaskUtils = AsyncTaskUtils(get(), NotificationsScreenAnalytic),
        )
    }
    viewModel {
        val alertsSupported = get<AlertScheduler>().isSupported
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
            alertsSupported = alertsSupported,
            unreadAlerts = if (alertsSupported) get<ObserveUnreadAlertCountUseCase>()() else emptyFlow(),
            alertPreferences = get(),
        )
    }
}
