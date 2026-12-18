package app.velor.core.network.provider

import app.velor.core.domain.provider.AuthTokenProvider

internal class NoOpAuthTokenProvider : AuthTokenProvider {
    override suspend fun getIdToken(forceRefresh: Boolean): String? = null
}
