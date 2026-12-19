package app.velor.core.data.di

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import app.velor.core.common.application.ApplicationRunner
import app.velor.core.common.provider.FirebaseAvailability
import app.velor.core.common.provider.NetworkProvider
import app.velor.core.data.background.BackgroundApplicationRunner
import app.velor.core.data.background.BackgroundScheduler
import app.velor.core.data.background.KmpBackgroundScheduler
import app.velor.core.data.database.AndroidUserDatabaseGateway
import app.velor.core.data.database.DatabaseKeyResolver
import app.velor.core.data.database.SharedPreferencesKeyBlobStore
import app.velor.core.data.database.UserDatabaseGateway
import app.velor.core.data.datastore.APP_PREFERENCES_QUALIFIER
import app.velor.core.data.datastore.createAppPreferencesDataStore
import app.velor.core.data.firebase.FirebaseAvailabilityImpl
import app.velor.core.data.provider.NetworkProviderImpl
import app.velor.core.database.VelorDatabase
import app.velor.core.security.di.DATABASE_CIPHER_QUALIFIER
import dev.brewkits.kmpworkmanager.KmpWorkManager
import org.koin.core.module.Module
import org.koin.core.module.dsl.singleOf
import org.koin.core.qualifier.named
import org.koin.dsl.bind
import org.koin.dsl.module

internal actual val coreDataPlatformModule: Module = module {
    includes(coreDataMobileModule)
    single<UserDatabaseGateway<VelorDatabase>> {
        val context = get<Context>()
        val keys = DatabaseKeyResolver(SharedPreferencesKeyBlobStore(context), get(named(DATABASE_CIPHER_QUALIFIER)))
        AndroidUserDatabaseGateway(context, keys, get())
    }

    singleOf(::NetworkProviderImpl) bind NetworkProvider::class
    singleOf(::FirebaseAvailabilityImpl) bind FirebaseAvailability::class

    single<DataStore<Preferences>>(named(APP_PREFERENCES_QUALIFIER)) {
        createAppPreferencesDataStore(get<Context>())
    }

    single<BackgroundScheduler> {
        KmpBackgroundScheduler { KmpWorkManager.getInstance().backgroundTaskScheduler }
    }
    single<ApplicationRunner>(named("core_data_background")) { BackgroundApplicationRunner(get()) }
}
