package app.velor.core.auth.data.remote.dto

import kotlinx.serialization.Serializable

@Serializable
internal data class SignUpRequest(val displayName: String, val email: String, val password: String)

@Serializable
internal data class SignInRequest(val email: String, val password: String)

@Serializable
internal data class RefreshRequest(val refreshToken: String)

@Serializable
internal data class PasswordResetRequest(val email: String)

@Serializable
internal data class AuthUserDto(
    val userId: String,
    val email: String? = null,
    val displayName: String? = null,
    val emailVerified: Boolean,
    val providers: List<String> = emptyList(),
)

@Serializable
internal data class AuthSessionResponse(
    val idToken: String,
    val expiresIn: Long,
    val refreshToken: String? = null,
    val user: AuthUserDto,
)
