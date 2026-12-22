package app.velor.core.domain.finance.rule

import app.velor.core.domain.finance.model.FinanceError
import app.velor.core.domain.finance.model.FinanceLimits
import app.velor.core.domain.finance.model.FinanceResult
import app.velor.core.domain.finance.model.FinancialAccount
import app.velor.core.domain.finance.model.FinancialTransaction
import app.velor.core.domain.finance.model.SeriesKind
import app.velor.core.domain.finance.model.TransactionSeries
import app.velor.core.domain.finance.model.TransactionStatus
import app.velor.core.domain.finance.model.TransactionType
import app.velor.core.domain.finance.model.failure
import app.velor.core.domain.finance.model.flatMap
import app.velor.core.domain.finance.model.success
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.minus
import kotlinx.datetime.plus
import kotlinx.datetime.yearMonth
import kotlin.math.abs
import kotlin.time.Instant

/** [WHOLE_SERIES] only applies to deletion: it removes every transaction of the series, paid ones included. */
enum class SeriesScope { THIS_ONLY, THIS_AND_NEXT, WHOLE_SERIES }

/**
 * Fields to change; null keeps what each transaction has. [date] and [settled] only exist for
 * [SeriesScope.THIS_ONLY] ([settled] false takes an installment off the statement); [type] and [installments] are
 * guards, never written: a value that differs from the series' is refused.
 */
data class OccurrenceEdit(
    val description: String? = null,
    val categoryId: String? = null,
    val accountId: String? = null,
    val excludedFromTotals: Boolean? = null,
    val amountCents: Long? = null,
    val dayOfMonth: Int? = null,
    val date: LocalDate? = null,
    val settled: Boolean? = null,
    val type: TransactionType? = null,
    val installments: Int? = null,
) {
    val isEmpty
        get() = description == null && categoryId == null && accountId == null && excludedFromTotals == null &&
            amountCents == null && dayOfMonth == null && date == null && settled == null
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

/** How many transactions an edit reaches, every field of them. */
data class SeriesEditReach(val full: Int)

/**
 * What [edit] with [scope] reaches: "only this" the target, paid or not; "this and next" only the pending
 * transactions from the target on, so an edit never reaches a paid transaction there.
 */
fun SeriesImpact.editReach(scope: SeriesScope, edit: OccurrenceEdit): SeriesEditReach = when {
    edit.isEmpty || scope == SeriesScope.WHOLE_SERIES -> SeriesEditReach(0)
    scope == SeriesScope.THIS_ONLY -> SeriesEditReach(1)
    else -> SeriesEditReach(changeable)
}

/**
 * Plans the edit of the transaction [targetId] of [series]. "Only this" changes every field of the target, paid or
 * not (amount, category, account, date, description, "outside the totals" and paid or pending, including leaving
 * the statement; without [OccurrenceEdit.settled] a paid one stays paid, whatever its new date or account), and
 * writes the series only to keep it in step: the purchase total of installments is the sum of what the installments
 * have, so it follows the new amount, and the first installment carries the start date. An installment paid only by
 * the statement whose date moves to a later month is left pending and follows the statement of that month.
 * "This and next" changes the pending transactions from the target on and the series, so occurrences generated
 * later follow the new values; paid ones (settled or on the statement) never change, and [OccurrenceEdit.date] and
 * [OccurrenceEdit.settled] are refused there with [FinanceError.ScopeNotAllowed]. A type or an installment count
 * that differs from the series' fails with [FinanceError.SeriesTypeLocked] or [FinanceError.InstallmentCountLocked].
 * Marking as paid, from not paid, something dated in the future fails with [FinanceError.FutureSettlement], except an
 * installment, which is paid today (paid ahead) and keeps its date and statement mark; a paid one whose date moves to
 * the future keeps its payment date, except an installment paid on its own date, whose payment date follows it. A
 * purchase total above [FinanceLimits.MAX_AMOUNT_CENTS] fails with [FinanceError.AmountTooLarge]. A day moves each
 * affected transaction inside the month of its current date. A transaction on the next statement keeps the mark
 * when its date or day changes (it counts in the month after the new date) and when the account stays; moved to
 * another account it keeps the mark only if that account has a statement valid for the month it would count in
 * ([nextStatementAfterMove]). [transactions] are the series' transactions not
 * deleted; null fields are kept. An installment series whose "this and next" reaches no pending transaction fails with
 * [FinanceError.OccurrenceSettled] instead of saving only the series. [SeriesScope.WHOLE_SERIES] is not an edit
 * scope and fails with [FinanceError.InvalidSeriesLink].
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
    if (edit.type != null && edit.type != target.type) return FinanceError.SeriesTypeLocked.failure()
    if (edit.installments != null && edit.installments != series.installments) {
        return FinanceError.InstallmentCountLocked.failure()
    }
    if (edit.dayOfMonth != null && edit.dayOfMonth !in 1..FinanceLimits.MAX_DAY_OF_MONTH) {
        return FinanceError.InvalidDayOfMonth.failure()
    }
    if (scope == SeriesScope.WHOLE_SERIES) return FinanceError.InvalidSeriesLink.failure()
    if (scope != SeriesScope.THIS_ONLY && (edit.date != null || edit.settled != null)) {
        return FinanceError.ScopeNotAllowed.failure()
    }
    if (edit.isEmpty) return SeriesWrite(series = null, upserts = emptyList(), at = now).success()
    return if (scope == SeriesScope.THIS_ONLY) {
        planEditOfOne(series, transactions, target, edit, accounts, today, now)
    } else {
        planEditFromHere(series, transactions, target, edit, accounts, today, now)
    }
}

private fun planEditOfOne(
    series: TransactionSeries,
    transactions: List<FinancialTransaction>,
    target: FinancialTransaction,
    edit: OccurrenceEdit,
    accounts: List<FinancialAccount>,
    today: LocalDate,
    now: Instant,
): FinanceResult<SeriesWrite> {
    val date = edit.date ?: edit.dayOfMonth?.let { dateInMonth(target.date.yearMonth, it) } ?: target.date
    val account = accounts.firstOrNull { it.id == (edit.accountId ?: target.accountId) }
    val changed = target.copy(
        description = edit.description ?: target.description,
        categoryId = edit.categoryId ?: target.categoryId,
        accountId = edit.accountId ?: target.accountId,
        excludedFromTotals = edit.excludedFromTotals ?: target.excludedFromTotals,
        amountCents = edit.amountCents ?: target.amountCents,
        date = date,
        updatedAt = now,
    )
    val moved = changed.copy(onNextStatement = nextStatementAfterMove(target, changed, account))
    val wasPaid = Ledger(accounts, listOf(target), today).isSettled(target)
    return settlementAfterEdit(target, moved, edit.settled, wasPaid, account, today).flatMap { edited ->
        edited.validated().flatMap { valid ->
            val derived = series.withInstallmentTotals(transactions.map { if (it.id == target.id) valid else it }, now)
            if (abs(derived.amountCents) > FinanceLimits.MAX_AMOUNT_CENTS && series.kind == SeriesKind.INSTALLMENT) {
                return@flatMap FinanceError.AmountTooLarge.failure()
            }
            val updatedSeries = derived.takeIf { it != series }
            val write = { stored: TransactionSeries? ->
                SeriesWrite(series = stored, upserts = listOf(valid), at = now).success()
            }
            if (updatedSeries == null) write(null) else updatedSeries.validated().flatMap { write(it) }
        }
    }
}

enum class OccurrencePayment { PAID, ON_STATEMENT, PENDING }

/**
 * The payment [target] has once "only this" moves it to [accountId] and [date], with the paid choice [settled]
 * (null when the person did not touch it): the same plan [planOccurrenceEdit] writes. [OccurrencePayment.PENDING]
 * also when the chosen payment is refused.
 */
fun occurrencePaymentAfterEdit(
    target: FinancialTransaction,
    accountId: String,
    date: LocalDate,
    settled: Boolean?,
    accounts: List<FinancialAccount>,
    today: LocalDate,
): OccurrencePayment {
    val account = accounts.firstOrNull { it.id == accountId }
    val changed = target.copy(accountId = accountId, date = date)
    val moved = changed.copy(onNextStatement = nextStatementAfterMove(target, changed, account))
    val wasPaid = Ledger(accounts, listOf(target), today).isSettled(target)
    val edited = (settlementAfterEdit(target, moved, settled, wasPaid, account, today) as? FinanceResult.Success)
        ?.value ?: return OccurrencePayment.PENDING
    return when {
        edited.settledOn != null -> OccurrencePayment.PAID
        isOnStatement(edited, account, today.yearMonth) -> OccurrencePayment.ON_STATEMENT
        else -> OccurrencePayment.PENDING
    }
}

/**
 * Whether the installment [before] still counts on the next statement once "only this" moves it to [after]: the mark
 * stays while the account is the same; on another account it stays only when that account has a statement valid for
 * the month the installment would count in, and is lost otherwise.
 */
internal fun nextStatementAfterMove(
    before: FinancialTransaction,
    after: FinancialTransaction,
    account: FinancialAccount?,
): Boolean {
    if (!before.onNextStatement) return false
    if (before.accountId == after.accountId) return true
    val settleFrom = account?.settleInstallmentsFrom ?: return false
    return after.countingMonth >= settleFrom.yearMonth
}

private fun settlementAfterEdit(
    before: FinancialTransaction,
    moved: FinancialTransaction,
    settled: Boolean?,
    wasPaid: Boolean,
    account: FinancialAccount?,
    today: LocalDate,
): FinanceResult<FinancialTransaction> {
    val month = today.yearMonth
    val dateChanged = moved.date != before.date
    return when {
        settled == false -> {
            val pending = moved.copy(settledOn = null)
            (if (isOnStatement(pending, account, month)) pending.copy(autoSettle = false) else pending).success()
        }
        settled == null && !wasPaid -> moved.success()
        settled == true && wasPaid && before.settledOn == null && moved.isInstallment &&
            !canSettleEntry(moved.date, today) && !isOnStatement(moved, account, month) ->
            moved.copy(settledOn = settledOnForEntry(true, moved.date, today, before)).success()
        wasPaid -> keepPaid(before, moved, account, today).success()
        isOnStatement(moved, account, month) && before.settledOn == null -> moved.success()
        before.settledOn != null && !dateChanged -> moved.success()
        !canSettleEntry(moved.date, today, moved.isInstallment) -> FinanceError.FutureSettlement.failure()
        else -> moved.copy(settledOn = settledOnForEntry(true, moved.date, today, before)).success()
    }
}

private fun FinancialTransaction.isPaidInstallmentOnItsDate() = isInstallment && settledOn == date

private fun keepPaid(
    before: FinancialTransaction,
    moved: FinancialTransaction,
    account: FinancialAccount?,
    today: LocalDate,
): FinancialTransaction = when {
    before.settledOn != null -> moved.copy(
        settledOn = if (canSettleEntry(moved.date, today) || before.isPaidInstallmentOnItsDate()) {
            settledOnForEntry(true, moved.date, today, before)
        } else {
            before.settledOn
        },
    )
    isOnStatement(moved, account, today.yearMonth) -> moved
    moved.date.yearMonth > today.yearMonth -> moved
    else -> moved.copy(settledOn = paymentDateAtMonthStart(moved.date))
}

private fun planEditFromHere(
    series: TransactionSeries,
    transactions: List<FinancialTransaction>,
    target: FinancialTransaction,
    edit: OccurrenceEdit,
    accounts: List<FinancialAccount>,
    today: LocalDate,
    now: Instant,
): FinanceResult<SeriesWrite> {
    val ledger = Ledger(accounts, transactions, today)
    val account = edit.accountId?.let { id -> accounts.firstOrNull { it.id == id } }
    val updated = ledger.changedBy(transactions, target, SeriesScope.THIS_AND_NEXT).map {
        val changed = it.copy(
            description = edit.description ?: it.description,
            categoryId = edit.categoryId ?: it.categoryId,
            accountId = edit.accountId ?: it.accountId,
            excludedFromTotals = edit.excludedFromTotals ?: it.excludedFromTotals,
            amountCents = edit.amountCents ?: it.amountCents,
            date = edit.dayOfMonth?.let { day -> dateInMonth(it.date.yearMonth, day) } ?: it.date,
            updatedAt = now,
        )
        changed.copy(onNextStatement = nextStatementAfterMove(it, changed, account))
    }
    if (series.kind == SeriesKind.INSTALLMENT && updated.isEmpty()) return FinanceError.OccurrenceSettled.failure()
    val edited = series.copy(
        description = edit.description ?: series.description,
        categoryId = edit.categoryId ?: series.categoryId,
        accountId = edit.accountId ?: series.accountId,
        excludedFromTotals = edit.excludedFromTotals ?: series.excludedFromTotals,
        amountCents = edit.amountCents ?: series.amountCents,
        dayOfMonth = edit.dayOfMonth ?: series.dayOfMonth,
        updatedAt = now,
    )
    val updatedSeries = edited.withInstallmentTotals(
        transactions.map { old -> updated.firstOrNull { it.id == old.id } ?: old },
        now,
    )
    if (abs(updatedSeries.amountCents) > FinanceLimits.MAX_AMOUNT_CENTS) return FinanceError.AmountTooLarge.failure()
    val seriesChanged = updatedSeries.copy(updatedAt = series.updatedAt) != series
    return updated.validatedAll().flatMap { valid ->
        if (!seriesChanged) {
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
 * series left with no transaction is deleted. Installment series keep their original count and their purchase total
 * becomes the sum of the installments that are left ([withInstallmentTotals]), which the undo restores.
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
    val withTotals = (updatedSeries ?: series).withInstallmentTotals(transactions.filter { it.id !in removedIds }, now)
    return SeriesWrite(
        series = withTotals.takeIf { it != series },
        deletedTransactionIds = removedIds,
        at = now,
    ).success()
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
 * account [accountId] once moved to it, with the target on [date] when given ([accountId] settles installments from
 * an earlier month). Zero for series that are not installments and for an unknown target or account.
 */
fun installmentsMovingToStatement(
    series: TransactionSeries,
    transactions: List<FinancialTransaction>,
    targetId: String,
    scope: SeriesScope,
    accountId: String,
    accounts: List<FinancialAccount>,
    today: LocalDate,
    date: LocalDate? = null,
): Int {
    if (series.kind != SeriesKind.INSTALLMENT) return 0
    val target = transactions.firstOrNull { it.id == targetId && it.seriesId == series.id } ?: return 0
    val account = accounts.firstOrNull { it.id == accountId } ?: return 0
    val ledger = Ledger(accounts, transactions, today)
    return transactions.affectedBy(target, scope)
        .filter { ledger.status(it) == TransactionStatus.PENDING }
        .count {
            val movedDate = if (it.id == target.id && date != null) date else it.date
            val moved = it.copy(accountId = accountId, date = movedDate)
            isOnStatement(
                moved.copy(onNextStatement = nextStatementAfterMove(it, moved, account)),
                account,
                today.yearMonth,
            )
        }
}

/**
 * What an edit or deletion of [targetId] would reach: whether the target is pending ([SeriesImpact.thisOnly]; only
 * pending ones can be deleted alone), how many pending transactions "this and next"
 * reaches ([SeriesImpact.changeable], the target included when pending), how many paid ones in that range
 * ([SeriesImpact.settledInRange], settled or on the statement, which "this and next" leaves as they are), how many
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

/**
 * The one place that derives what an installment series stores about its installments: the purchase total is the sum
 * of [installments] (the ones alive) and the start date is the date of the first one. Any other kind of series is
 * returned as it is.
 */
internal fun TransactionSeries.withInstallmentTotals(
    installments: List<FinancialTransaction>,
    now: Instant,
): TransactionSeries {
    if (kind != SeriesKind.INSTALLMENT || installments.isEmpty()) return this
    val total = installments.sumOf { it.amountCents }
    val start = installments.firstOrNull { it.installmentNumber == 1 }?.date ?: startDate
    if (total == amountCents && start == startDate) return this
    return copy(amountCents = total, startDate = start, updatedAt = now)
}

internal fun FinancialTransaction.scheduleMonth() = occurrenceMonth ?: date.yearMonth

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

internal fun List<FinancialTransaction>.affectedBy(target: FinancialTransaction, scope: SeriesScope) = when (scope) {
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

internal fun Ledger.changedBy(
    transactions: List<FinancialTransaction>,
    target: FinancialTransaction,
    scope: SeriesScope,
): List<FinancialTransaction> = when (scope) {
    SeriesScope.THIS_ONLY -> listOf(target)
    SeriesScope.THIS_AND_NEXT ->
        transactions.affectedBy(target, scope).filter { status(it) == TransactionStatus.PENDING }
    SeriesScope.WHOLE_SERIES -> emptyList()
}
