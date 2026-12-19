package app.velor.feature.transactions.di

import app.velor.core.designsystem.component.toast.ToastCenterMessenger
import app.velor.core.domain.finance.repository.FinanceStorageAvailability
import app.velor.core.router.interfaces.NavGraph
import app.velor.core.router.interfaces.RootFeatureNavGraph
import app.velor.core.router.navkey.transactions.TransactionEditNavKey
import app.velor.core.ui.util.AsyncTaskUtils
import app.velor.feature.transactions.analytic.screen.TransactionEditScreenAnalytic
import app.velor.feature.transactions.navigation.TransactionsLaunchNavGraph
import app.velor.feature.transactions.navigation.TransactionsNavGraph
import app.velor.feature.transactions.presentation.ui.edit.viewmodel.EntryFormFactory
import app.velor.feature.transactions.presentation.ui.edit.viewmodel.TransactionEditViewModel
import org.koin.core.module.dsl.viewModel
import org.koin.core.qualifier.named
import org.koin.dsl.module

val featureTransactionsModule = module {
    factory<RootFeatureNavGraph>(named("feature_transactions_launch")) {
        TransactionsLaunchNavGraph(enabled = get<FinanceStorageAvailability>().isAvailable(), ids = get())
    }
    factory<NavGraph>(named("feature_transactions")) { TransactionsNavGraph() }
    factory { EntryFormFactory(defaultAccount = get()) }
    viewModel { params ->
        TransactionEditViewModel(
            key = params.get<TransactionEditNavKey>(),
            analyticSender = get(),
            accounts = get(),
            categories = get(),
            transactions = get(),
            saveTransaction = get(),
            undoSave = get(),
            formFactory = get(),
            messenger = ToastCenterMessenger(get()),
            clock = get(),
            ids = get(),
            asyncTaskUtils = AsyncTaskUtils(get(), TransactionEditScreenAnalytic),
        )
    }
}
