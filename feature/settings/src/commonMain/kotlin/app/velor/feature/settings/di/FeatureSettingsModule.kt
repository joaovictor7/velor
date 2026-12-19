package app.velor.feature.settings.di

import app.velor.core.router.interfaces.NavGraph
import app.velor.core.ui.util.AsyncTaskUtils
import app.velor.feature.settings.analytic.screen.SettingsScreenAnalytic
import app.velor.feature.settings.navigation.NavGraphImpl
import app.velor.feature.settings.presentation.ui.settings.viewmodel.SettingsViewModel
import org.koin.core.module.dsl.viewModel
import org.koin.core.qualifier.named
import org.koin.dsl.module

val featureSettingsModule = module {
    factory<NavGraph>(named("feature_settings")) { NavGraphImpl() }
    viewModel {
        SettingsViewModel(
            analyticSender = get(),
            appPreferencesRepository = get(),
            buildConfigProvider = get(),
            bffEndpointRepository = get(),
            signOutUseCase = get(),
            entryProviders = getAll(),
            asyncTaskUtils = AsyncTaskUtils(get(), SettingsScreenAnalytic),
        )
    }
}
