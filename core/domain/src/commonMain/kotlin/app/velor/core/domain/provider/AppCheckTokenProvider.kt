package app.velor.core.domain.provider

interface AppCheckTokenProvider {

    /**
     * Returns the App Check token that attests this app instance to the BFF, renewing it when [forceRefresh] is
     * true, or null when unavailable. Implementations must honour cancellation, since the caller limits the wait.
     */
    suspend fun getToken(forceRefresh: Boolean): String?
}

object NoAppCheckTokenProvider : AppCheckTokenProvider {
    override suspend fun getToken(forceRefresh: Boolean): String? = null
}
