package app.velor.feature.transactions.di

import app.velor.core.common.provider.DispatcherProvider
import app.velor.core.designsystem.component.toast.ToastCenterMessenger
import app.velor.core.domain.finance.repository.FinanceStorageAvailability
import app.velor.core.domain.finance.rule.GenericEntryTitles
import app.velor.core.router.interfaces.NavGraph
import app.velor.core.router.interfaces.RootFeatureNavGraph
import app.velor.core.router.navkey.transactions.LedgerNavKey
import app.velor.core.router.navkey.transactions.TransactionEditNavKey
import app.velor.feature.transactions.analytic.screen.LedgerScreenAnalytic
import app.velor.feature.transactions.analytic.screen.TransactionDetailScreenAnalytic
import app.velor.feature.transactions.domain.quickentry.GetQuickEntryContextUseCase
import app.velor.feature.transactions.domain.quickentry.InterpretQuickEntryUseCase
import app.velor.feature.transactions.navigation.TransactionsTabNavGraph
import app.velor.feature.transactions.presentation.ui.detail.viewmodel.TransactionDetailViewModel
import app.velor.feature.transactions.presentation.ui.ledger.viewmodel.LedgerViewModel
import app.velor.core.ui.util.AsyncTaskUtils
import app.velor.feature.transactions.analytic.screen.TransactionEditScreenAnalytic
import app.velor.feature.transactions.navigation.TransactionsLaunchNavGraph
import app.velor.feature.transactions.navigation.TransactionsNavGraph
import app.velor.feature.transactions.presentation.ui.edit.viewmodel.EntryFormFactory
import app.velor.feature.transactions.presentation.ui.edit.viewmodel.TransactionEditViewModel
import app.velor.feature.transactions.resources.Res
import app.velor.feature.transactions.resources.tx_invoice_months
import app.velor.feature.transactions.resources.tx_month_with_year
import org.jetbrains.compose.resources.getString
import org.jetbrains.compose.resources.getStringArray
import org.koin.core.module.dsl.viewModel
import org.koin.core.qualifier.named
import org.koin.dsl.module
import app.velor.core.designsystem.resources.Res as DesignSystemRes
import app.velor.core.designsystem.resources.ledger_entry_adjustment
import app.velor.core.designsystem.resources.ledger_entry_transfer

val featureTransactionsModule = module {
    factory<RootFeatureNavGraph>(named("feature_transactions_launch")) {
        TransactionsLaunchNavGraph(enabled = get<FinanceStorageAvailability>().isAvailable(), ids = get())
    }
    factory<RootFeatureNavGraph>(named("feature_transactions_tab")) {
        TransactionsTabNavGraph(enabled = get<FinanceStorageAvailability>().isAvailable())
    }
    factory<NavGraph>(named("feature_transactions")) { TransactionsNavGraph() }
    factory { EntryFormFactory(defaultAccount = get()) }
    factory { InterpretQuickEntryUseCase() }
    factory {
        GetQuickEntryContextUseCase(
            accounts = get(),
            categories = get(),
            transactions = get(),
            clock = get(),
            dispatcher = get<DispatcherProvider>().default,
        )
    }
    viewModel { params ->
        LedgerViewModel(
            key = params.getOrNull<LedgerNavKey>(),
            analyticSender = get(),
            observeLedger = get(),
            categories = get(),
            series = get(),
            institutions = get(),
            settleEntry = get(),
            messenger = ToastCenterMessenger(get()),
            clock = get(),
            entryTitles = {
                GenericEntryTitles(
                    transfer = getString(DesignSystemRes.string.ledger_entry_transfer),
                    adjustment = getString(DesignSystemRes.string.ledger_entry_adjustment),
                )
            },
            computation = get<DispatcherProvider>().default,
            asyncTaskUtils = AsyncTaskUtils(get(), LedgerScreenAnalytic),
        )
    }
    viewModel { params ->
        TransactionDetailViewModel(
            transactionId = params.get(),
            analyticSender = get(),
            observeLedger = get(),
            categories = get(),
            series = get(),
            institutions = get(),
            transactions = get(),
            setSettled = get(),
            undoSave = get(),
            deleteSeries = get(),
            stopSeries = get(),
            undoSeries = get(),
            moveInstallment = get(),
            messenger = ToastCenterMessenger(get()),
            clock = get(),
            ids = get(),
            statementMonthName = { month, withYear ->
                val name = getStringArray(Res.array.tx_invoice_months)[month.month.ordinal]
                if (withYear) getString(Res.string.tx_month_with_year, name, month.year) else name
            },
            computation = get<DispatcherProvider>().default,
            asyncTaskUtils = AsyncTaskUtils(get(), TransactionDetailScreenAnalytic),
        )
    }
    viewModel { params ->
        TransactionEditViewModel(
            key = params.get<TransactionEditNavKey>(),
            analyticSender = get(),
            accounts = get(),
            categories = get(),
            transactions = get(),
            institutions = get(),
            observeLedger = get(),
            seriesRepository = get(),
            saveTransaction = get(),
            undoSave = get(),
            createSeries = get(),
            undoCreateSeries = get(),
            editSeries = get(),
            convertToSeries = get(),
            editAdjustment = get(),
            undoSeries = get(),
            formFactory = get(),
            messenger = ToastCenterMessenger(get()),
            clock = get(),
            ids = get(),
            interpretQuickEntry = get(),
            quickEntryContext = get(),
            asyncTaskUtils = AsyncTaskUtils(get(), TransactionEditScreenAnalytic),
        )
    }
}
