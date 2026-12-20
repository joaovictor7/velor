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

    /** Whether the "installments settled on day 1" option fits this kind (accounts a card is paid from). */
    val allowsInstallmentSettlement get() = this == CHECKING || this == INTERNATIONAL || this == OTHER

    companion object {
        fun fromKey(key: String?): AccountKind = entries.firstOrNull { it.name == key } ?: OTHER
    }
}
