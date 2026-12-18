package app.velor.core.auth.data.repository

import app.velor.contract.ApiRoutes
import app.velor.contract.account.MeResponse
import app.velor.core.auth.data.mapper.mapAuthErrors
import app.velor.core.auth.data.mapper.toDomain
import app.velor.core.domain.model.auth.Account
import app.velor.core.domain.repository.AccountRepository
import app.velor.core.network.BffClient
import app.velor.core.network.util.ApiCallUtils
import app.velor.core.network.util.ApiHandlerUtils
import io.ktor.client.call.body
import io.ktor.client.request.get

internal class AccountRepositoryImpl(
    private val client: BffClient,
    private val apiCallUtils: ApiCallUtils,
    private val apiHandlerUtils: ApiHandlerUtils,
) : AccountRepository {

    override suspend fun syncAccount(): Account = mapAuthErrors {
        apiHandlerUtils.errorHandler {
            apiCallUtils.executeApiCall { client.http.get(ApiRoutes.ME).body<MeResponse>() }
        }.toDomain()
    }
}
