package app.velor.core.domain.finance.rule

import app.velor.core.domain.finance.model.FinanceError
import app.velor.core.domain.finance.model.FinanceResult
import app.velor.core.domain.finance.model.FinancialAccount
import app.velor.core.domain.finance.model.FinancialTransaction
import app.velor.core.domain.finance.model.SeriesKind
import app.velor.core.domain.finance.model.TransactionSeries
import app.velor.core.domain.finance.model.TransactionStatus
import app.velor.core.domain.finance.model.failure
import app.velor.core.domain.finance.model.flatMap
import app.velor.core.domain.finance.model.success
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.minus
import kotlinx.datetime.plus
import kotlinx.datetime.yearMonth
import kotlin.time.Instant

enum class SeriesScope { THIS_ONLY, THIS_AND_NEXT }

data class OccurrenceEdit(
    val description: String,
    val categoryId: String,
    val accountId: String,
    val excludedFromTotals: Boolean,
    val amountCents: Long? = null,
    val dayOfMonth: Int? = null,
)

data class SeriesImpact(
    val thisOnly: Boolean,
    val changeable: Int,
    val settledKept: Int,
    val canStop: Boolean,
    val nextPending: Int,
)

/**
 * Plans the edit of the transaction [targetId] of [series]. Settled transactions are never changed: an edit that
 * covers only a settled target fails, and "this and next" skips the settled ones, also those that an earlier "only
 * this" edit changed. [transactions] are the series' transactions not deleted. A null [OccurrenceEdit.amountCents]
 * keeps the amount (installments cannot change it) and a null [OccurrenceEdit.dayOfMonth] keeps the dates; a day
 * moves each affected transaction inside its own month, and "this and next" also moves the series, so the
 * occurrences generated later follow the new values.
 */
fun planOccurrenceEdit(
    series: TransactionSeries,
    transactions: List<FinancialTransaction>,
    targetId: String,
    scope: SeriesScope,
    edit: OccurrenceEdit,
    accounts: List<FinancialAccount>,
    today: LocalDate,
    now: Instant,
): FinanceResult<SeriesWrite> {
    val target = transactions.firstOrNull { it.id == targetId && it.seriesId == series.id }
        ?: return FinanceError.OccurrenceNotInSeries.failure()
    if (edit.amountCents != null && series.kind == SeriesKind.INSTALLMENT) {
        return FinanceError.AmountNotEditable.failure()
    }
    if (edit.dayOfMonth != null && edit.dayOfMonth !in 1..MAX_DAY_OF_MONTH) {
        return FinanceError.InvalidDayOfMonth.failure()
    }
    val ledger = Ledger(accounts, transactions, today)
    val affected = transactions.affectedBy(target, scope).filter { ledger.status(it) == TransactionStatus.PENDING }
    if (scope == SeriesScope.THIS_ONLY && target !in affected) return FinanceError.OccurrenceSettled.failure()
    val updated = affected.map {
        it.copy(
            description = edit.description,
            categoryId = edit.categoryId,
            accountId = edit.accountId,
            excludedFromTotals = edit.excludedFromTotals,
            amountCents = edit.amountCents ?: it.amountCents,
            date = edit.dayOfMonth?.let { day -> dateInMonth(it.scheduleMonth(), day) } ?: it.date,
            updatedAt = now,
        )
    }
    val updatedSeries = if (scope == SeriesScope.THIS_ONLY) {
        null
    } else {
        series.copy(
            description = edit.description,
            categoryId = edit.categoryId,
            accountId = edit.accountId,
            excludedFromTotals = edit.excludedFromTotals,
            amountCents = edit.amountCents ?: series.amountCents,
            dayOfMonth = edit.dayOfMonth ?: series.dayOfMonth,
            updatedAt = now,
        )
    }
    return updated.validatedAll().flatMap { valid ->
        if (updatedSeries == null) {
            SeriesWrite(series = null, upserts = valid, at = now).success()
        } else {
            updatedSeries.validated().flatMap { SeriesWrite(series = it, upserts = valid, at = now).success() }
        }
    }
}

/**
 * Plans the deletion of the transaction [targetId] of [series] without touching settled ones. A monthly series
 * deleted "this and next" ends before the target; a series left with no transaction is deleted. Installment series
 * keep their original count and total.
 */
fun planOccurrenceDeletion(
    series: TransactionSeries,
    transactions: List<FinancialTransaction>,
    targetId: String,
    scope: SeriesScope,
    accounts: List<FinancialAccount>,
    today: LocalDate,
    now: Instant,
): FinanceResult<SeriesWrite> {
    val target = transactions.firstOrNull { it.id == targetId && it.seriesId == series.id }
        ?: return FinanceError.OccurrenceNotInSeries.failure()
    val ledger = Ledger(accounts, transactions, today)
    val removed = transactions.affectedBy(target, scope).filter { ledger.status(it) == TransactionStatus.PENDING }
    if (scope == SeriesScope.THIS_ONLY && target !in removed) return FinanceError.OccurrenceSettled.failure()
    val removedIds = removed.map { it.id }.toSet()
    if (transactions.all { it.id in removedIds } && !series.stillGeneratesAfter(target, scope)) {
        return SeriesWrite(series = series, deleteSeries = true, deletedTransactionIds = removedIds, at = now).success()
    }
    val endsBeforeTarget = scope == SeriesScope.THIS_AND_NEXT && series.kind == SeriesKind.MONTHLY
    val updatedSeries = if (endsBeforeTarget) {
        series.copy(endDate = series.endBefore(target), updatedAt = now)
    } else {
        null
    }
    return SeriesWrite(series = updatedSeries, deletedTransactionIds = removedIds, at = now).success()
}

/**
 * Plans "stop repeating" a monthly series at [targetId]: the target and the earlier transactions stay, the pending
 * ones after it are deleted and the series ends before the next occurrence (the existing "this and next" deletion
 * applied to the next occurrence). Without a next occurrence the series ends with the target's month. Fails with
 * [FinanceError.NoChange] when there is nothing to remove and the end date would not change.
 */
fun planStopRepeating(
    series: TransactionSeries,
    transactions: List<FinancialTransaction>,
    targetId: String,
    accounts: List<FinancialAccount>,
    today: LocalDate,
    now: Instant,
): FinanceResult<SeriesWrite> {
    if (series.kind != SeriesKind.MONTHLY) return FinanceError.InvalidSeriesLink.failure()
    val target = transactions.firstOrNull { it.id == targetId && it.seriesId == series.id }
        ?: return FinanceError.OccurrenceNotInSeries.failure()
    val targetMonth = target.occurrenceMonth ?: target.date.yearMonth
    val next = transactions.filter { (it.occurrenceMonth ?: it.date.yearMonth) > targetMonth }
        .minByOrNull { it.occurrenceMonth ?: it.date.yearMonth }
    if (next != null) {
        val ledger = Ledger(accounts, transactions, today)
        val nothingToRemove = transactions.affectedBy(next, SeriesScope.THIS_AND_NEXT)
            .none { ledger.status(it) == TransactionStatus.PENDING }
        val plan = planOccurrenceDeletion(
            series, transactions, next.id, SeriesScope.THIS_AND_NEXT, accounts, today, now,
        )
        val unchanged = (plan as? FinanceResult.Success)?.value?.series?.endDate == series.endDate
        return if (nothingToRemove && unchanged) FinanceError.NoChange.failure() else plan
    }
    val end = maxOf(targetMonth.lastDay, series.startDate)
    if (series.endDate != null && series.endDate <= end) return FinanceError.NoChange.failure()
    return SeriesWrite(series = series.copy(endDate = end, updatedAt = now), at = now).success()
}

/**
 * What an edit or deletion of [targetId] would reach: whether "only this" is allowed (the target is pending), how
 * many transactions "this and next" changes ([SeriesImpact.changeable], the target included when pending), how many
 * settled ones in that range stay as they are, how many pending ones follow the target and whether the series can
 * stop repeating. Null when the target is not in [transactions].
 */
fun seriesImpact(
    series: TransactionSeries,
    transactions: List<FinancialTransaction>,
    targetId: String,
    accounts: List<FinancialAccount>,
    today: LocalDate,
): SeriesImpact? {
    val target = transactions.firstOrNull { it.id == targetId && it.seriesId == series.id } ?: return null
    val ledger = Ledger(accounts, transactions, today)
    val range = transactions.affectedBy(target, SeriesScope.THIS_AND_NEXT)
    val pending = range.filter { ledger.status(it) == TransactionStatus.PENDING }
    val nextPending = pending.count { it.id != target.id }
    val targetMonth = target.occurrenceMonth ?: target.date.yearMonth
    val canStop = series.kind == SeriesKind.MONTHLY &&
        (nextPending > 0 || series.endDate == null || series.endDate > targetMonth.lastDay)
    return SeriesImpact(
        thisOnly = target in pending,
        changeable = pending.size,
        settledKept = range.size - pending.size,
        canStop = canStop,
        nextPending = nextPending,
    )
}

private fun FinancialTransaction.scheduleMonth() = occurrenceMonth ?: date.yearMonth

private const val MAX_DAY_OF_MONTH = 31

private fun TransactionSeries.stillGeneratesAfter(target: FinancialTransaction, scope: SeriesScope): Boolean {
    if (kind != SeriesKind.MONTHLY || scope != SeriesScope.THIS_ONLY) return false
    val end = endDate ?: return true
    val month = target.occurrenceMonth ?: target.date.yearMonth
    return dateInMonth(month.plus(1, DateTimeUnit.MONTH), dayOfMonth) <= end
}

private fun TransactionSeries.endBefore(target: FinancialTransaction): LocalDate {
    val previousMonth = target.occurrenceMonth?.minus(1, DateTimeUnit.MONTH)
    val lastDay = previousMonth?.lastDay ?: target.date.minus(1, DateTimeUnit.DAY)
    return maxOf(minOf(lastDay, endDate ?: lastDay), startDate)
}

private fun List<FinancialTransaction>.affectedBy(target: FinancialTransaction, scope: SeriesScope) = when (scope) {
    SeriesScope.THIS_ONLY -> listOf(target)
    SeriesScope.THIS_AND_NEXT -> filter { it.comesFromOnwards(target) }
}

private fun FinancialTransaction.comesFromOnwards(target: FinancialTransaction): Boolean {
    val number = installmentNumber
    val targetNumber = target.installmentNumber
    if (number != null && targetNumber != null) return number >= targetNumber
    val month = occurrenceMonth
    val targetMonth = target.occurrenceMonth
    return month != null && targetMonth != null && month >= targetMonth
}
