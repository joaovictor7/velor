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
import kotlinx.datetime.minus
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
 * The date of installment [number] (from 1) of a purchase made on [purchase], always on the day of the purchase or the
 * last day of a shorter month.
 */
fun installmentDate(purchase: LocalDate, number: Int): LocalDate =
    dateInMonth(purchase.yearMonth.plus(number - 1, DateTimeUnit.MONTH), purchase.day)

/**
 * Validates [series] and builds everything its creation writes: the installments, or the occurrences of a recurring
 * series (see [occurrencesFrom]). A recurring series cannot start before [earliestMonthlyStart].
 */
fun planNewSeries(
    series: TransactionSeries,
    today: LocalDate,
    ids: IdGenerator,
    now: Instant,
): FinanceResult<SeriesWrite> = series.validated().flatMap { valid ->
    if (valid.kind.isRecurring && valid.startDate < earliestMonthlyStart(today)) {
        return@flatMap FinanceError.MonthlyStartTooOld.failure()
    }
    val transactions = when (valid.kind) {
        SeriesKind.INSTALLMENT -> valid.installmentTransactions(ids, now)
        SeriesKind.MONTHLY, SeriesKind.YEARLY -> valid.occurrencesFrom(today, ids, now).success()
    }
    transactions.flatMap { list ->
        list.validatedAll().flatMap { SeriesWrite(valid, upserts = it, at = now).success() }
    }
}

/** The first day a recurring series may start: [FinanceLimits.MONTHLY_START_MAX_MONTHS_BACK] months before this one. */
fun earliestMonthlyStart(today: LocalDate): LocalDate =
    today.yearMonth.minus(FinanceLimits.MONTHLY_START_MAX_MONTHS_BACK, DateTimeUnit.MONTH).firstDay

/**
 * How many overdue pending transactions creating a recurring series that starts on [startDate] leaves behind: the
 * occurrences dated before [today], not counting the first one when it is created paid ([firstSettled]).
 */
fun overdueOnMonthlyCreation(
    startDate: LocalDate,
    today: LocalDate,
    firstSettled: Boolean,
    kind: SeriesKind = SeriesKind.MONTHLY,
): Int {
    val interval = kind.intervalMonths ?: return 0
    if (startDate >= today) return 0
    val past = recurringDates(startDate, startDate.day, null, today.yearMonth, interval)
        .count { (_, date) -> date < today }
    return if (firstSettled) past - 1 else past
}

/** The first date after [today], other than [start] itself, of a yearly series that starts on [start]. */
fun nextYearlyDate(start: LocalDate, today: LocalDate): LocalDate {
    var years = maxOf(1, today.year - start.year)
    while (true) {
        val date = dateInMonth(start.yearMonth.plus(years, DateTimeUnit.YEAR), start.day)
        if (date > today) return date
        years++
    }
}

/**
 * Occurrences of a recurring series, one every [SeriesKind.intervalMonths] from its start month through the current
 * month plus [FinanceLimits.OCCURRENCE_HORIZON_MONTHS] - 1, or plus two intervals when that is longer (so there are
 * always the two next ones), limited by its start and end dates, and always at least the start month. Months in [existing]
 * are skipped. Ids are derived, so the repository ignores the ones that already exist (deleted included) through
 * `insertMissing`.
 */
fun TransactionSeries.occurrencesFrom(
    today: LocalDate,
    ids: IdGenerator,
    now: Instant,
    existing: Set<YearMonth> = emptySet(),
): List<FinancialTransaction> {
    val interval = kind.intervalMonths ?: return emptyList()
    val ahead = maxOf(FinanceLimits.OCCURRENCE_HORIZON_MONTHS - 1, interval * 2)
    val last = maxOf(startDate.yearMonth, today.yearMonth.plus(ahead, DateTimeUnit.MONTH))
    return recurringDates(startDate, dayOfMonth, endDate, last, interval)
        .filter { (month, _) -> month !in existing }
        .map { (month, date) -> occurrence(ids.occurrenceId(id, month), month, date, now) }
}

internal fun TransactionSeries.occurrenceOf(month: YearMonth, id: String, now: Instant): FinancialTransaction? {
    val interval = kind.intervalMonths ?: return null
    if (startDate.yearMonth.monthsUntil(month) % interval != 0) return null
    val date = dateInMonth(month, dayOfMonth)
    if (date < startDate || (endDate != null && date > endDate)) return null
    return occurrence(id, month, date, now)
}

private fun TransactionSeries.occurrence(id: String, month: YearMonth, date: LocalDate, now: Instant) =
    newTransaction(id, type, amountCents, date, now).copy(occurrenceMonth = month)

private fun recurringDates(
    startDate: LocalDate,
    dayOfMonth: Int,
    endDate: LocalDate?,
    last: YearMonth,
    interval: Int,
): List<Pair<YearMonth, LocalDate>> {
    val first = startDate.yearMonth
    if (first > last) return emptyList()
    return (0..first.monthsUntil(last) step interval).mapNotNull { offset ->
        val month = first.plus(offset, DateTimeUnit.MONTH)
        val date = dateInMonth(month, dayOfMonth)
        if (date < startDate || (endDate != null && date > endDate)) null else month to date
    }
}

private fun TransactionSeries.installmentTransactions(
    ids: IdGenerator,
    now: Instant,
): FinanceResult<List<FinancialTransaction>> {
    val count = installments ?: return FinanceError.InvalidInstallmentCount.failure()
    return splitInstallments(amountCents, count).flatMap { parts ->
        parts.mapIndexed { index, part ->
            newTransaction(
                id = ids.newId(),
                type = TransactionType.EXPENSE,
                amount = part,
                date = installmentDate(startDate, index + 1),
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
