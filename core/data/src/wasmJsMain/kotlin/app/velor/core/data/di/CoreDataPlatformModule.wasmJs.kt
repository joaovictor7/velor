package app.velor.core.data.di

import app.velor.core.data.repository.WebUserDataEraser
import app.velor.core.domain.finance.sync.NoSyncTrigger
import app.velor.core.domain.finance.sync.SyncTrigger
import app.velor.core.domain.repository.UserDataEraser
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import app.velor.core.common.provider.FirebaseAvailability
import app.velor.core.common.provider.NetworkProvider
import app.velor.core.data.background.BackgroundScheduler
import app.velor.core.data.background.UnsupportedBackgroundScheduler
import app.velor.core.data.datastore.APP_PREFERENCES_QUALIFIER
import app.velor.core.data.datastore.createAppPreferencesDataStore
import app.velor.core.data.firebase.FirebaseAvailabilityImpl
import app.velor.core.data.provider.NetworkProviderImpl
import app.velor.core.domain.provider.AppCheckTokenProvider
import app.velor.core.domain.provider.NoAppCheckTokenProvider
import app.velor.core.domain.finance.repository.FinanceStorageAvailability
import org.koin.core.module.Module
import org.koin.core.module.dsl.singleOf
import org.koin.core.qualifier.named
import org.koin.dsl.bind
import org.koin.dsl.module

internal actual val coreDataPlatformModule: Module = module {
    single { FinanceStorageAvailability { false } }
    singleOf(::WebUserDataEraser) bind UserDataEraser::class
    singleOf(::NetworkProviderImpl) bind NetworkProvider::class
    single<AppCheckTokenProvider> { NoAppCheckTokenProvider }
    singleOf(::FirebaseAvailabilityImpl) bind FirebaseAvailability::class

    single<DataStore<Preferences>>(named(APP_PREFERENCES_QUALIFIER)) {
        createAppPreferencesDataStore()
    }

    singleOf(::UnsupportedBackgroundScheduler) bind BackgroundScheduler::class
    single<SyncTrigger> { NoSyncTrigger }
}
