package app.velor.core.data.di

import app.velor.core.common.application.ApplicationRunner
import app.velor.core.common.provider.DispatcherProvider
import app.velor.core.common.provider.NetworkProvider
import app.velor.core.data.background.BackgroundScheduler
import app.velor.core.data.background.BackgroundWorker
import app.velor.core.data.background.KmpBackgroundScheduler
import app.velor.core.data.database.AnalyticUserDatabaseFailureReporter
import app.velor.core.data.database.FinanceStorageImpl
import app.velor.core.data.database.UserDatabaseFailureReporter
import app.velor.core.data.database.UserDatabaseGateway
import app.velor.core.data.database.UserDataEraserImpl
import app.velor.core.data.database.UserDatabaseProvider
import app.velor.core.data.repository.CategoryRepositoryImpl
import app.velor.core.data.repository.FinanceDataRepositoryImpl
import app.velor.core.data.repository.FinancialAccountRepositoryImpl
import app.velor.core.data.repository.FinancialTransactionRepositoryImpl
import app.velor.core.data.repository.LedgerReadingRepositoryImpl
import app.velor.core.data.repository.SyncLocalStoreImpl
import app.velor.core.data.repository.TransactionSeriesRepositoryImpl
import app.velor.core.data.sync.BffSyncRemote
import app.velor.core.data.sync.SYNC_WORKER_KEY
import app.velor.core.data.sync.AnalyticSyncFailureReporter
import app.velor.core.data.sync.SyncBackgroundSchedule
import app.velor.core.data.sync.SyncBackgroundWorker
import app.velor.core.data.sync.SyncFailureReporter
import app.velor.core.data.sync.SyncTriggers
import app.velor.core.data.sync.observeConnection
import app.velor.core.database.VelorDatabase
import app.velor.core.domain.finance.repository.CategoryRepository
import app.velor.core.domain.finance.repository.FinanceDataRepository
import app.velor.core.domain.finance.repository.FinanceStorage
import app.velor.core.domain.finance.repository.FinanceStorageAvailability
import app.velor.core.domain.finance.repository.FinancialAccountRepository
import app.velor.core.domain.finance.repository.FinancialTransactionRepository
import app.velor.core.domain.finance.repository.LedgerReadingRepository
import app.velor.core.domain.finance.repository.PrincipalCurrencyRepository
import app.velor.core.domain.finance.repository.SyncLocalStore
import app.velor.core.domain.finance.repository.TransactionSeriesRepository
import app.velor.core.domain.finance.sync.SyncRemote
import app.velor.core.domain.finance.sync.SyncTrigger
import app.velor.core.domain.finance.usecase.AwaitFirstSyncUseCase
import app.velor.core.domain.finance.usecase.ObserveSyncStatusUseCase
import app.velor.core.domain.finance.usecase.ObserveUnsentCategoriesUseCase
import app.velor.core.domain.finance.usecase.SyncNowUseCase
import app.velor.core.domain.repository.UserDataEraser
import app.velor.core.domain.finance.usecase.AdjustAccountBalanceUseCase
import app.velor.core.domain.finance.usecase.CompleteMonthlyOccurrencesUseCase
import app.velor.core.domain.finance.usecase.ConvertToSeriesUseCase
import app.velor.core.domain.finance.usecase.CreateSeriesUseCase
import app.velor.core.domain.finance.usecase.EditBalanceAdjustmentUseCase
import app.velor.core.domain.finance.usecase.DeleteSeriesOccurrenceUseCase
import app.velor.core.domain.finance.usecase.EditSeriesOccurrenceUseCase
import app.velor.core.domain.finance.usecase.StopSeriesRepeatingUseCase
import app.velor.core.domain.finance.usecase.UndoSeriesChangeUseCase
import app.velor.core.domain.finance.usecase.ApplyFinanceImportUseCase
import app.velor.core.domain.finance.usecase.ArchiveAccountUseCase
import app.velor.core.domain.finance.usecase.DeleteAccountUseCase
import app.velor.core.domain.finance.usecase.ExportFinanceDataUseCase
import app.velor.core.domain.finance.usecase.PrepareFinanceImportUseCase
import app.velor.core.domain.finance.usecase.DeleteCategoryUseCase
import app.velor.core.domain.finance.usecase.GetCategoryUsageUseCase
import app.velor.core.domain.finance.usecase.SaveCategoryUseCase
import app.velor.core.domain.finance.usecase.ObserveLedgerUseCase
import app.velor.core.domain.finance.usecase.RecordLastAccessUseCase
import app.velor.core.domain.finance.usecase.GetDefaultEntryAccountUseCase
import app.velor.core.domain.finance.usecase.SaveAccountUseCase
import app.velor.core.domain.finance.usecase.SaveTransactionUseCase
import app.velor.core.domain.finance.usecase.SettleEntryUseCase
import app.velor.core.domain.finance.usecase.SetTransactionSettledUseCase
import app.velor.core.domain.finance.usecase.UndoCreateSeriesUseCase
import app.velor.core.domain.finance.usecase.UndoSaveTransactionUseCase
import app.velor.core.domain.finance.usecase.SeedDefaultCategoriesUseCase
import dev.brewkits.kmpworkmanager.background.domain.BackgroundTaskScheduler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import org.koin.core.qualifier.named
import org.koin.core.module.dsl.factoryOf
import org.koin.core.module.dsl.singleOf
import org.koin.dsl.bind
import org.koin.dsl.module

internal expect fun platformTaskScheduler(): BackgroundTaskScheduler

internal val coreDataMobileModule = module {
    single<BackgroundScheduler> {
        KmpBackgroundScheduler(::platformTaskScheduler)
    }
    single<UserDatabaseFailureReporter> { AnalyticUserDatabaseFailureReporter(get()) }
    single { UserDatabaseProvider(get(), get(), get<UserDatabaseGateway<VelorDatabase>>(), get()) }

    single { FinanceStorageAvailability { true } }
    singleOf(::FinanceStorageImpl) bind FinanceStorage::class
    singleOf(::FinancialAccountRepositoryImpl) bind FinancialAccountRepository::class
    singleOf(::CategoryRepositoryImpl) bind CategoryRepository::class
    singleOf(::FinancialTransactionRepositoryImpl) bind FinancialTransactionRepository::class
    singleOf(::TransactionSeriesRepositoryImpl) bind TransactionSeriesRepository::class
    singleOf(::FinanceDataRepositoryImpl) bind FinanceDataRepository::class
    singleOf(::LedgerReadingRepositoryImpl) bind LedgerReadingRepository::class
    singleOf(::SyncLocalStoreImpl) bind SyncLocalStore::class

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
        ObserveLedgerUseCase(
            readings = get(),
            clock = get(),
            dispatcher = get<DispatcherProvider>().default,
            generation = get<FinanceStorage>().generation,
            principalCurrency = get<PrincipalCurrencyRepository>().observe(),
            refusedIds = get<SyncNowUseCase>().refusedIds,
            awaitFirstSync = { awaitFirstSync(it) },
        )
    }
    single { RecordLastAccessUseCase(get(), get(), get(), get<DispatcherProvider>().default) }
    singleOf(::UserDataEraserImpl) bind UserDataEraser::class
    factoryOf(::SaveAccountUseCase)
    factoryOf(::ArchiveAccountUseCase)
    factoryOf(::DeleteAccountUseCase)
    factoryOf(::AdjustAccountBalanceUseCase)
    factoryOf(::GetCategoryUsageUseCase)
    factoryOf(::SaveCategoryUseCase)
    factoryOf(::DeleteCategoryUseCase)
    factoryOf(::SaveTransactionUseCase)
    factoryOf(::UndoSaveTransactionUseCase)
    factoryOf(::SetTransactionSettledUseCase)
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
            isOnline = { network.internetIsConnected },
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
        )
    }
    single { ObserveUnsentCategoriesUseCase(store = get(), refusedIds = get<SyncNowUseCase>().refusedIds) }
    single<SyncFailureReporter> { AnalyticSyncFailureReporter(get()) }
    single { SyncBackgroundSchedule(get()) }
    single<BackgroundWorker>(named(SYNC_WORKER_KEY)) {
        val syncNow = get<SyncNowUseCase>()
        SyncBackgroundWorker(auth = get(), storage = get(), sync = { syncNow() }, reporter = get())
    }
    single {
        val syncNow = get<SyncNowUseCase>()
        SyncTriggers(
            auth = get(),
            storage = get(),
            store = get(),
            background = get(),
            sync = { syncNow() },
            reporter = get(),
            scope = CoroutineScope(SupervisorJob() + get<DispatcherProvider>().default),
        )
    }
    single<SyncTrigger> { get<SyncTriggers>() }
    single<ApplicationRunner>(named("core_data_sync")) { get<SyncTriggers>() }
}
