package app.velor.core.auth.data.session

import app.velor.contract.auth.AuthUserDto
import kotlinx.serialization.Serializable

@Serializable
internal data class StoredSession(
    val refreshToken: String? = null,
    val user: AuthUserDto? = null,
)
