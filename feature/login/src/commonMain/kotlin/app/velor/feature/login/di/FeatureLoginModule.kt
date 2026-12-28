package app.velor.feature.login.di

import app.velor.core.domain.finance.repository.FinanceStorage
import app.velor.core.designsystem.component.toast.ToastCenterMessenger
import app.velor.core.router.interfaces.NavGraph
import app.velor.core.ui.util.AsyncTaskUtils
import app.velor.feature.login.analytic.screen.CheckEmailScreenAnalytic
import app.velor.feature.login.analytic.screen.ConsentScreenAnalytic
import app.velor.feature.login.analytic.screen.DevServerScreenAnalytic
import app.velor.feature.login.analytic.screen.SignInScreenAnalytic
import app.velor.feature.login.analytic.screen.SignUpNameScreenAnalytic
import app.velor.feature.login.analytic.screen.SignUpPasswordScreenAnalytic
import app.velor.feature.login.analytic.screen.UnavailableScreenAnalytic
import app.velor.feature.login.analytic.screen.WelcomeScreenAnalytic
import app.velor.feature.login.navigation.NavGraphImpl
import app.velor.feature.login.presentation.ui.checkemail.viewmodel.CheckEmailViewModel
import app.velor.feature.login.presentation.ui.consent.viewmodel.ConsentViewModel
import app.velor.feature.login.presentation.ui.devserver.viewmodel.DevServerViewModel
import app.velor.feature.login.presentation.ui.lastaccess.LastAccessViewModel
import app.velor.feature.login.presentation.ui.signin.viewmodel.SignInViewModel
import app.velor.feature.login.presentation.ui.signupname.viewmodel.SignUpNameViewModel
import app.velor.feature.login.presentation.ui.signuppassword.viewmodel.SignUpPasswordViewModel
import app.velor.feature.login.presentation.ui.unavailable.viewmodel.UnavailableViewModel
import app.velor.feature.login.presentation.ui.welcome.viewmodel.WelcomeViewModel
import org.koin.core.module.dsl.viewModel
import org.koin.core.qualifier.named
import org.koin.dsl.module

val featureLoginModule = module {
    factory<NavGraph>(named("feature_login")) { NavGraphImpl(bffEndpointRepository = get()) }
    viewModel { LastAccessViewModel(lastAccessSnapshotRepository = get(), clock = get(), accountNotices = get()) }
    viewModel {
        WelcomeViewModel(
            analyticSender = get(),
            bffEndpointRepository = get(),
            googleSignInSupport = get(),
            legalDocumentsProvider = get(),
            accountNotices = get(),
            signInWithGoogleUseCase = get(),
            messenger = ToastCenterMessenger(get()),
            warmUpServer = get(),
            keepSignedInRepository = get(),
            asyncTaskUtils = AsyncTaskUtils(get(), WelcomeScreenAnalytic),
        )
    }
    viewModel {
        SignInViewModel(
            analyticSender = get(),
            signInUseCase = get(),
            sendPasswordResetUseCase = get(),
            accountNotices = get(),
            messenger = ToastCenterMessenger(get()),
            warmUpServer = get(),
            keepSignedInRepository = get(),
            asyncTaskUtils = AsyncTaskUtils(get(), SignInScreenAnalytic),
            dataOnDevice = get<FinanceStorage>().keepsDataOnDevice,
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
            bffHealthRepository = get(),
            invalidateSessionUseCase = get(),
            asyncTaskUtils = AsyncTaskUtils(get(), DevServerScreenAnalytic),
        )
    }
    viewModel {
        SignUpNameViewModel(
            analyticSender = get(),
            warmUpServer = get(),
            asyncTaskUtils = AsyncTaskUtils(get(), SignUpNameScreenAnalytic),
        )
    }
    viewModel {
        SignUpPasswordViewModel(
            analyticSender = get(),
            signUpUseCase = get(),
            legalDocumentsProvider = get(),
            messenger = ToastCenterMessenger(get()),
            warmUpServer = get(),
            keepSignedInRepository = get(),
            asyncTaskUtils = AsyncTaskUtils(get(), SignUpPasswordScreenAnalytic),
        )
    }
    viewModel {
        ConsentViewModel(
            analyticSender = get(),
            observeAuthStateUseCase = get(),
            acceptConsentsUseCase = get(),
            signOutUseCase = get(),
            invalidateSessionUseCase = get(),
            legalDocumentsProvider = get(),
            messenger = ToastCenterMessenger(get()),
            asyncTaskUtils = AsyncTaskUtils(get(), ConsentScreenAnalytic),
        )
    }
    viewModel {
        CheckEmailViewModel(
            analyticSender = get(),
            observeAuthStateUseCase = get(),
            confirmEmailVerifiedUseCase = get(),
            resendEmailVerificationUseCase = get(),
            signOutUseCase = get(),
            invalidateSessionUseCase = get(),
            syncAccountBestEffortUseCase = get(),
            messenger = ToastCenterMessenger(get()),
            asyncTaskUtils = AsyncTaskUtils(get(), CheckEmailScreenAnalytic),
        )
    }
}
