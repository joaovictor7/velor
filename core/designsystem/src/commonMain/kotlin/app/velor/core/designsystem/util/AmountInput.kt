package app.velor.core.designsystem.util

private const val MAX_MAGNITUDE_CENTS = 99_999_999_999L
private const val DECIMAL_BASE = 10L

/** Pushes the digits of [digits] (one key press, such as "7" or "00") into [magnitudeCents]; ignores an overflow. */
fun appendAmountDigits(magnitudeCents: Long, digits: String): Long {
    var result = magnitudeCents
    digits.forEach { digit ->
        if (!digit.isDigit() || result > (MAX_MAGNITUDE_CENTS - digit.digitToInt()) / DECIMAL_BASE) return result
        result = result * DECIMAL_BASE + digit.digitToInt()
    }
    return result
}

fun removeLastAmountDigit(magnitudeCents: Long): Long = magnitudeCents / DECIMAL_BASE

fun signedAmount(magnitudeCents: Long, negative: Boolean): Long = if (negative) -magnitudeCents else magnitudeCents

fun formatAmountInput(magnitudeCents: Long, negative: Boolean): String {
    if (negative && magnitudeCents == 0L) return "\u2212${formatBrl(0L)}"
    return formatBrl(signedAmount(magnitudeCents, negative))
}
