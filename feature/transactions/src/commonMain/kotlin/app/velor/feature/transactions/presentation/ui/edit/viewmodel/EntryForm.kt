package app.velor.feature.transactions.presentation.ui.edit.viewmodel

import app.velor.core.domain.finance.model.AmountInput
import app.velor.core.domain.finance.model.FinanceError
import app.velor.core.domain.finance.model.FinanceLimits
import app.velor.core.domain.finance.model.FinanceResult
import app.velor.core.domain.finance.model.SeriesDraft
import app.velor.core.domain.finance.model.SeriesKind
import app.velor.core.domain.finance.model.TransactionDraft
import app.velor.core.domain.finance.model.TransactionType
import app.velor.core.domain.finance.rule.OccurrenceEdit
import app.velor.core.domain.finance.rule.SeriesScope
import app.velor.core.domain.finance.rule.canSettleEntry
import app.velor.core.domain.finance.rule.entryCategoryFlow
import app.velor.core.domain.finance.rule.installmentDate
import app.velor.core.domain.finance.rule.signedEntryAmount
import app.velor.core.domain.finance.rule.splitInstallments
import app.velor.core.domain.finance.usecase.AdjustmentEdit
import kotlinx.datetime.LocalDate
import kotlinx.serialization.Serializable

internal enum class EntryRepeat(val seriesKind: SeriesKind?) {
    None(null),
    Installments(SeriesKind.INSTALLMENT),
    Monthly(SeriesKind.MONTHLY),
    Yearly(SeriesKind.YEARLY),
}

internal enum class InstallmentAmountMode { Total, PerInstallment }

internal data class InstallmentPlan(val parts: List<Long>, val totalCents: Long, val lastDate: LocalDate)

@Serializable
internal enum class SeriesField { Account, Category, DayOfMonth, Tags }

@Serializable
internal data class EntryForm(
    val type: TransactionType = TransactionType.EXPENSE,
    @Serializable(with = AmountInputSerializer::class)
    val amount: AmountInput = AmountInput(),
    val description: String = "",
    val date: LocalDate? = null,
    val settled: Boolean = true,
    val settledChoice: Boolean = true,
    val settledTouched: Boolean = false,
    val autoSettle: Boolean = true,
    val accountId: String? = null,
    val counterAccountId: String? = null,
    @Serializable(with = AmountInputSerializer::class)
    val counterAmount: AmountInput = AmountInput(),
    val expenseCategoryId: String? = null,
    val incomeCategoryId: String? = null,
    val tagIds: List<String> = emptyList(),
    val excludedFromTotals: Boolean = false,
    val repeat: EntryRepeat = EntryRepeat.None,
    val installmentCount: String = DEFAULT_INSTALLMENT_COUNT,
    val installmentMode: InstallmentAmountMode = InstallmentAmountMode.Total,
    val dayOfMonth: Int = 1,
    val chosenForSeries: Set<SeriesField> = emptySet(),
    val emptiedOriginCurrency: String? = null,
    val emptiedCounterCurrency: String? = null,
) {
    val installmentCountValue get() = installmentCount.toIntOrNull()

    val categoryId
        get() = when (type) {
            TransactionType.EXPENSE -> expenseCategoryId
            TransactionType.INCOME -> incomeCategoryId
            else -> null
        }

    fun withoutPrefill() = copy(
        amount = AmountInput(amount.magnitudeCents, amount.negative),
        counterAmount = AmountInput(counterAmount.magnitudeCents, counterAmount.negative),
        chosenForSeries = emptySet(),
        tagIds = tagIds.sorted(),
    )

    fun differsForSeries(field: SeriesField, initial: EntryForm) = field in chosenForSeries || when (field) {
        SeriesField.Account -> accountId != initial.accountId
        SeriesField.Category -> categoryId != initial.categoryId
        SeriesField.DayOfMonth -> dayOfMonth != initial.dayOfMonth
        SeriesField.Tags -> hasOtherTagsThan(initial)
    }

    fun hasOtherTagsThan(initial: EntryForm) = tagIds.toSet() != initial.tagIds.toSet()

    val installmentTotalCents
        get() = when (installmentMode) {
            InstallmentAmountMode.Total -> amount.magnitudeCents
            InstallmentAmountMode.PerInstallment -> amount.magnitudeCents * (installmentCountValue ?: 0)
        }

    fun steppedInstallments(forward: Boolean): Int? {
        val count = installmentCountValue
        return when {
            count == null -> FinanceLimits.INSTALLMENTS_MIN.takeIf { forward }
            forward -> (count + 1).takeIf { count < FinanceLimits.INSTALLMENTS_MAX }
                ?.coerceAtLeast(FinanceLimits.INSTALLMENTS_MIN)
            else -> (count - 1).takeIf { count > FinanceLimits.INSTALLMENTS_MIN }
                ?.coerceAtMost(FinanceLimits.INSTALLMENTS_MAX)
        }
    }

    fun installmentPlan(): FinanceResult<InstallmentPlan>? {
        val date = date ?: return null
        if (repeat != EntryRepeat.Installments || amount.magnitudeCents == 0L) return null
        val count = installmentCountValue ?: return FinanceResult.Failure(FinanceError.InvalidInstallmentCount)
        return when (val split = splitInstallments(-installmentTotalCents, count)) {
            is FinanceResult.Failure -> split
            is FinanceResult.Success -> FinanceResult.Success(
                InstallmentPlan(
                    parts = split.value.map { -it },
                    totalCents = installmentTotalCents,
                    lastDate = installmentDate(date, count),
                ),
            )
        }
    }

    override fun toString() = "EntryForm"
}

internal fun EntryForm.withType(newType: TransactionType, defaultCounter: (String?) -> String?): EntryForm {
    val counter = counterAccountId?.takeIf { it != accountId } ?: defaultCounter(accountId)
    val newRepeat = when {
        newType == TransactionType.TRANSFER -> EntryRepeat.None
        newType == TransactionType.INCOME && repeat == EntryRepeat.Installments -> EntryRepeat.None
        else -> repeat
    }
    return copy(type = newType, counterAccountId = counter, repeat = newRepeat)
}

internal fun EntryForm.withDate(newDate: LocalDate, today: LocalDate) =
    copy(date = newDate, settled = canSettleEntry(newDate, today) && settledChoice)

internal fun EntryForm.toDraft(id: String, creating: Boolean, today: LocalDate): TransactionDraft? {
    val date = date ?: return null
    val accountId = accountId ?: return null
    return TransactionDraft(
        id = id,
        type = type,
        amountMagnitudeCents = amount.magnitudeCents,
        date = date,
        settled = settled && canSettleEntry(date, today),
        accountId = accountId,
        counterAccountId = counterAccountId,
        counterAmountMagnitudeCents = counterAmount.magnitudeCents.takeIf {
            type == TransactionType.TRANSFER && counterAccountId != null && it > 0L
        },
        categoryId = categoryId,
        tagIds = tagIds.takeIf { type.entryCategoryFlow() != null }.orEmpty(),
        description = description,
        excludedFromTotals = excludedFromTotals && type != TransactionType.TRANSFER,
        creating = creating,
    )
}

internal fun EntryForm.toOccurrenceEdit(initial: EntryForm, scope: SeriesScope): OccurrenceEdit {
    val onlyThis = scope == SeriesScope.THIS_ONLY
    return OccurrenceEdit(
        description = description.takeIf { it != initial.description },
        categoryId = categoryId.takeIf {
            if (onlyThis) it != initial.categoryId else differsForSeries(SeriesField.Category, initial)
        },
        accountId = accountId.takeIf {
            if (onlyThis) it != initial.accountId else differsForSeries(SeriesField.Account, initial)
        },
        tagIds = tagIds.takeIf {
            if (onlyThis) hasOtherTagsThan(initial) else differsForSeries(SeriesField.Tags, initial)
        },
        excludedFromTotals = excludedFromTotals.takeIf { it != initial.excludedFromTotals },
        amountCents = signedEntryAmount(type, amount.magnitudeCents).takeIf {
            amount.magnitudeCents != initial.amount.magnitudeCents ||
                (!onlyThis && initial.amount.prefilled && !amount.prefilled)
        },
        dayOfMonth = dayOfMonth.takeIf { !onlyThis && differsForSeries(SeriesField.DayOfMonth, initial) },
        date = date.takeIf { onlyThis && it != initial.date },
        settled = settled.takeIf { onlyThis && settledTouched },
    )
}

internal fun EntryForm.toAdjustmentEdit(id: String) = date?.let { adjustmentDate ->
    AdjustmentEdit(
        id = id,
        amountCents = amount.cents,
        date = adjustmentDate,
        description = description,
        accountId = accountId,
    )
}

internal fun EntryForm.toSeriesDraft(id: String, today: LocalDate, firstOnStatement: Boolean): SeriesDraft? {
    val date = date ?: return null
    val accountId = accountId ?: return null
    val categoryId = categoryId ?: return null
    val kind = repeat.seriesKind ?: return null
    val installments = repeat == EntryRepeat.Installments
    return SeriesDraft(
        id = id,
        kind = kind,
        type = type,
        amountMagnitudeCents = if (installments) installmentTotalCents else amount.magnitudeCents,
        installments = if (installments) installmentCountValue ?: 0 else null,
        date = date,
        firstSettled = settled && canSettleEntry(date, today, installments),
        afterStatementClosing = installments && !firstOnStatement,
        autoSettle = !installments || autoSettle,
        accountId = accountId,
        categoryId = categoryId,
        tagIds = tagIds,
        description = description,
        excludedFromTotals = excludedFromTotals,
    )
}

internal const val DEFAULT_INSTALLMENT_COUNT = "2"
internal const val INSTALLMENT_COUNT_MAX_DIGITS = 3
