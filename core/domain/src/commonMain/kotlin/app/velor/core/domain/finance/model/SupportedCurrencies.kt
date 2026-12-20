package app.velor.core.domain.finance.model

/** The ISO 4217 codes an account can be created in, all with two decimal places. */
object SupportedCurrencies {
    val codes: List<String> = listOf("BRL", "USD", "EUR", "GBP", "CAD", "AUD", "CHF", "ARS")

    fun isSupported(code: String): Boolean = code in codes
}
