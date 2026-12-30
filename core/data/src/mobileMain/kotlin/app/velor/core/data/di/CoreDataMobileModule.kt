package app.velor.core.data.di

import app.velor.core.common.application.ApplicationRunner
import app.velor.core.common.provider.DispatcherProvider
import app.velor.core.data.alert.AlertTriggers
import app.velor.core.data.background.BackgroundScheduler
import app.velor.core.data.background.BackgroundWorker
import app.velor.core.data.background.KmpBackgroundScheduler
import app.velor.core.data.database.AnalyticUserDatabaseFailureReporter
import app.velor.core.data.database.FinanceStorageImpl
import app.velor.core.data.database.UserDataEraserImpl
import app.velor.core.data.database.UserDatabaseFailureReporter
import app.velor.core.data.database.UserDatabaseGateway
import app.velor.core.data.database.UserDatabaseProvider
import app.velor.core.data.repository.AlertRepositoryImpl
import app.velor.core.data.repository.CategoryRepositoryImpl
import app.velor.core.data.repository.FinanceDataRepositoryImpl
import app.velor.core.data.repository.FinancialAccountRepositoryImpl
import app.velor.core.data.repository.FinancialTransactionRepositoryImpl
import app.velor.core.data.repository.LedgerReadingRepositoryImpl
import app.velor.core.data.repository.SyncLocalStoreImpl
import app.velor.core.data.repository.TagRepositoryImpl
import app.velor.core.data.repository.TransactionSeriesRepositoryImpl
import app.velor.core.data.sync.SYNC_WORKER_KEY
import app.velor.core.data.sync.SyncBackgroundWorker
import app.velor.core.data.sync.SyncTriggers
import app.velor.core.database.VelorDatabase
import app.velor.core.domain.finance.repository.AlertRepository
import app.velor.core.domain.finance.repository.CategoryRepository
import app.velor.core.domain.finance.repository.FinanceDataRepository
import app.velor.core.domain.finance.repository.FinanceStorage
import app.velor.core.domain.finance.repository.FinancialAccountRepository
import app.velor.core.domain.finance.repository.FinancialTransactionRepository
import app.velor.core.domain.finance.repository.LedgerReadingRepository
import app.velor.core.domain.finance.repository.SyncLocalStore
import app.velor.core.domain.finance.repository.TagRepository
import app.velor.core.domain.finance.repository.TransactionSeriesRepository
import app.velor.core.domain.finance.usecase.ReplanAlertsUseCase
import app.velor.core.domain.finance.usecase.SyncNowUseCase
import app.velor.core.domain.repository.UserDataEraser
import dev.brewkits.kmpworkmanager.background.domain.BackgroundTaskScheduler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import org.koin.core.module.dsl.singleOf
import org.koin.core.qualifier.named
import org.koin.dsl.bind
import org.koin.dsl.module
import kotlin.time.Duration

internal expect fun platformTaskScheduler(): BackgroundTaskScheduler

internal actual val platformSyncDebounce: Duration = SyncTriggers.DEBOUNCE

internal val coreDataMobileModule = module {
    includes(coreDataFinanceModule)

    single<BackgroundScheduler> {
        KmpBackgroundScheduler(::platformTaskScheduler)
    }
    single<UserDatabaseFailureReporter> { AnalyticUserDatabaseFailureReporter(get()) }
    single { UserDatabaseProvider(get(), get(), get<UserDatabaseGateway<VelorDatabase>>(), get()) }

    singleOf(::FinanceStorageImpl) bind FinanceStorage::class
    singleOf(::FinancialAccountRepositoryImpl) bind FinancialAccountRepository::class
    singleOf(::CategoryRepositoryImpl) bind CategoryRepository::class
    singleOf(::TagRepositoryImpl) bind TagRepository::class
    singleOf(::FinancialTransactionRepositoryImpl) bind FinancialTransactionRepository::class
    singleOf(::TransactionSeriesRepositoryImpl) bind TransactionSeriesRepository::class
    singleOf(::FinanceDataRepositoryImpl) bind FinanceDataRepository::class
    singleOf(::LedgerReadingRepositoryImpl) bind LedgerReadingRepository::class
    singleOf(::SyncLocalStoreImpl) bind SyncLocalStore::class

    singleOf(::AlertRepositoryImpl) bind AlertRepository::class
    single<ApplicationRunner>(named("core_data_alerts")) {
        AlertTriggers(
            auth = get(),
            storage = get(),
            observeLedger = get(),
            categories = get(),
            preferences = get(),
            appPreferences = get(),
            scheduler = get(),
            replan = get(),
            scope = CoroutineScope(SupervisorJob() + get<DispatcherProvider>().default),
        )
    }

    singleOf(::UserDataEraserImpl) bind UserDataEraser::class
    single<BackgroundWorker>(named(SYNC_WORKER_KEY)) {
        val syncNow = get<SyncNowUseCase>()
        val replanAlerts = get<ReplanAlertsUseCase>()
        SyncBackgroundWorker(
            auth = get(),
            storage = get(),
            sync = { syncNow() },
            reporter = get(),
            afterSync = { replanAlerts() },
        )
    }
}
