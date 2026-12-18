package app.velor.core.domain.provider

interface AuthTokenProvider {

    /**
     * Returns the ID token of the signed-in user, renewing it when [forceRefresh] is true,
     * or null when nobody is signed in.
     */
    suspend fun getIdToken(forceRefresh: Boolean): String?
}
