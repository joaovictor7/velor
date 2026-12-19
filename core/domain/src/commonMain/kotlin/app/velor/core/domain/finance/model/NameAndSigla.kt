package app.velor.core.domain.finance.model

internal fun String.normalizedSigla() = trim().uppercase()

internal fun nameAndSiglaError(name: String, sigla: String): FinanceError? = when {
    name.isEmpty() || name.length > FinanceLimits.NAME_MAX_LENGTH -> FinanceError.InvalidName
    sigla.length != FinanceLimits.SIGLA_LENGTH -> FinanceError.InvalidSigla
    else -> null
}
