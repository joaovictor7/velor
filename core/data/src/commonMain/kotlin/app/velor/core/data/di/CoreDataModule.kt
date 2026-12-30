package app.velor.core.data.di

import app.velor.core.common.provider.DispatcherProvider
import app.velor.core.data.datasource.PreferenceDataSource
import app.velor.core.data.datasource.PreferenceDataSourceImpl
import app.velor.core.data.datasource.StatusBarsThemeDataSource
import app.velor.core.data.datastore.APP_PREFERENCES_QUALIFIER
import app.velor.core.data.provider.DispatcherProviderImpl
import app.velor.core.data.provider.FinanceClockImpl
import app.velor.core.data.provider.IdGeneratorImpl
import app.velor.core.data.provider.LegalDocumentsProviderImpl
import app.velor.core.data.repository.AlertPreferencesRepositoryImpl
import app.velor.core.data.repository.AppPreferencesRepositoryImpl
import app.velor.core.data.repository.BffEndpointRepositoryImpl
import app.velor.core.data.repository.InstitutionRepositoryImpl
import app.velor.core.data.repository.PrincipalCurrencyRepositoryImpl
import app.velor.core.data.repository.SystemBarsThemeRepositoryImpl
import app.velor.core.domain.finance.provider.FinanceClock
import app.velor.core.domain.finance.provider.IdGenerator
import app.velor.core.domain.finance.repository.AlertPreferencesRepository
import app.velor.core.domain.finance.repository.FinanceStorage
import app.velor.core.domain.finance.repository.InstitutionRepository
import app.velor.core.domain.finance.repository.PrincipalCurrencyRepository
import app.velor.core.domain.finance.sync.PrincipalCurrencySync
import app.velor.core.domain.provider.LegalDocumentsProvider
import app.velor.core.domain.repository.AppPreferencesRepository
import app.velor.core.domain.repository.BffEndpointRepository
import app.velor.core.domain.repository.SystemBarsThemeRepository
import org.koin.core.module.Module
import org.koin.core.module.dsl.singleOf
import org.koin.core.qualifier.named
import org.koin.dsl.bind
import org.koin.dsl.binds
import org.koin.dsl.module

internal expect val coreDataPlatformModule: Module

private val coreDataCommonModule = module {
    singleOf(::DispatcherProviderImpl) bind DispatcherProvider::class
    singleOf(::IdGeneratorImpl) bind IdGenerator::class
    singleOf(::FinanceClockImpl) bind FinanceClock::class
    singleOf(::LegalDocumentsProviderImpl) bind LegalDocumentsProvider::class

    single<PreferenceDataSource> { PreferenceDataSourceImpl(get(named(APP_PREFERENCES_QUALIFIER))) }
    singleOf(::StatusBarsThemeDataSource)

    singleOf(::SystemBarsThemeRepositoryImpl) bind SystemBarsThemeRepository::class
    singleOf(::AppPreferencesRepositoryImpl) bind AppPreferencesRepository::class
    singleOf(::AlertPreferencesRepositoryImpl) bind AlertPreferencesRepository::class
    singleOf(::BffEndpointRepositoryImpl) bind BffEndpointRepository::class
    singleOf(::PrincipalCurrencyRepositoryImpl) binds arrayOf(
        PrincipalCurrencyRepository::class,
        PrincipalCurrencySync::class,
    )
    single<InstitutionRepository> {
        InstitutionRepositoryImpl(
            client = get(),
            apiCallUtils = get(),
            apiHandlerUtils = get(),
            preferences = get(),
            auth = get(),
            dispatchers = get(),
            keepsDataOnDevice = get<FinanceStorage>().keepsDataOnDevice,
        )
    }
}

val coreDataModule = module {
    includes(coreDataCommonModule, coreDataPlatformModule)
}
