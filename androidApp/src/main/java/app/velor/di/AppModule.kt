package app.velor.di

import app.velor.core.domain.provider.BuildConfigProvider
import app.velor.data.provider.BuildConfigProviderImpl
import org.koin.core.module.dsl.singleOf
import org.koin.dsl.bind
import org.koin.dsl.module

internal val appModule = module {
    includes(appCheckModule)
    singleOf(::BuildConfigProviderImpl) bind BuildConfigProvider::class
}
