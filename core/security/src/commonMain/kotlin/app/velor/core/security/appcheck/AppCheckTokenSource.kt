package app.velor.core.security.appcheck

internal fun interface AppCheckTokenSource {
    suspend fun getToken(forceRefresh: Boolean): String
}
