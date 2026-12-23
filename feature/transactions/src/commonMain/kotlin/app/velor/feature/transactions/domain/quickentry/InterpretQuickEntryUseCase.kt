package app.velor.feature.transactions.domain.quickentry

private const val MAX_INPUT_LENGTH = 1_000

/**
 * Turns the text of a quick entry into a draft, as a pure function of ([text], [context]): it never saves, reads the
 * clock or fails, whatever the text. Only the first 1,000 characters are read.
 *
 * Recognizers run in a fixed order and each consumes the pieces it understood: installments, date, amount, accounts
 * (and transfer), type, description (what is left), category. Ranges in the fields are positions in [text].
 * Every field the text does not settle is left null (or [QuickEntryOrigin.DEFAULT] for type and date) so the person
 * fills it in; things the rules could not decide come back as [QuickEntryWarning].
 *
 * [hints] tell what the form already has: with [QuickEntryHints.amountKnown] no amount is read and every number stays
 * in the description; [QuickEntryHints.ignoredNumbers] are never read as an amount.
 *
 * Returns null when nothing is understood: no amount above zero, or an amount with nothing else around it.
 */
internal class InterpretQuickEntryUseCase {
    operator fun invoke(
        text: String,
        context: QuickEntryContext,
        hints: QuickEntryHints = QuickEntryHints(),
    ): QuickEntryDraft? {
        val input = text.take(MAX_INPUT_LENGTH)
        val first = QuickEntryScan(input, context, installmentsEnabled = true, hints = hints).interpret()
        val reason = first.dropInstallments ?: return first.draft
        val retry = QuickEntryScan(input, context, installmentsEnabled = false, hints = hints)
        return retry.interpret(extraWarning = reason).draft
    }
}
