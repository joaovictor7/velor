package app.velor.core.domain.finance.model

enum class AccountKind {
    CHECKING,
    SAVINGS,
    CASH,
    BENEFIT,
    INVESTMENT,
    CRYPTO,
    INTERNATIONAL,
    OTHER,
    ;

    companion object {
        fun fromKey(key: String?): AccountKind = entries.firstOrNull { it.name == key } ?: OTHER
    }
}
