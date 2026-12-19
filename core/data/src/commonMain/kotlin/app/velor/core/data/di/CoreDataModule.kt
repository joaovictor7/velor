package app.velor.core.data.di

import app.velor.core.common.provider.DispatcherProvider
import app.velor.core.common.provider.FirebaseAvailability
import app.velor.core.data.datasource.PreferenceDataSource
import app.velor.core.data.datasource.PreferenceDataSourceImpl
import app.velor.core.data.datasource.RemoteConfigDataSource
import app.velor.core.data.datasource.StatusBarsThemeDataSource
import app.velor.core.data.datastore.APP_PREFERENCES_QUALIFIER
import app.velor.core.data.provider.DispatcherProviderImpl
import app.velor.core.data.provider.EnvironmentInstanceProvider
import app.velor.core.data.provider.EnvironmentInstanceProviderImpl
import app.velor.core.data.provider.FinanceClockImpl
import app.velor.core.data.provider.IdGeneratorImpl
import app.velor.core.data.repository.AppPreferencesRepositoryImpl
import app.velor.core.data.repository.BffEndpointRepositoryImpl
import app.velor.core.data.repository.LastAccessSnapshotRepositoryImpl
import app.velor.core.data.repository.NoOpRemoteConfigRepository
import app.velor.core.data.repository.RemoteConfigRepositoryImpl
import app.velor.core.data.repository.SystemBarsThemeRepositoryImpl
import app.velor.core.domain.finance.provider.FinanceClock
import app.velor.core.domain.finance.provider.IdGenerator
import app.velor.core.domain.repository.AppPreferencesRepository
import app.velor.core.domain.repository.BffEndpointRepository
import app.velor.core.domain.repository.LastAccessSnapshotRepository
import app.velor.core.domain.repository.RemoteConfigRepository
import app.velor.core.domain.repository.SystemBarsThemeRepository
import dev.gitlive.firebase.Firebase
import dev.gitlive.firebase.remoteconfig.remoteConfig
import org.koin.core.module.Module
import app.velor.core.data.repository.UnavailableInstitutionRepository
import app.velor.core.domain.finance.repository.InstitutionRepository
import org.koin.core.module.dsl.singleOf
import org.koin.core.qualifier.named
import org.koin.dsl.bind
import org.koin.dsl.module

internal expect val coreDataPlatformModule: Module

private val coreDataCommonModule = module {
    singleOf(::DispatcherProviderImpl) bind DispatcherProvider::class
    singleOf(::EnvironmentInstanceProviderImpl) bind EnvironmentInstanceProvider::class
    singleOf(::IdGeneratorImpl) bind IdGenerator::class
    singleOf(::FinanceClockImpl) bind FinanceClock::class

    single<PreferenceDataSource> { PreferenceDataSourceImpl(get(named(APP_PREFERENCES_QUALIFIER))) }
    singleOf(::StatusBarsThemeDataSource)

    singleOf(::SystemBarsThemeRepositoryImpl) bind SystemBarsThemeRepository::class
    singleOf(::AppPreferencesRepositoryImpl) bind AppPreferencesRepository::class
    singleOf(::BffEndpointRepositoryImpl) bind BffEndpointRepository::class
    singleOf(::LastAccessSnapshotRepositoryImpl) bind LastAccessSnapshotRepository::class
    singleOf(::UnavailableInstitutionRepository) bind InstitutionRepository::class
    single<RemoteConfigRepository> {
        if (get<FirebaseAvailability>().isAvailable) {
            RemoteConfigRepositoryImpl(RemoteConfigDataSource(Firebase.remoteConfig, get()))
        } else {
            NoOpRemoteConfigRepository()
        }
    }
}

val coreDataModule = module {
    includes(coreDataCommonModule, coreDataPlatformModule)
}
