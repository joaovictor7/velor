package app.velor.core.designsystem.util

import app.velor.core.domain.finance.model.AmountInput

private const val NO_BREAK_SPACE = "\u00A0"
private const val MINUS_SIGN = "\u2212"
private const val GROUP_SIZE = 3
private const val CENTS_PER_UNIT = 100

const val HIDDEN_AMOUNT = "••••"

/**
 * Formats [cents] as Brazilian reais ("R$ 1.634,25", the space after "R$" never breaks the line). Negative values
 * get a leading U+2212 minus;
 * positive values get a "+" only when [showPlus] is true.
 */
fun formatBrl(cents: Long, showPlus: Boolean = false): String {
    val sign = when {
        cents < 0 -> MINUS_SIGN
        cents > 0 && showPlus -> "+"
        else -> ""
    }
    val absolute = if (cents < 0) -cents else cents
    val units = (absolute / CENTS_PER_UNIT).toString().reversed().chunked(GROUP_SIZE).joinToString(".").reversed()
    val fraction = (absolute % CENTS_PER_UNIT).toString().padStart(2, '0')
    return "${sign}R$$NO_BREAK_SPACE$units,$fraction"
}

fun formatAmountInput(amount: AmountInput): String {
    if (amount.negative && amount.magnitudeCents == 0L) return "$MINUS_SIGN${formatBrl(0L)}"
    return formatBrl(amount.cents)
}
