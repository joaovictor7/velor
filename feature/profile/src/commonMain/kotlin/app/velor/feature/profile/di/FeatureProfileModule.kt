package app.velor.feature.profile.di

import app.velor.core.designsystem.component.toast.ToastCenterMessenger
import app.velor.core.domain.finance.repository.FinanceStorage
import app.velor.core.domain.finance.repository.FinanceStorageAvailability
import app.velor.core.router.interfaces.NavGraph
import app.velor.core.router.interfaces.SettingsEntryProvider
import app.velor.core.ui.util.AsyncTaskUtils
import app.velor.feature.profile.analytic.screen.ProfileScreenAnalytic
import app.velor.feature.profile.navigation.ProfileNavGraph
import app.velor.feature.profile.navigation.ProfileSettingsEntries
import app.velor.feature.profile.presentation.ui.profile.viewmodel.ProfileViewModel
import org.koin.core.module.dsl.viewModel
import org.koin.core.qualifier.named
import org.koin.dsl.module

val featureProfileModule = module {
    factory<NavGraph>(named("feature_profile")) { ProfileNavGraph() }
    factory<SettingsEntryProvider>(named("settings_entries_profile")) { ProfileSettingsEntries() }
    viewModel {
        ProfileViewModel(
            analyticSender = get(),
            authRepository = get(),
            accounts = get(),
            notices = get(),
            sendPasswordReset = get(),
            deleteUserAccount = get(),
            messenger = ToastCenterMessenger(get()),
            exportAvailable = get<FinanceStorageAvailability>().isAvailable(),
            asyncTaskUtils = AsyncTaskUtils(get(), ProfileScreenAnalytic),
            dataOnDevice = get<FinanceStorage>().keepsDataOnDevice,
        )
    }
}
