package app.velor.core.data.di

import app.velor.core.common.application.ApplicationRunner
import app.velor.core.common.provider.DispatcherProvider
import app.velor.core.common.provider.NetworkProvider
import app.velor.core.data.sync.AnalyticSyncFailureReporter
import app.velor.core.data.sync.BffSyncRemote
import app.velor.core.data.sync.SyncBackgroundSchedule
import app.velor.core.data.sync.SyncFailureReporter
import app.velor.core.data.sync.SyncTriggers
import app.velor.core.data.sync.observeConnection
import app.velor.core.domain.finance.provider.AlertTapCenter
import app.velor.core.domain.finance.repository.FinanceStorage
import app.velor.core.domain.finance.repository.PrincipalCurrencyRepository
import app.velor.core.domain.finance.repository.SyncLocalStore
import app.velor.core.domain.finance.sync.PrincipalCurrencySync
import app.velor.core.domain.finance.sync.SyncRemote
import app.velor.core.domain.finance.sync.SyncTrigger
import app.velor.core.domain.finance.usecase.AdjustAccountBalanceUseCase
import app.velor.core.domain.finance.usecase.ApplyFinanceImportUseCase
import app.velor.core.domain.finance.usecase.ArchiveAccountUseCase
import app.velor.core.domain.finance.usecase.AwaitFirstSyncUseCase
import app.velor.core.domain.finance.usecase.CompleteMonthlyOccurrencesUseCase
import app.velor.core.domain.finance.usecase.ConvertToSeriesUseCase
import app.velor.core.domain.finance.usecase.CreateSeriesUseCase
import app.velor.core.domain.finance.usecase.DeleteAccountUseCase
import app.velor.core.domain.finance.usecase.DeleteCategoryUseCase
import app.velor.core.domain.finance.usecase.DeleteSeriesOccurrenceUseCase
import app.velor.core.domain.finance.usecase.DeleteTagUseCase
import app.velor.core.domain.finance.usecase.EditBalanceAdjustmentUseCase
import app.velor.core.domain.finance.usecase.EditSeriesOccurrenceUseCase
import app.velor.core.domain.finance.usecase.ExportFinanceDataUseCase
import app.velor.core.domain.finance.usecase.FollowAlertTapsUseCase
import app.velor.core.domain.finance.usecase.GetCategoryUsageUseCase
import app.velor.core.domain.finance.usecase.GetDefaultEntryAccountUseCase
import app.velor.core.domain.finance.usecase.GetTagUsageUseCase
import app.velor.core.domain.finance.usecase.MarkAlertGroupReadUseCase
import app.velor.core.domain.finance.usecase.MarkAllAlertsReadUseCase
import app.velor.core.domain.finance.usecase.ObserveAlertsUseCase
import app.velor.core.domain.finance.usecase.ObserveLedgerUseCase
import app.velor.core.domain.finance.usecase.ObserveSyncStatusUseCase
import app.velor.core.domain.finance.usecase.ObserveTagsUseCase
import app.velor.core.domain.finance.usecase.ObserveUnreadAlertCountUseCase
import app.velor.core.domain.finance.usecase.ObserveUnsentCategoriesUseCase
import app.velor.core.domain.finance.usecase.ObserveUnsentTagsUseCase
import app.velor.core.domain.finance.usecase.PrepareFinanceImportUseCase
import app.velor.core.domain.finance.usecase.RecordLastAccessUseCase
import app.velor.core.domain.finance.usecase.ReplanAlertsUseCase
import app.velor.core.domain.finance.usecase.RestoreTagUseCase
import app.velor.core.domain.finance.usecase.ReturnToStatementUseCase
import app.velor.core.domain.finance.usecase.SaveAccountUseCase
import app.velor.core.domain.finance.usecase.SaveCategoryUseCase
import app.velor.core.domain.finance.usecase.SaveTagUseCase
import app.velor.core.domain.finance.usecase.SaveTransactionUseCase
import app.velor.core.domain.finance.usecase.SeedDefaultCategoriesUseCase
import app.velor.core.domain.finance.usecase.SetTransactionSettledUseCase
import app.velor.core.domain.finance.usecase.SettleEntryUseCase
import app.velor.core.domain.finance.usecase.StopSeriesRepeatingUseCase
import app.velor.core.domain.finance.usecase.SyncNowUseCase
import app.velor.core.domain.finance.usecase.UndoCreateSeriesUseCase
import app.velor.core.domain.finance.usecase.UndoSaveTransactionUseCase
import app.velor.core.domain.finance.usecase.UndoSeriesChangeUseCase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.combine
import org.koin.core.module.dsl.factoryOf
import org.koin.core.module.dsl.singleOf
import org.koin.core.qualifier.named
import org.koin.dsl.module
import kotlin.time.Duration

internal expect val platformSyncDebounce: Duration

internal val coreDataFinanceModule = module {
    factoryOf(::SeedDefaultCategoriesUseCase)
    single {
        AwaitFirstSyncUseCase(
            auth = get(),
            store = get(),
            finishedGeneration = get<SyncNowUseCase>().finishedGeneration,
            connectivity = get<NetworkProvider>().observeConnection(),
        )
    }
    single {
        val awaitFirstSync = get<AwaitFirstSyncUseCase>()
        val store = get<SyncLocalStore>()
        val resumeSync = combine(
            get<SyncTriggers>().isResumeRun,
            get<SyncNowUseCase>().isRunning,
        ) { resumed, running -> resumed && running }
        ObserveLedgerUseCase(
            readings = get(),
            clock = get(),
            dispatcher = get<DispatcherProvider>().default,
            generation = get<FinanceStorage>().generation,
            principalCurrency = get<PrincipalCurrencyRepository>().observe(),
            refusedIds = get<SyncNowUseCase>().refusedIds,
            resumeSync = resumeSync,
            hasRecords = { store.hasRecords() },
            awaitFirstSync = { awaitFirstSync(it) },
        )
    }
    single { RecordLastAccessUseCase(get(), get(), get(), get<DispatcherProvider>().default) }
    factoryOf(::SaveAccountUseCase)
    factoryOf(::ArchiveAccountUseCase)
    factoryOf(::DeleteAccountUseCase)
    factoryOf(::AdjustAccountBalanceUseCase)
    factoryOf(::GetCategoryUsageUseCase)
    factoryOf(::SaveCategoryUseCase)
    factoryOf(::DeleteCategoryUseCase)
    factoryOf(::SaveTagUseCase)
    factoryOf(::DeleteTagUseCase)
    factoryOf(::RestoreTagUseCase)
    factoryOf(::GetTagUsageUseCase)
    factoryOf(::ObserveTagsUseCase)
    factoryOf(::SaveTransactionUseCase)
    factoryOf(::UndoSaveTransactionUseCase)
    factoryOf(::SetTransactionSettledUseCase)
    factoryOf(::ReturnToStatementUseCase)
    factoryOf(::SettleEntryUseCase)
    factoryOf(::CreateSeriesUseCase)
    factoryOf(::UndoCreateSeriesUseCase)
    factoryOf(::ConvertToSeriesUseCase)
    factoryOf(::EditBalanceAdjustmentUseCase)
    factoryOf(::EditSeriesOccurrenceUseCase)
    factoryOf(::DeleteSeriesOccurrenceUseCase)
    factoryOf(::StopSeriesRepeatingUseCase)
    factoryOf(::UndoSeriesChangeUseCase)
    singleOf(::CompleteMonthlyOccurrencesUseCase)
    factory { ExportFinanceDataUseCase(get(), get(), get(), get<DispatcherProvider>().default) }
    factory { PrepareFinanceImportUseCase(get(), get(), get<DispatcherProvider>().default) }
    factory { ApplyFinanceImportUseCase(get(), get(), get(), get(), get<DispatcherProvider>().default) }
    factory { GetDefaultEntryAccountUseCase(get(), get()) }

    factory {
        ObserveAlertsUseCase(get(), get(), get(), get(), get(), get(), get<DispatcherProvider>().default)
    }
    factoryOf(::ObserveUnreadAlertCountUseCase)
    factoryOf(::MarkAllAlertsReadUseCase)
    factoryOf(::MarkAlertGroupReadUseCase)
    single {
        ReplanAlertsUseCase(get(), get(), get(), get(), get(), get(), get(), get<DispatcherProvider>().default)
    }

    single<SyncRemote> { BffSyncRemote(get(), get(), get()) }
    single {
        val completeOccurrences = get<CompleteMonthlyOccurrencesUseCase>()
        val network = get<NetworkProvider>()
        SyncNowUseCase(
            store = get(),
            remote = get(),
            principalCurrency = get(),
            clock = get(),
            ids = get(),
            isOnline = { network.canTryInternet },
            generation = get<FinanceStorage>().generation,
            completeOccurrences = { completeOccurrences() },
        )
    }
    single {
        ObserveSyncStatusUseCase(
            auth = get(),
            store = get(),
            sync = get(),
            clock = get(),
            connectivity = get<NetworkProvider>().observeConnection(),
            keepsDataOnDevice = get<FinanceStorage>().keepsDataOnDevice,
        )
    }
    single { ObserveUnsentCategoriesUseCase(store = get(), refusedIds = get<SyncNowUseCase>().refusedIds) }
    single { ObserveUnsentTagsUseCase(store = get(), refusedIds = get<SyncNowUseCase>().refusedIds) }
    single<SyncFailureReporter> { AnalyticSyncFailureReporter(get()) }
    single { SyncBackgroundSchedule(get()) }
    single { AlertTapCenter() }
    single { FollowAlertTapsUseCase(get(), get(), get(), get(), get()) }
    single {
        val syncNow = get<SyncNowUseCase>()
        val principalCurrency = get<PrincipalCurrencySync>()
        SyncTriggers(
            auth = get(),
            storage = get(),
            store = get(),
            background = get(),
            sync = { syncNow() },
            isRunning = syncNow.isRunning,
            hasPendingCurrency = { principalCurrency.readPending() != null },
            clock = get(),
            reporter = get(),
            scope = CoroutineScope(SupervisorJob() + get<DispatcherProvider>().default),
            debounce = platformSyncDebounce,
        )
    }
    single<SyncTrigger> { get<SyncTriggers>() }
    single<ApplicationRunner>(named("core_data_sync")) { get<SyncTriggers>() }
}
