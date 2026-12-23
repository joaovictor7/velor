package app.velor.feature.transactions.presentation.ui.edit.viewmodel

import app.velor.feature.transactions.domain.quickentry.QuickEntryDraft
import app.velor.feature.transactions.domain.quickentry.QuickEntryHints
import app.velor.feature.transactions.domain.quickentry.RepeatableEntry
import app.velor.feature.transactions.domain.quickentry.numbersIn
import kotlinx.datetime.LocalDate

internal data class QuickEntryState(
    val enabled: Boolean = false,
    val draft: QuickEntryDraft? = null,
    val touched: Set<QuickField> = emptySet(),
    val seeded: Set<QuickField> = emptySet(),
    val appliedDescription: String? = null,
    private val before: EntryForm? = null,
    val written: Set<QuickField> = emptySet(),
    val repeats: List<RepeatableEntry> = emptyList(),
    val repeatsHidden: Boolean = false,
) {
    fun touching(fields: Collection<QuickField>) =
        if (touched.containsAll(fields)) this else copy(touched = touched + fields)

    fun amountKnown(form: EntryForm) = QuickField.Amount in touched && form.amount.magnitudeCents > 0

    fun hints(form: EntryForm) = QuickEntryHints(
        amountKnown = amountKnown(form),
        ignoredNumbers = appliedDescription?.let(::numbersIn).orEmpty(),
    )

    fun rebased(form: EntryForm, today: LocalDate, defaultCounter: (String?) -> String?): EntryForm {
        val base = before ?: return form
        fun restore(field: QuickField) = field in written && field !in touched
        var result = form
        if (restore(QuickField.Type)) result = result.withType(base.type, defaultCounter)
        if (restore(QuickField.Installments)) {
            result = result.copy(
                repeat = base.repeat,
                installmentCount = base.installmentCount,
                installmentMode = base.installmentMode,
            )
        }
        if (restore(QuickField.Amount)) result = result.copy(amount = base.amount)
        if (restore(QuickField.Date) && base.date != null) result = result.withDate(base.date, today)
        if (restore(QuickField.Account)) result = result.copy(accountId = base.accountId)
        if (restore(QuickField.Counter)) result = result.copy(counterAccountId = base.counterAccountId)
        if (restore(QuickField.Category)) {
            result = result.copy(expenseCategoryId = base.expenseCategoryId, incomeCategoryId = base.incomeCategoryId)
        }
        return result
    }

    fun appliedWith(merge: QuickEntryMerge, formBefore: EntryForm) = copy(
        appliedDescription = merge.form.description,
        before = before ?: formBefore,
        written = written + merge.written,
    )

    override fun toString() = "QuickEntryState"
}
