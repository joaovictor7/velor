package app.velor.shared.di

import app.velor.shared.analytic.screen.MainScreenAnalytic
import app.velor.core.domain.finance.usecase.SyncNowUseCase
import app.velor.core.ui.util.AsyncTaskUtils
import app.velor.shared.domain.usecase.GetAppThemeUseCase
import app.velor.shared.presentation.ui.main.viewmodel.MainViewModel
import org.koin.core.module.dsl.singleOf
import org.koin.core.module.dsl.viewModel
import org.koin.dsl.module

internal val sharedModule = module {
    singleOf(::GetAppThemeUseCase)
    viewModel {
        MainViewModel(
            getAppThemeUseCase = get(),
            appPreferencesRepository = get(),
            resolveStartDestinationUseCase = get(),
            observeAuthStateUseCase = get(),
            toastCenter = get(),
            financeClock = get(),
            syncTrigger = get(),
            navGraphs = getAll(),
            asyncTaskUtils = AsyncTaskUtils(get(), MainScreenAnalytic),
            savedState = get(),
            newSyncData = get<SyncNowUseCase>().newData,
        )
    }
}
