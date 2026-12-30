package app.velor.feature.settings.di

import app.velor.core.domain.finance.provider.AlertScheduler
import app.velor.feature.settings.analytic.screen.NotificationSettingsScreenAnalytic
import app.velor.feature.settings.presentation.ui.notifications.viewmodel.NotificationSettingsViewModel
import app.velor.core.designsystem.component.toast.ToastCenterMessenger
import app.velor.core.router.interfaces.NavGraph
import app.velor.core.ui.util.AsyncTaskUtils
import app.velor.core.domain.finance.repository.FinanceStorage
import app.velor.core.domain.finance.usecase.ObserveSyncStatusUseCase
import app.velor.core.domain.finance.usecase.SyncNowUseCase
import app.velor.core.router.interfaces.SettingsEntryProvider
import app.velor.feature.settings.analytic.screen.ExportDataScreenAnalytic
import app.velor.feature.settings.analytic.screen.ImportDataScreenAnalytic
import app.velor.feature.settings.analytic.screen.SettingsScreenAnalytic
import app.velor.feature.settings.analytic.screen.SyncScreenAnalytic
import app.velor.feature.settings.navigation.DataExchangeSettingsEntries
import app.velor.feature.settings.navigation.NavGraphImpl
import app.velor.feature.settings.presentation.ui.dataexport.ExportViewModel
import app.velor.feature.settings.presentation.ui.dataimport.ImportViewModel
import app.velor.feature.settings.presentation.model.observeUi
import app.velor.core.common.provider.NetworkProvider
import app.velor.feature.settings.presentation.ui.settings.viewmodel.SettingsViewModel
import app.velor.feature.settings.presentation.ui.sync.viewmodel.SyncViewModel
import org.koin.core.module.dsl.viewModel
import org.koin.core.qualifier.named
import org.koin.dsl.module

val featureSettingsModule = module {
    factory<NavGraph>(named("feature_settings")) { NavGraphImpl() }
    factory<SettingsEntryProvider>(named("settings_entries_data_exchange")) {
        DataExchangeSettingsEntries()
    }
    viewModel {
        val syncNow = get<SyncNowUseCase>()
        ExportViewModel(
            analyticSender = get(),
            exportData = get(),
            storage = get(),
            syncStatus = get<ObserveSyncStatusUseCase>().observe(),
            runSync = { syncNow() },
            asyncTaskUtils = AsyncTaskUtils(get(), ExportDataScreenAnalytic),
        )
    }
    viewModel {
        val syncNow = get<SyncNowUseCase>()
        ImportViewModel(
            analyticSender = get(),
            prepareImport = get(),
            applyImport = get(),
            storage = get(),
            syncStatus = get<ObserveSyncStatusUseCase>().observe(),
            runSync = { syncNow() },
            asyncTaskUtils = AsyncTaskUtils(get(), ImportDataScreenAnalytic),
        )
    }
    viewModel {
        val syncNow = get<SyncNowUseCase>()
        SyncViewModel(
            analyticSender = get(),
            runSync = { syncNow() },
            status = get<ObserveSyncStatusUseCase>().observeUi(get()),
            messenger = ToastCenterMessenger(get()),
            asyncTaskUtils = AsyncTaskUtils(get(), SyncScreenAnalytic),
            dataOnDevice = get<FinanceStorage>().keepsDataOnDevice,
        )
    }
    viewModel {
        val syncNow = get<SyncNowUseCase>()
        SettingsViewModel(
            analyticSender = get(),
            appPreferencesRepository = get(),
            buildConfigProvider = get(),
            bffEndpointRepository = get(),
            principalCurrency = get(),
            messenger = ToastCenterMessenger(get()),
            signOutUseCase = get(),
            entryProviders = getAll(),
            asyncTaskUtils = AsyncTaskUtils(get(), SettingsScreenAnalytic),
            syncStatus = get<ObserveSyncStatusUseCase>().observeUi(get()),
            runSync = { syncNow() },
            isOnline = { get<NetworkProvider>().canTryInternet },
            dataOnDevice = get<FinanceStorage>().keepsDataOnDevice,
            alertsSupported = get<AlertScheduler>().isSupported,
        )
    }
    viewModel {
        NotificationSettingsViewModel(
            analyticSender = get(),
            alertPreferences = get(),
            messenger = ToastCenterMessenger(get()),
            asyncTaskUtils = AsyncTaskUtils(get(), NotificationSettingsScreenAnalytic),
        )
    }
}
