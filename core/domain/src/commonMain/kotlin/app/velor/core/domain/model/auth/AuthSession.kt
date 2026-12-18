package app.velor.core.domain.model.auth

data class AuthSession(
    val idToken: String,
    val expiresAtMillis: Long,
) {
    fun isExpiring(nowMillis: Long, marginMillis: Long) = nowMillis >= expiresAtMillis - marginMillis

    override fun toString() = "AuthSession(idToken=***, expiresAtMillis=$expiresAtMillis)"
}
