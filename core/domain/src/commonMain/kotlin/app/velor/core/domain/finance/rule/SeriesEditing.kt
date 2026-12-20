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

/** [WHOLE_SERIES] only applies to deletion: it removes every transaction of the series, paid ones included. */
enum class SeriesScope { THIS_ONLY, THIS_AND_NEXT, WHOLE_SERIES }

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

    val touchesPaid get() = description != null || categoryId != null
}

data class SeriesImpact(
    val thisOnly: Boolean,
    val changeable: Int,
    val settledInRange: Int,
    val canStop: Boolean,
    val nextPending: Int,
    val seriesCount: Int,
    val seriesSettled: Int,
    val balanceChangeIfDeletedCents: Long,
    val balanceChangeOutsideTotalCents: Long,
)

/** How many transactions an edit reaches: [full] get every field, [descriptionAndCategory] only those two fields. */
data class SeriesEditReach(val full: Int, val descriptionAndCategory: Int)

/**
 * What [edit] with [scope] reaches: pending transactions of the range get every field changed, paid ones (settled or
 * on the statement) only description and category, so an edit without those two fields reaches no paid transaction.
 */
fun SeriesImpact.editReach(scope: SeriesScope, edit: OccurrenceEdit): SeriesEditReach {
    if (edit.isEmpty || scope == SeriesScope.WHOLE_SERIES) return SeriesEditReach(0, 0)
    val paid = if (edit.touchesPaid) 1 else 0
    return if (scope == SeriesScope.THIS_ONLY) {
        if (thisOnly) SeriesEditReach(1, 0) else SeriesEditReach(0, paid)
    } else {
        SeriesEditReach(changeable, if (edit.touchesPaid) settledInRange else 0)
    }
}

/** The reach of an edit with [scope] that changes every field, which is the most it can touch. */
fun SeriesImpact.fullReach(scope: SeriesScope): SeriesEditReach =
    editReach(scope, OccurrenceEdit(description = "", categoryId = "", amountCents = 0L))

/**
 * Plans the edit of the transaction [targetId] of [series]. Paid transactions (settled or installments on the
 * statement) only get a new description and category: an edit of "only this" on a paid target with any other field
 * fails with [FinanceError.OccurrenceSettled], and "this and next" applies each field to its own reach. The ones
 * before the target never change. [transactions] are the series' transactions not deleted. Only the non-null fields
 * of [edit] are written, on each affected transaction and, in "this and next", on the series too, so the occurrences
 * generated later follow them; a null field keeps what each transaction and the series have (an amount cannot change
 * on installments). A day moves each affected transaction inside its own month. An installment series whose edit
 * reaches no transaction (all paid, and no description or category changed) fails with [FinanceError.OccurrenceSettled]
 * instead of saving only the series. [SeriesScope.WHOLE_SERIES] is not an edit scope and fails with
 * [FinanceError.InvalidSeriesLink].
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
    if (scope == SeriesScope.WHOLE_SERIES) return FinanceError.InvalidSeriesLink.failure()
    if (edit.isEmpty) return SeriesWrite(series = null, upserts = emptyList(), at = now).success()
    val ledger = Ledger(accounts, transactions, today)
    val affected = transactions.affectedBy(target, scope)
    val onlyDescriptionAndCategory = edit.copy(description = null, categoryId = null).isEmpty
    if (scope == SeriesScope.THIS_ONLY && ledger.isSettled(target) && !onlyDescriptionAndCategory) {
        return FinanceError.OccurrenceSettled.failure()
    }
    val updated = affected.mapNotNull {
        when {
            ledger.status(it) == TransactionStatus.PENDING -> it.copy(
                description = edit.description ?: it.description,
                categoryId = edit.categoryId ?: it.categoryId,
                accountId = edit.accountId ?: it.accountId,
                excludedFromTotals = edit.excludedFromTotals ?: it.excludedFromTotals,
                amountCents = edit.amountCents ?: it.amountCents,
                date = edit.dayOfMonth?.let { day -> dateInMonth(it.scheduleMonth(), day) } ?: it.date,
                updatedAt = now,
            )
            edit.touchesPaid -> it.copy(
                description = edit.description ?: it.description,
                categoryId = edit.categoryId ?: it.categoryId,
                updatedAt = now,
            )
            else -> null
        }
    }
    if (series.kind == SeriesKind.INSTALLMENT && updated.isEmpty()) return FinanceError.OccurrenceSettled.failure()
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
 * Plans the deletion of the transaction [targetId] of [series] without touching settled ones, except with
 * [SeriesScope.WHOLE_SERIES], which deletes the series and every transaction it has, paid ones included, so the
 * monthly generator has nothing left to complete. A monthly series deleted "this and next" ends before the target; a
 * series left with no transaction is deleted. Installment series keep their original count and total.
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
    if (scope == SeriesScope.WHOLE_SERIES) {
        val everything = transactions.map { it.id }.toSet()
        return SeriesWrite(series = series, deleteSeries = true, deletedTransactionIds = everything, at = now).success()
    }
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
 * What an edit or deletion of [targetId] would reach: whether the target is pending ([SeriesImpact.thisOnly]; only
 * pending ones can be deleted alone and have every field edited), how many pending transactions "this and next"
 * reaches ([SeriesImpact.changeable], the target included when pending), how many paid ones in that range
 * ([SeriesImpact.settledInRange], settled or on the statement, which take only description and category), how many
 * pending ones follow the target, whether the series can stop repeating, how many transactions the whole series has
 * and how many of them are paid, how much the total balance changes if the whole series is deleted and how much the
 * balances of the accounts left out of the total (excluded or archived) change. Null when the target is not in
 * [transactions].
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
    val withoutSeries = Ledger(accounts, emptyList(), today)
    val currency = accounts.firstOrNull { it.id == series.accountId }?.currency ?: series.currency
    return SeriesImpact(
        thisOnly = target in pending,
        changeable = pending.size,
        settledInRange = range.size - pending.size,
        canStop = canStop,
        nextPending = nextPending,
        seriesCount = transactions.size,
        seriesSettled = transactions.count { ledger.isSettled(it) },
        balanceChangeIfDeletedCents =
            withoutSeries.totalBalance(currency) - ledger.totalBalance(currency),
        balanceChangeOutsideTotalCents = accounts.filterNot { it.countsInBalance }
            .sumOf { withoutSeries.balance(it.id) - ledger.balance(it.id) },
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
    SeriesScope.WHOLE_SERIES -> this
}

private fun FinancialTransaction.comesFromOnwards(target: FinancialTransaction): Boolean {
    val number = installmentNumber
    val targetNumber = target.installmentNumber
    if (number != null && targetNumber != null) return number >= targetNumber
    val month = occurrenceMonth
    val targetMonth = target.occurrenceMonth
    return month != null && targetMonth != null && month >= targetMonth
}
