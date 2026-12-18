package app.velor.core.auth.data.session

import app.velor.core.auth.data.remote.dto.AuthUserDto
import kotlinx.serialization.Serializable

@Serializable
internal data class StoredSession(
    val refreshToken: String? = null,
    val user: AuthUserDto? = null,
)
