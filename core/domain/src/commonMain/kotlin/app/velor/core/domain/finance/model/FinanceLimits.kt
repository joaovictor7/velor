package app.velor.core.domain.finance.model

object FinanceLimits {
    const val DEFAULT_CURRENCY = "BRL"
    const val NAME_MAX_LENGTH = 40
    const val SIGLA_LENGTH = 2
    const val MAX_TAGS_PER_ITEM = 20
    const val ICON_KEY_MAX_LENGTH = 40
    const val DESCRIPTION_MAX_LENGTH = 120
    const val MAX_AMOUNT_CENTS = 99_999_999_999L
    const val INSTALLMENTS_MIN = 2
    const val INSTALLMENTS_MAX = 99
    const val OCCURRENCE_HORIZON_MONTHS = 12
    const val MONTHLY_START_MAX_MONTHS_BACK = 60
    const val MAX_DAY_OF_MONTH = 31
}
