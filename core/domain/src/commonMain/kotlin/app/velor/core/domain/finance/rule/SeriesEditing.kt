package app.velor.core.domain.finance.rule

import app.velor.core.domain.finance.model.FinanceError
import app.velor.core.domain.finance.model.FinanceLimits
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
    val description: String? = null,
    val categoryId: String? = null,
    val accountId: String? = null,
    val excludedFromTotals: Boolean? = null,
    val amountCents: Long? = null,
    val dayOfMonth: Int? = null,
) {
    val isEmpty
        get() = description == null && categoryId == null && accountId == null && excludedFromTotals == null &&
            amountCents == null && dayOfMonth == null
}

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
 * this" edit changed. [transactions] are the series' transactions not deleted. Only the non-null fields of [edit]
 * are written, on each affected transaction and, in "this and next", on the series too, so the occurrences
 * generated later follow them; a null field keeps what each transaction and the series have (an amount cannot change
 * on installments). A day moves each affected transaction inside its own month.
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
    if (edit.dayOfMonth != null && edit.dayOfMonth !in 1..FinanceLimits.MAX_DAY_OF_MONTH) {
        return FinanceError.InvalidDayOfMonth.failure()
    }
    if (edit.isEmpty) return SeriesWrite(series = null, upserts = emptyList(), at = now).success()
    val ledger = Ledger(accounts, transactions, today)
    val affected = transactions.affectedBy(target, scope).filter { ledger.status(it) == TransactionStatus.PENDING }
    if (scope == SeriesScope.THIS_ONLY && target !in affected) return FinanceError.OccurrenceSettled.failure()
    val updated = affected.map {
        it.copy(
            description = edit.description ?: it.description,
            categoryId = edit.categoryId ?: it.categoryId,
            accountId = edit.accountId ?: it.accountId,
            excludedFromTotals = edit.excludedFromTotals ?: it.excludedFromTotals,
            amountCents = edit.amountCents ?: it.amountCents,
            date = edit.dayOfMonth?.let { day -> dateInMonth(it.scheduleMonth(), day) } ?: it.date,
            updatedAt = now,
        )
    }
    val updatedSeries = if (scope == SeriesScope.THIS_ONLY) {
        null
    } else {
        series.copy(
            description = edit.description ?: series.description,
            categoryId = edit.categoryId ?: series.categoryId,
            accountId = edit.accountId ?: series.accountId,
            excludedFromTotals = edit.excludedFromTotals ?: series.excludedFromTotals,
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
    val targetMonth = target.scheduleMonth()
    val next = transactions.filter { it.scheduleMonth() > targetMonth }.minByOrNull { it.scheduleMonth() }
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
 * How many pending installments that editing [targetId] with [scope] reaches would fall on the statement of the
 * account [accountId] once moved to it ([accountId] settles installments from an earlier month). Zero for series that
 * are not installments and for an unknown target or account.
 */
fun installmentsMovingToStatement(
    series: TransactionSeries,
    transactions: List<FinancialTransaction>,
    targetId: String,
    scope: SeriesScope,
    accountId: String,
    accounts: List<FinancialAccount>,
    today: LocalDate,
): Int {
    if (series.kind != SeriesKind.INSTALLMENT) return 0
    val target = transactions.firstOrNull { it.id == targetId && it.seriesId == series.id } ?: return 0
    val account = accounts.firstOrNull { it.id == accountId } ?: return 0
    val ledger = Ledger(accounts, transactions, today)
    return transactions.affectedBy(target, scope)
        .filter { ledger.status(it) == TransactionStatus.PENDING }
        .count { isOnStatement(it.copy(accountId = accountId), account, today.yearMonth) }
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
    val targetMonth = target.scheduleMonth()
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

private fun TransactionSeries.stillGeneratesAfter(target: FinancialTransaction, scope: SeriesScope): Boolean {
    if (kind != SeriesKind.MONTHLY || scope != SeriesScope.THIS_ONLY) return false
    val end = endDate ?: return true
    val month = target.scheduleMonth()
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
