package app.velor.core.data.di

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import app.velor.core.common.application.ApplicationRunner
import app.velor.core.common.provider.FirebaseAvailability
import app.velor.core.common.provider.NetworkProvider
import app.velor.core.data.alert.UnsupportedAlertRepository
import app.velor.core.data.alert.UnsupportedAlertScheduler
import app.velor.core.data.background.BackgroundScheduler
import app.velor.core.data.background.UnsupportedBackgroundScheduler
import app.velor.core.data.datastore.APP_PREFERENCES_QUALIFIER
import app.velor.core.data.datastore.createAppPreferencesDataStore
import app.velor.core.data.firebase.FirebaseAvailabilityImpl
import app.velor.core.data.memory.MemoryCategoryRepository
import app.velor.core.data.memory.MemoryFinanceDataRepository
import app.velor.core.data.memory.MemoryFinanceStorage
import app.velor.core.data.memory.MemoryFinancialAccountRepository
import app.velor.core.data.memory.MemoryFinancialTransactionRepository
import app.velor.core.data.memory.MemoryLedgerReadingRepository
import app.velor.core.data.memory.MemorySyncLocalStore
import app.velor.core.data.memory.MemoryTagRepository
import app.velor.core.data.memory.MemoryTransactionSeriesRepository
import app.velor.core.data.provider.NetworkProviderImpl
import app.velor.core.data.repository.WebUserDataEraser
import app.velor.core.data.sync.BrowserSyncApplicationRunner
import app.velor.core.domain.finance.provider.AlertScheduler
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
import app.velor.core.domain.repository.UserDataEraser
import org.koin.core.module.Module
import org.koin.core.module.dsl.singleOf
import org.koin.core.qualifier.named
import org.koin.dsl.bind
import org.koin.dsl.module
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

internal actual val platformSyncDebounce: Duration = 2.seconds

internal actual val coreDataPlatformModule: Module = module {
    includes(coreDataFinanceModule)

    singleOf(::MemoryFinanceStorage) bind FinanceStorage::class
    singleOf(::MemoryFinancialAccountRepository) bind FinancialAccountRepository::class
    singleOf(::MemoryCategoryRepository) bind CategoryRepository::class
    singleOf(::MemoryTagRepository) bind TagRepository::class
    singleOf(::MemoryFinancialTransactionRepository) bind FinancialTransactionRepository::class
    singleOf(::MemoryTransactionSeriesRepository) bind TransactionSeriesRepository::class
    singleOf(::MemoryFinanceDataRepository) bind FinanceDataRepository::class
    singleOf(::MemoryLedgerReadingRepository) bind LedgerReadingRepository::class
    singleOf(::MemorySyncLocalStore) bind SyncLocalStore::class
    singleOf(::UnsupportedAlertRepository) bind AlertRepository::class
    singleOf(::UnsupportedAlertScheduler) bind AlertScheduler::class
    singleOf(::WebUserDataEraser) bind UserDataEraser::class
    singleOf(::NetworkProviderImpl) bind NetworkProvider::class
    singleOf(::FirebaseAvailabilityImpl) bind FirebaseAvailability::class

    single<DataStore<Preferences>>(named(APP_PREFERENCES_QUALIFIER)) {
        createAppPreferencesDataStore()
    }

    singleOf(::UnsupportedBackgroundScheduler) bind BackgroundScheduler::class
    single<ApplicationRunner>(named("core_data_browser_sync")) {
        BrowserSyncApplicationRunner(get(), get(), get(), get())
    }
}
