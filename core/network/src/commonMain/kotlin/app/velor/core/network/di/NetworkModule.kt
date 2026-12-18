package app.velor.core.network.di

import app.velor.core.domain.provider.AuthTokenProvider
import app.velor.core.domain.session.SessionEvents
import app.velor.core.network.BffClient
import app.velor.core.network.HttpClientBuilder
import app.velor.core.network.provider.NoOpAuthTokenProvider
import app.velor.core.network.usecase.CheckBffHealthUseCase
import app.velor.core.network.util.ApiCallUtils
import app.velor.core.network.util.ApiHandlerUtils
import org.koin.core.module.dsl.singleOf
import org.koin.dsl.bind
import org.koin.dsl.module

val coreNetworkModule = module {
    singleOf(::HttpClientBuilder)
    singleOf(::ApiCallUtils)
    singleOf(::ApiHandlerUtils)
    singleOf(::SessionEvents)
    singleOf(::NoOpAuthTokenProvider) bind AuthTokenProvider::class
    singleOf(::BffClient)
    singleOf(::CheckBffHealthUseCase)
}
