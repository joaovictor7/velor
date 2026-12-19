package app.velor.core.domain.finance.rule

import app.velor.core.domain.finance.model.FinanceError
import app.velor.core.domain.finance.model.FinanceLimits
import app.velor.core.domain.finance.model.FinanceResult
import app.velor.core.domain.finance.model.FinancialTransaction
import app.velor.core.domain.finance.model.SeriesKind
import app.velor.core.domain.finance.model.TransactionSeries
import app.velor.core.domain.finance.model.TransactionType
import app.velor.core.domain.finance.model.failure
import app.velor.core.domain.finance.model.flatMap
import app.velor.core.domain.finance.model.success
import app.velor.core.domain.finance.provider.IdGenerator
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.YearMonth
import kotlinx.datetime.monthsUntil
import kotlinx.datetime.onDay
import kotlinx.datetime.plus
import kotlinx.datetime.yearMonth
import kotlin.math.abs
import kotlin.time.Instant

/**
 * Splits [totalCents] into [count] parts (2 to 99) that add up exactly to it, the cents left over going to the
 * first parts: 100,00 in 3 gives 33,34, 33,33 and 33,33. The sign of the total is kept in every part.
 */
fun splitInstallments(totalCents: Long, count: Int): FinanceResult<List<Long>> {
    if (count !in FinanceLimits.INSTALLMENTS_MIN..FinanceLimits.INSTALLMENTS_MAX) {
        return FinanceError.InvalidInstallmentCount.failure()
    }
    val magnitude = abs(totalCents)
    if (magnitude < count) return FinanceError.AmountTooSmallForInstallments.failure()
    val base = magnitude / count
    val remainder = (magnitude % count).toInt()
    val sign = if (totalCents < 0) -1L else 1L
    return List(count) { sign * (base + if (it < remainder) 1 else 0) }.success()
}

/** The [day] of [month], or the last day of it when the month is shorter. */
fun dateInMonth(month: YearMonth, day: Int): LocalDate = month.onDay(minOf(day, month.numberOfDays))

/**
 * Validates [series] and builds everything its creation writes: the installments, or the monthly occurrences
 * from its start month through the current month plus [FinanceLimits.OCCURRENCE_HORIZON_MONTHS] - 1.
 */
fun planNewSeries(
    series: TransactionSeries,
    today: LocalDate,
    ids: IdGenerator,
    now: Instant,
): FinanceResult<SeriesWrite> = series.validated().flatMap { valid ->
    val transactions = when (valid.kind) {
        SeriesKind.INSTALLMENT -> valid.installmentTransactions(ids, now)
        SeriesKind.MONTHLY -> valid.occurrencesFrom(today, ids, now).success()
    }
    transactions.flatMap { list ->
        list.validatedAll().flatMap { SeriesWrite(valid, upserts = it, at = now).success() }
    }
}

/**
 * Occurrences of a monthly series from its start month through the current month plus
 * [FinanceLimits.OCCURRENCE_HORIZON_MONTHS] - 1, limited by its start and end dates. Ids are derived, so the repository
 * ignores the ones that already exist (deleted included) through `insertMissing`.
 */
fun TransactionSeries.occurrencesFrom(today: LocalDate, ids: IdGenerator, now: Instant): List<FinancialTransaction> {
    if (kind != SeriesKind.MONTHLY) return emptyList()
    val first = startDate.yearMonth
    val last = today.yearMonth.plus(FinanceLimits.OCCURRENCE_HORIZON_MONTHS - 1, DateTimeUnit.MONTH)
    if (first > last) return emptyList()
    return (0..first.monthsUntil(last)).mapNotNull { offset ->
        val month = first.plus(offset, DateTimeUnit.MONTH)
        val date = dateInMonth(month, dayOfMonth)
        if (date < startDate || (endDate != null && date > endDate)) {
            null
        } else {
            newTransaction(
                id = ids.occurrenceId(id, month),
                type = if (amountCents < 0) TransactionType.EXPENSE else TransactionType.INCOME,
                amount = amountCents,
                date = date,
                now = now,
            ).copy(occurrenceMonth = month)
        }
    }
}

private fun TransactionSeries.installmentTransactions(
    ids: IdGenerator,
    now: Instant,
): FinanceResult<List<FinancialTransaction>> {
    val count = installments ?: return FinanceError.InvalidInstallmentCount.failure()
    return splitInstallments(amountCents, count).flatMap { parts ->
        val firstMonth = startDate.yearMonth
        parts.mapIndexed { index, part ->
            newTransaction(
                id = ids.newId(),
                type = TransactionType.EXPENSE,
                amount = part,
                date = dateInMonth(firstMonth.plus(index, DateTimeUnit.MONTH), dayOfMonth),
                now = now,
            ).copy(installmentNumber = index + 1)
        }.success()
    }
}

private fun TransactionSeries.newTransaction(
    id: String,
    type: TransactionType,
    amount: Long,
    date: LocalDate,
    now: Instant,
) = FinancialTransaction(
    id = id,
    type = type,
    amountCents = amount,
    date = date,
    accountId = accountId,
    categoryId = categoryId,
    currency = currency,
    description = description,
    excludedFromTotals = excludedFromTotals,
    seriesId = this.id,
    createdAt = now,
    updatedAt = now,
)

internal fun List<FinancialTransaction>.validatedAll(): FinanceResult<List<FinancialTransaction>> {
    val valid = ArrayList<FinancialTransaction>(size)
    for (transaction in this) {
        when (val result = transaction.validated()) {
            is FinanceResult.Success -> valid += result.value
            is FinanceResult.Failure -> return result
        }
    }
    return valid.success()
}
