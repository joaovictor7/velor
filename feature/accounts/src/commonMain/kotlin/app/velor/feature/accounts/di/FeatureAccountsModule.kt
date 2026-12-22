package app.velor.feature.accounts.di

import app.velor.core.common.provider.DispatcherProvider
import app.velor.core.domain.finance.repository.FinanceStorageAvailability
import app.velor.core.router.interfaces.NavGraph
import app.velor.core.router.interfaces.RootFeatureNavGraph
import app.velor.core.ui.util.AsyncTaskUtils
import app.velor.feature.accounts.analytic.screen.AccountDetailScreenAnalytic
import app.velor.feature.accounts.analytic.screen.AccountEditScreenAnalytic
import app.velor.feature.accounts.analytic.screen.AccountsScreenAnalytic
import app.velor.feature.accounts.navigation.AccountsNavGraph
import app.velor.feature.accounts.navigation.AccountsTabNavGraph
import app.velor.core.designsystem.component.toast.ToastCenterMessenger
import app.velor.core.router.navkey.accounts.AccountEditNavKey
import app.velor.feature.accounts.presentation.ui.accounts.viewmodel.AccountsViewModel
import app.velor.feature.accounts.presentation.ui.detail.viewmodel.AccountDetailViewModel
import app.velor.feature.accounts.presentation.ui.edit.viewmodel.AccountEditViewModel
import org.koin.core.module.dsl.viewModel
import org.koin.core.qualifier.named
import org.koin.dsl.module

val featureAccountsModule = module {
    factory<RootFeatureNavGraph>(named("feature_accounts_tab")) {
        AccountsTabNavGraph(enabled = get<FinanceStorageAvailability>().isAvailable())
    }
    factory<NavGraph>(named("feature_accounts")) { AccountsNavGraph() }
    viewModel {
        AccountsViewModel(
            analyticSender = get(),
            observeLedger = get(),
            institutionRepository = get(),
            computation = get<DispatcherProvider>().default,
            asyncTaskUtils = AsyncTaskUtils(get(), AccountsScreenAnalytic),
        )
    }
    viewModel { params ->
        AccountDetailViewModel(
            accountId = params.get(),
            analyticSender = get(),
            observeLedger = get(),
            institutionRepository = get(),
            transactions = get(),
            archiveAccount = get(),
            adjustAccountBalance = get(),
            categories = get(),
            series = get(),
            settleEntry = get(),
            ids = get(),
            messenger = ToastCenterMessenger(get()),
            clock = get(),
            computation = get<DispatcherProvider>().default,
            asyncTaskUtils = AsyncTaskUtils(get(), AccountDetailScreenAnalytic),
        )
    }
    viewModel { params ->
        AccountEditViewModel(
            accountId = params.get<AccountEditNavKey>().accountId,
            newAccountId = params.get<AccountEditNavKey>().newAccountId,
            analyticSender = get(),
            accounts = get(),
            institutionRepository = get(),
            principalCurrency = get(),
            saveAccount = get(),
            archiveAccount = get(),
            deleteAccount = get(),
            observeLedger = get(),
            series = get(),
            clock = get(),
            ids = get(),
            messenger = ToastCenterMessenger(get()),
            computation = get<DispatcherProvider>().default,
            asyncTaskUtils = AsyncTaskUtils(get(), AccountEditScreenAnalytic),
        )
    }
}
