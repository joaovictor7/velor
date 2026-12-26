package app.velor.core.domain.finance.model

import kotlin.math.abs

private const val MINUS = '-'

/**
 * Money typed in a text field: digits fill the cents from the right. [prefilled] marks a value that was not typed by
 * the person (the current balance, for instance): the first digit replaces it instead of extending it, and screens
 * hide it while the values are hidden. Choosing the sign on a [prefilled] value ([signChosen]) keeps it for the first
 * digit; otherwise the first digit starts a positive value.
 */
data class AmountInput(
    val magnitudeCents: Long = 0L,
    val negative: Boolean = false,
    val prefilled: Boolean = false,
    val signChosen: Boolean = false,
) {
    val cents get() = signedAmount(magnitudeCents, negative)

    /** The text the field holds: an optional "-" and the digits. A [prefilled] value has no digits in it. */
    val typedText: String
        get() {
            val minus = if (negative && (!prefilled || signChosen)) MINUS.toString() else ""
            return minus + if (prefilled || magnitudeCents == 0L) "" else magnitudeCents.toString()
        }

    override fun toString() = "AmountInput"

    /**
     * This state after the field text changed to [text]; a value above the limit is ignored. On a [prefilled] value a
     * change without digits can only be the "-" coming or going, so it flips the sign.
     */
    fun typed(text: String): AmountInput {
        val digits = text.filter { it in '0'..'9' }
        if (prefilled && digits.isEmpty()) return copy(negative = !negative, signChosen = true)
        val typedCents = digits.ifEmpty { "0" }.toLongOrNull()
        if (typedCents == null || typedCents > FinanceLimits.MAX_AMOUNT_CENTS) return this
        val typedNegative = if (prefilled && signChosen) negative else text.startsWith(MINUS)
        return AmountInput(magnitudeCents = typedCents, negative = typedNegative)
    }

    companion object {
        fun prefilled(cents: Long) = AmountInput(magnitudeCents = abs(cents), negative = cents < 0, prefilled = true)

        fun of(cents: Long) = AmountInput(magnitudeCents = abs(cents), negative = cents < 0)
    }
}

fun signedAmount(magnitudeCents: Long, negative: Boolean): Long = if (negative) -magnitudeCents else magnitudeCents
