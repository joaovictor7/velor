package app.velor.core.data.di

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import app.velor.core.common.application.ApplicationRunner
import app.velor.core.common.provider.FirebaseAvailability
import app.velor.core.common.provider.NetworkProvider
import app.velor.core.data.alert.AlertNotificationApplicationRunner
import app.velor.core.data.alert.GuardedAlertScheduler
import app.velor.core.data.alert.IosSystemAlerts
import app.velor.core.data.background.BackgroundApplicationRunner
import app.velor.core.data.database.IosUserDatabaseGateway
import app.velor.core.data.database.UserDatabaseGateway
import app.velor.core.data.datastore.APP_PREFERENCES_QUALIFIER
import app.velor.core.data.datastore.createAppPreferencesDataStore
import app.velor.core.data.firebase.FirebaseAvailabilityImpl
import app.velor.core.data.provider.NetworkProviderImpl
import app.velor.core.database.VelorDatabase
import app.velor.core.domain.finance.provider.AlertScheduler
import dev.brewkits.kmpworkmanager.KmpWorkManager
import dev.brewkits.kmpworkmanager.background.domain.BackgroundTaskScheduler
import org.koin.core.module.Module
import org.koin.core.module.dsl.singleOf
import org.koin.core.qualifier.named
import org.koin.dsl.bind
import org.koin.dsl.module

internal actual val coreDataPlatformModule: Module = module {
    includes(coreDataMobileModule)
    single<UserDatabaseGateway<VelorDatabase>> { IosUserDatabaseGateway(get()) }

    singleOf(::NetworkProviderImpl) bind NetworkProvider::class
    single<FirebaseAvailability>(createdAtStart = true) { FirebaseAvailabilityImpl(get()) }

    single<DataStore<Preferences>>(named(APP_PREFERENCES_QUALIFIER)) {
        createAppPreferencesDataStore()
    }

    single<ApplicationRunner>(named("core_data_background")) { BackgroundApplicationRunner() }
    single<AlertScheduler> { GuardedAlertScheduler(get(), get(), IosSystemAlerts()) }
    single<ApplicationRunner>(named("core_data_notifications")) { AlertNotificationApplicationRunner(get()) }
}

internal actual fun platformTaskScheduler(): BackgroundTaskScheduler =
    KmpWorkManager.getInstance().backgroundTaskScheduler
