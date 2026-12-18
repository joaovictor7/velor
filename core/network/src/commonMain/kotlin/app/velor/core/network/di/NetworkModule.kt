package app.velor.core.network.di

import app.velor.core.network.HttpClientBuilder
import app.velor.core.network.util.ApiCallUtils
import app.velor.core.network.util.ApiHandlerUtils
import org.koin.core.module.dsl.singleOf
import org.koin.dsl.module

val coreNetworkModule = module {
    singleOf(::HttpClientBuilder)
    singleOf(::ApiCallUtils)
    singleOf(::ApiHandlerUtils)
}
