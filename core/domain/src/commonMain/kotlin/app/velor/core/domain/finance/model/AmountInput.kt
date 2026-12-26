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

    /** The text the field holds: an optional "-" and the digits, and nothing while the value is [prefilled]. */
    val typedText: String
        get() = if (prefilled) {
            ""
        } else {
            (if (negative) MINUS.toString() else "") + (if (magnitudeCents == 0L) "" else magnitudeCents.toString())
        }

    override fun toString() = "AmountInput"

    /** This state after the field text became [text]; a value above the limit is ignored. */
    fun typed(text: String): AmountInput {
        if (prefilled && text.isEmpty()) return this
        val typedCents = text.filter { it in '0'..'9' }.ifEmpty { "0" }.toLongOrNull()
        if (typedCents == null || typedCents > FinanceLimits.MAX_AMOUNT_CENTS) return this
        val keepsSign = prefilled && signChosen && negative
        return AmountInput(magnitudeCents = typedCents, negative = text.startsWith(MINUS) || keepsSign)
    }

    fun toggleSign(): AmountInput = copy(negative = !negative, signChosen = prefilled)

    companion object {
        fun prefilled(cents: Long) = AmountInput(magnitudeCents = abs(cents), negative = cents < 0, prefilled = true)

        fun of(cents: Long) = AmountInput(magnitudeCents = abs(cents), negative = cents < 0)
    }
}

fun signedAmount(magnitudeCents: Long, negative: Boolean): Long = if (negative) -magnitudeCents else magnitudeCents
