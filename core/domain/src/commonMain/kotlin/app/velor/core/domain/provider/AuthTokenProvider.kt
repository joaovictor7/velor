package app.velor.core.domain.provider

interface AuthTokenProvider {

    /**
     * Returns the ID token of the signed-in user, renewing it when [forceRefresh] is true,
     * or null when nobody is signed in. When [rejectedToken] is given and the current token is already a
     * different one, that token is returned without another renewal.
     */
    suspend fun getIdToken(forceRefresh: Boolean, rejectedToken: String? = null): String?
}
