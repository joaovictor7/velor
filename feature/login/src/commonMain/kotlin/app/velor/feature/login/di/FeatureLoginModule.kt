package app.velor.feature.login.di

import app.velor.core.router.interfaces.NavGraph
import app.velor.core.ui.util.AsyncTaskUtils
import app.velor.feature.login.analytic.screen.DevServerScreenAnalytic
import app.velor.feature.login.analytic.screen.SignInScreenAnalytic
import app.velor.feature.login.analytic.screen.UnavailableScreenAnalytic
import app.velor.feature.login.analytic.screen.WelcomeScreenAnalytic
import app.velor.feature.login.navigation.NavGraphImpl
import app.velor.feature.login.presentation.ui.devserver.viewmodel.DevServerViewModel
import app.velor.feature.login.presentation.ui.signin.viewmodel.SignInViewModel
import app.velor.feature.login.presentation.ui.unavailable.viewmodel.UnavailableViewModel
import app.velor.feature.login.presentation.ui.welcome.viewmodel.WelcomeViewModel
import org.koin.core.module.dsl.viewModel
import org.koin.core.qualifier.named
import org.koin.dsl.module

val featureLoginModule = module {
    factory<NavGraph>(named("feature_login")) { NavGraphImpl(bffEndpointRepository = get()) }
    viewModel {
        WelcomeViewModel(
            analyticSender = get(),
            bffEndpointRepository = get(),
            asyncTaskUtils = AsyncTaskUtils(get(), WelcomeScreenAnalytic),
        )
    }
    viewModel {
        SignInViewModel(
            analyticSender = get(),
            signInUseCase = get(),
            sendPasswordResetUseCase = get(),
            asyncTaskUtils = AsyncTaskUtils(get(), SignInScreenAnalytic),
        )
    }
    viewModel {
        UnavailableViewModel(
            analyticSender = get(),
            resolveStartDestinationUseCase = get(),
            bffEndpointRepository = get(),
            asyncTaskUtils = AsyncTaskUtils(get(), UnavailableScreenAnalytic),
        )
    }
    viewModel {
        DevServerViewModel(
            analyticSender = get(),
            bffEndpointRepository = get(),
            checkBffHealthUseCase = get(),
            asyncTaskUtils = AsyncTaskUtils(get(), DevServerScreenAnalytic),
        )
    }
}
