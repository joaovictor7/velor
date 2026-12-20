package app.velor.core.domain.finance.model

import kotlin.math.abs

sealed interface AmountKey {
    data class Digits(val digits: String) : AmountKey {
        override fun toString() = "Digits"
    }

    data object Backspace : AmountKey

    data object Clear : AmountKey

    data object ToggleSign : AmountKey
}

/**
 * Money typed key by key: digits fill the cents from the right. [prefilled] marks a value that was not typed by the
 * person (the current balance, for instance): the first digit replaces it instead of extending it, and screens hide
 * it while the values are hidden. Choosing the sign on a [prefilled] value ([signChosen]) keeps it for the first digit;
 * otherwise the first digit starts a positive value.
 */
data class AmountInput(
    val magnitudeCents: Long = 0L,
    val negative: Boolean = false,
    val prefilled: Boolean = false,
    val signChosen: Boolean = false,
) {
    val cents get() = signedAmount(magnitudeCents, negative)

    override fun toString() = "AmountInput"

    /** Applies one key on top of this state; an overflowing digit and the sign key without [signAllowed] do nothing. */
    fun press(key: AmountKey, signAllowed: Boolean = true): AmountInput = when (key) {
        is AmountKey.Digits -> appendDigits(key.digits)
        AmountKey.Backspace -> if (prefilled) AmountInput() else copy(magnitudeCents = magnitudeCents / DECIMAL_BASE)
        AmountKey.Clear -> AmountInput()
        AmountKey.ToggleSign -> if (signAllowed) copy(negative = !negative, signChosen = prefilled) else this
    }

    private fun appendDigits(digits: String): AmountInput {
        var result = if (prefilled) 0L else magnitudeCents
        digits.forEach { digit ->
            if (!digit.isDigit()) return this
            val value = digit.digitToInt()
            if (result > (FinanceLimits.MAX_AMOUNT_CENTS - value) / DECIMAL_BASE) return this
            result = result * DECIMAL_BASE + value
        }
        return AmountInput(magnitudeCents = result, negative = negative && (!prefilled || signChosen))
    }

    companion object {
        private const val DECIMAL_BASE = 10L

        fun prefilled(cents: Long) = AmountInput(magnitudeCents = abs(cents), negative = cents < 0, prefilled = true)

        fun of(cents: Long) = AmountInput(magnitudeCents = abs(cents), negative = cents < 0)
    }
}

fun signedAmount(magnitudeCents: Long, negative: Boolean): Long = if (negative) -magnitudeCents else magnitudeCents
