package app.velor.core.auth.data.mapper

import app.velor.contract.account.MeResponse
import app.velor.core.auth.data.remote.dto.AuthUserDto
import app.velor.core.domain.model.auth.Account
import app.velor.core.domain.model.auth.AuthProvider
import app.velor.core.domain.model.auth.AuthUser

internal fun AuthUserDto.toDomain() = AuthUser(
    userId = userId,
    email = email,
    displayName = displayName,
    emailVerified = emailVerified,
    providers = providers.map(AuthProvider::fromId),
)

internal fun MeResponse.toDomain() = Account(
    userId = userId,
    email = email,
    emailVerified = emailVerified,
    providers = providers.map(AuthProvider::fromId),
    createdAt = createdAt,
)
