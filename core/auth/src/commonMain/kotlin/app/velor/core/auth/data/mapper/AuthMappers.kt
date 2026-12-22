package app.velor.core.auth.data.mapper

import app.velor.contract.account.MeResponse
import app.velor.contract.auth.AuthUserDto
import app.velor.contract.consent.ConsentStatusDto
import app.velor.contract.consent.ConsentVersionDto
import app.velor.core.domain.model.auth.Account
import app.velor.core.domain.model.auth.AuthProvider
import app.velor.core.domain.model.auth.AuthUser
import app.velor.core.domain.model.consent.ConsentStatus
import app.velor.core.domain.model.consent.ConsentVersion
import app.velor.contract.consent.ConsentDocument as ContractDocument
import app.velor.core.domain.model.consent.ConsentDocument as DomainDocument

internal fun AuthUserDto.toDomain(consent: ConsentStatusDto? = null) = AuthUser(
    userId = userId,
    email = email,
    displayName = displayName,
    emailVerified = emailVerified,
    providers = providers.map(AuthProvider::fromId),
    consent = consent?.toDomain(),
)

internal fun MeResponse.toDomain() = Account(
    userId = userId,
    email = email,
    emailVerified = emailVerified,
    providers = providers.map(AuthProvider::fromId),
    createdAt = createdAt,
    consent = consent?.toDomain(),
)

internal fun ConsentStatusDto.toDomain() = ConsentStatus(pending = pending.mapNotNull { it.toDomain() })

internal fun ConsentVersion.toDto() = ConsentVersionDto(
    document = when (document) {
        DomainDocument.TERMS -> ContractDocument.TERMS
        DomainDocument.PRIVACY -> ContractDocument.PRIVACY
    },
    version = version,
)

private fun ConsentVersionDto.toDomain(): ConsentVersion? = when (document) {
    ContractDocument.TERMS -> ConsentVersion(DomainDocument.TERMS, version)
    ContractDocument.PRIVACY -> ConsentVersion(DomainDocument.PRIVACY, version)
    ContractDocument.UNKNOWN -> null
}
