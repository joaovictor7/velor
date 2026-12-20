package app.velor.core.domain.finance.model

/** The ISO 4217 codes an account can be created in, all with two decimal places, and the symbol shown for each. */
object SupportedCurrencies {
    val symbols: Map<String, String> = linkedMapOf(
        "BRL" to "R$",
        "USD" to "US$",
        "EUR" to "€",
        "GBP" to "£",
        "CAD" to "C$",
        "AUD" to "A$",
        "CHF" to "CHF",
        "ARS" to "AR$",
    )

    val codes: List<String> = symbols.keys.toList()

    fun isSupported(code: String): Boolean = code in codes
}
