package app.velor.core.auth.data.session

import app.velor.contract.auth.AuthUserDto
import app.velor.contract.consent.ConsentStatusDto
import kotlinx.serialization.Serializable

@Serializable
internal data class StoredSession(
    val refreshToken: String? = null,
    val user: AuthUserDto? = null,
    val consent: ConsentStatusDto? = null,
) {
    override fun toString() =
        "StoredSession(refreshToken=${if (refreshToken == null) "null" else REDACTED}, user=$user, consent=$consent)"
}

private const val REDACTED = "***"
