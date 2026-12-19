package app.velor.core.data.di

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import app.velor.core.common.application.ApplicationRunner
import app.velor.core.common.provider.FirebaseAvailability
import app.velor.core.common.provider.NetworkProvider
import app.velor.core.data.background.BackgroundApplicationRunner
import app.velor.core.data.background.BackgroundScheduler
import app.velor.core.data.background.KmpBackgroundScheduler
import app.velor.core.data.database.IosUserDatabaseGateway
import app.velor.core.data.database.UserDatabaseGateway
import app.velor.core.data.datastore.APP_PREFERENCES_QUALIFIER
import app.velor.core.data.datastore.createAppPreferencesDataStore
import app.velor.core.data.firebase.FirebaseAvailabilityImpl
import app.velor.core.data.provider.NetworkProviderImpl
import app.velor.core.database.VelorDatabase
import dev.brewkits.kmpworkmanager.KmpWorkManager
import org.koin.core.module.Module
import org.koin.core.module.dsl.singleOf
import org.koin.core.qualifier.named
import org.koin.dsl.bind
import org.koin.dsl.module

internal actual val coreDataPlatformModule: Module = module {
    includes(coreDataMobileModule)
    single<UserDatabaseGateway<VelorDatabase>> { IosUserDatabaseGateway(get()) }

    singleOf(::NetworkProviderImpl) bind NetworkProvider::class
    single<FirebaseAvailability>(createdAtStart = true) { FirebaseAvailabilityImpl() }

    single<DataStore<Preferences>>(named(APP_PREFERENCES_QUALIFIER)) {
        createAppPreferencesDataStore()
    }

    single<BackgroundScheduler> {
        KmpBackgroundScheduler { KmpWorkManager.getInstance().backgroundTaskScheduler }
    }
    single<ApplicationRunner>(named("core_data_background")) { BackgroundApplicationRunner() }
}
