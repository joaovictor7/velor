package app.velor.core.designsystem.util

import app.velor.core.domain.finance.model.AmountInput

private const val NO_BREAK_SPACE = "\u00A0"
private const val MINUS_SIGN = "\u2212"
private const val GROUP_SIZE = 3
private const val CENTS_PER_UNIT = 100

const val HIDDEN_AMOUNT = "••••"
const val DEFAULT_CURRENCY_CODE = "BRL"

private val currencySymbols = mapOf(
    "BRL" to "R$",
    "USD" to "US$",
    "EUR" to "€",
    "GBP" to "£",
    "CAD" to "C$",
    "AUD" to "A$",
    "CHF" to "CHF",
    "ARS" to "AR$",
)

val SUPPORTED_CURRENCY_CODES: List<String> = currencySymbols.keys.toList()

/** The symbol shown for the ISO 4217 [code]; a code without a known symbol is shown as itself, in upper case. */
fun currencySymbol(code: String): String = code.uppercase().let { currencySymbols[it] ?: it }

/**
 * Formats [cents] in the currency [currencyCode] ("R$ 1.634,25"; the space after the symbol never breaks the line).
 * Negative values get a leading U+2212 minus; positive values get a "+" only when [showPlus] is true.
 */
fun formatMoney(cents: Long, currencyCode: String = DEFAULT_CURRENCY_CODE, showPlus: Boolean = false): String {
    val sign = when {
        cents < 0 -> MINUS_SIGN
        cents > 0 && showPlus -> "+"
        else -> ""
    }
    val absolute = if (cents < 0) -cents else cents
    val units = (absolute / CENTS_PER_UNIT).toString().reversed().chunked(GROUP_SIZE).joinToString(".").reversed()
    val fraction = (absolute % CENTS_PER_UNIT).toString().padStart(2, '0')
    return "$sign${currencySymbol(currencyCode)}$NO_BREAK_SPACE$units,$fraction"
}

/** [formatMoney] in Brazilian reais. */
fun formatBrl(cents: Long, showPlus: Boolean = false): String = formatMoney(cents, DEFAULT_CURRENCY_CODE, showPlus)

fun formatAmountInput(amount: AmountInput, currencyCode: String = DEFAULT_CURRENCY_CODE): String {
    if (amount.negative && amount.magnitudeCents == 0L) return "$MINUS_SIGN${formatMoney(0L, currencyCode)}"
    return formatMoney(amount.cents, currencyCode)
}
