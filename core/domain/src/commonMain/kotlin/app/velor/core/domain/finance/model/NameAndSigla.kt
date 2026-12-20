package app.velor.core.domain.finance.model

internal fun String.normalizedSigla() = trim().uppercase()

internal fun nameAndSiglaError(name: String, sigla: String): FinanceError? = when {
    name.isEmpty() || name.length > FinanceLimits.NAME_MAX_LENGTH -> FinanceError.InvalidName
    sigla.length != FinanceLimits.SIGLA_LENGTH -> FinanceError.InvalidSigla
    else -> null
}

internal fun String.isValidIconKey() =
    length <= FinanceLimits.ICON_KEY_MAX_LENGTH && all { it in 'a'..'z' || it in '0'..'9' || it == '_' || it == '-' }
