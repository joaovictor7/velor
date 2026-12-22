package app.velor.core.network.di

import app.velor.core.domain.repository.BffHealthRepository
import app.velor.core.domain.session.SessionEvents
import app.velor.core.network.BffHealthRepositoryImpl
import app.velor.core.network.BffClient
import app.velor.core.network.BffPublicClient
import app.velor.core.network.HttpClientBuilder
import app.velor.core.network.util.ApiCallUtils
import app.velor.core.network.util.ApiHandlerUtils
import org.koin.core.module.dsl.singleOf
import org.koin.dsl.bind
import org.koin.dsl.module

/**
 * Requires in the same Koin graph an `AuthTokenProvider`, which `coreAuthModule` provides, and an
 * `AppCheckTokenProvider`, which `coreSecurityModule` provides.
 */
val coreNetworkModule = module {
    singleOf(::HttpClientBuilder)
    singleOf(::ApiCallUtils)
    singleOf(::ApiHandlerUtils)
    singleOf(::SessionEvents)
    singleOf(::BffClient)
    singleOf(::BffPublicClient)
    singleOf(::BffHealthRepositoryImpl) bind BffHealthRepository::class
}
