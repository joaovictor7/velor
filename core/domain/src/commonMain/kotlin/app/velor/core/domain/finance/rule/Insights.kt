package app.velor.core.domain.finance.rule

import app.velor.core.domain.finance.model.Category
import app.velor.core.domain.finance.model.FinancialAccount
import app.velor.core.domain.finance.model.FinancialTransaction
import app.velor.core.domain.finance.model.TransactionType
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.YearMonth
import kotlinx.datetime.minus
import kotlinx.datetime.plus
import kotlinx.datetime.yearMonth
import kotlin.math.abs

private const val FULL_SHARE = 100
private const val MAX_PERCENT = 999L
private const val MAX_DROP_PERCENT = 99L
private const val PERIOD_MONTHS = 3
private const val FLOW_MONTHS = 6
private const val DETAIL_MONTHS = 6

enum class InsightsPeriod { MONTH, LAST_THREE_MONTHS, THIS_YEAR, CUSTOM }

data class DateRange(val start: LocalDate, val end: LocalDate) {
    init {
        require(start <= end) { "start must not be after end" }
    }

    operator fun contains(date: LocalDate) = date >= start && date <= end

    val days: Int get() = (end.toEpochDays() - start.toEpochDays() + 1).toInt()
}

/** [month] is the one of [InsightsPeriod.MONTH]; null follows the current month. */
data class InsightsFilter(
    val period: InsightsPeriod = InsightsPeriod.MONTH,
    val customRange: DateRange? = null,
    val accountIds: Set<String> = emptySet(),
    val includePending: Boolean = false,
    val month: YearMonth? = null,
)

/** The month [InsightsPeriod.MONTH] reads, never after the current one. */
fun InsightsFilter.shownMonth(today: LocalDate): YearMonth = minOf(month ?: today.yearMonth, today.yearMonth)

/**
 * The accounts an analysis can be limited to: the ones in the month flow, in the principal currency, not archived.
 * The entries of an archived one still count while no account is picked.
 */
val Ledger.insightsAccounts: List<FinancialAccount>
    get() = accounts.filter { it.countsInMonthFlow && !it.isArchived && it.currency == principalCurrency }

/** Whether an analysis of [range] leaves out entries of the month flow for being in another currency. */
fun Ledger.hasOtherFlowCurrencies(range: DateRange): Boolean = accounts.map { it.currency }.distinct()
    .any { it != principalCurrency && countedEntries(range, currency = it).isNotEmpty() }

/** [filter] without the accounts that [insightsAccounts] does not have. */
fun Ledger.scopedInsightsFilter(filter: InsightsFilter): InsightsFilter {
    val known = insightsAccounts.mapTo(mutableSetOf()) { it.id }
    return filter.copy(accountIds = filter.accountIds.filterTo(mutableSetOf()) { it in known })
}

data class InsightsPeriods(val current: DateRange, val previous: DateRange)

/**
 * Compares an open period with the same days of the one before it (31/03 against 28/02); on the last day of a month
 * the month before counts whole. A closed month is compared with the whole month before it.
 */
fun InsightsFilter.periods(today: LocalDate): InsightsPeriods {
    val month = today.yearMonth
    return when (period) {
        InsightsPeriod.MONTH -> {
            val shown = shownMonth(today)
            if (shown < month) {
                InsightsPeriods(shown.wholeRange(), shown.previous().wholeRange())
            } else {
                InsightsPeriods(
                    DateRange(month.firstDay, today),
                    DateRange(month.previous().firstDay, sameDayIn(month.previous(), today)),
                )
            }
        }
        InsightsPeriod.LAST_THREE_MONTHS -> {
            val first = month.minus(PERIOD_MONTHS - 1, DateTimeUnit.MONTH)
            val before = first.previous()
            InsightsPeriods(
                DateRange(first.firstDay, today),
                DateRange(first.minus(PERIOD_MONTHS, DateTimeUnit.MONTH).firstDay, sameDayIn(before, today)),
            )
        }
        InsightsPeriod.THIS_YEAR -> {
            val lastYear = YearMonth(today.year - 1, month.month)
            InsightsPeriods(
                DateRange(LocalDate(today.year, 1, 1), today),
                DateRange(LocalDate(today.year - 1, 1, 1), sameDayIn(lastYear, today)),
            )
        }
        InsightsPeriod.CUSTOM -> {
            val range = customRange ?: DateRange(month.firstDay, today)
            val start = minOf(range.start, today)
            val current = DateRange(start, minOf(range.end, today))
            val previousEnd = current.start.minus(1, DateTimeUnit.DAY)
            InsightsPeriods(current, DateRange(previousEnd.minus(current.days - 1, DateTimeUnit.DAY), previousEnd))
        }
    }
}

private fun sameDayIn(month: YearMonth, today: LocalDate): LocalDate =
    if (today == today.yearMonth.lastDay) {
        month.lastDay
    } else {
        LocalDate(month.year, month.month, minOf(today.day, month.numberOfDays))
    }

sealed interface Variation {
    data object None : Variation

    data object Flat : Variation

    data object New : Variation

    data class Change(val percent: Int) : Variation
}

/** A previous value of zero is [Variation.New], never an infinite percentage. */
fun variationOf(current: Long, previous: Long): Variation = when {
    previous <= 0L -> if (current > 0L) Variation.New else Variation.None
    current == previous -> Variation.Flat
    else -> {
        val delta = current - previous
        val rounded = if (abs(delta) / previous >= MAX_PERCENT) {
            MAX_PERCENT
        } else {
            (abs(delta) * FULL_SHARE + previous / 2) / previous
        }
        val percent = when {
            delta < 0 && current > 0L -> rounded.coerceIn(1L, MAX_DROP_PERCENT)
            else -> rounded.coerceIn(1L, MAX_PERCENT)
        }.toInt()
        Variation.Change(if (delta < 0) -percent else percent)
    }
}

/** Whole percents of [parts] over their sum that add up to exactly 100 (largest remainder); zeros without a sum. */
fun roundedShares(parts: List<Long>): List<Int> {
    val total = parts.sumOf { it.coerceAtLeast(0L) }
    if (total <= 0L) return parts.map { 0 }
    val shares = parts.map { (it.coerceAtLeast(0L) * FULL_SHARE / total).toInt() }.toMutableList()
    val missing = FULL_SHARE - shares.sum()
    parts.indices
        .sortedWith(compareByDescending<Int> { parts[it].coerceAtLeast(0L) * FULL_SHARE % total }.thenBy { it })
        .take(missing)
        .forEach { shares[it]++ }
    return shares
}

data class CategorySpending(
    val categoryId: String,
    val cents: Long,
    val percent: Int,
    val fraction: Float,
    val variation: Variation,
    val previousFraction: Float? = null,
)

data class CategoryChange(val categoryId: String, val deltaCents: Long)

data class SpendingReport(
    val range: DateRange,
    val previousRange: DateRange,
    val totalCents: Long,
    val previousTotalCents: Long,
    val incomeCents: Long,
    val afterTodayCents: Long,
    val variation: Variation,
    val categories: List<CategorySpending>,
    val biggestRise: CategoryChange?,
    val biggestDrop: CategoryChange?,
)

/**
 * Expenses that count in the period (the one rule of [Ledger.countedEntries], the same as the month totals), grouped by
 * category (a deleted one goes to "Outros"), for [filter]. Pending entries only with [InsightsFilter.includePending].
 * The total can include entries dated after today ([SpendingReport.afterTodayCents]); the variations compare
 * only what is dated up to today, on both sides. [CategorySpending.fraction] is the share of the category in the total
 * and [CategorySpending.previousFraction] is the previous value on the same scale (capped at 1), so the tick lands on
 * the same bar; the tick is null while the previous period spent nothing and for a category with entries
 * dated after today, whose bar would not be comparable.
 */
fun Ledger.spendingReport(filter: InsightsFilter, categories: List<Category>): SpendingReport {
    val periods = filter.periods(today)
    val entries = entriesOf(periods.current, filter, TransactionType.EXPENSE)
    val current = spendingByCategory(entries, categories)
    val comparable = spendingByCategory(entries.filter { it.countingDate <= today }, categories)
    val previous = spendingByCategory(entriesOf(periods.previous, filter, TransactionType.EXPENSE), categories)
    val ranked = rankByAmount(current)
    val total = ranked.sumOf { it.second }
    val comparableTotal = comparable.values.sum()
    val previousTotal = previous.values.sum()
    val percents = roundedShares(ranked.map { it.second })
    val scale = total.coerceAtLeast(1L)
    val changes = (comparable.keys + previous.keys).map { it to (comparable[it] ?: 0L) - (previous[it] ?: 0L) }
    return SpendingReport(
        range = periods.current,
        previousRange = periods.previous,
        totalCents = total,
        previousTotalCents = previousTotal,
        incomeCents = entriesOf(periods.current, filter, TransactionType.INCOME).sumOf { it.amountCents },
        afterTodayCents = total - comparableTotal,
        variation = variationOf(comparableTotal, previousTotal),
        categories = ranked.mapIndexed { index, (id, cents) ->
            CategorySpending(
                categoryId = id,
                cents = cents,
                percent = percents[index],
                fraction = cents.toFloat() / scale,
                variation = variationOf(comparable[id] ?: 0L, previous[id] ?: 0L),
                previousFraction = if (previousTotal > 0L && (comparable[id] ?: 0L) == cents) {
                    ((previous[id] ?: 0L).toFloat() / scale).coerceAtMost(1f)
                } else {
                    null
                },
            )
        },
        biggestRise = changes.filter { it.second > 0L }
            .sortedWith(compareByDescending<Pair<String, Long>> { it.second }.thenBy { it.first })
            .firstOrNull()?.let { CategoryChange(it.first, it.second) },
        biggestDrop = changes.filter { it.second < 0L }
            .sortedWith(compareBy<Pair<String, Long>> { it.second }.thenBy { it.first })
            .firstOrNull()?.let { CategoryChange(it.first, it.second) },
    )
}

/**
 * The category that took the most this month by the default filter (confirmed only, so it agrees with the month
 * "Saiu"), or null when nothing was spent.
 */
fun Ledger.biggestSpending(categories: List<Category>): CategorySpending? =
    spendingReport(InsightsFilter(), categories).categories.firstOrNull()

data class MonthSpending(val month: YearMonth, val cents: Long)

data class CategoryDetail(
    val range: DateRange,
    val cents: Long,
    val percent: Int,
    val months: List<MonthSpending>,
    val averageCents: Long?,
    val averageFraction: Float?,
    val entries: List<FinancialTransaction>,
)

/**
 * One category in [range] (the period of the row it was opened from): its total, its share of everything spent in the
 * range (the same share as the ranking), six months, and the entries, newest first. The months are the last six while
 * the one where the range ends is among them, otherwise the six up to it. The average counts only closed months from
 * the first month with any entry in the principal currency (a month without spending after that counts as zero); it is
 * null when there is none.
 * [CategoryDetail.averageFraction] is the average on the scale of the tallest of the six months.
 */
fun Ledger.categoryDetail(
    categoryId: String,
    range: DateRange,
    filter: InsightsFilter,
    categories: List<Category>,
): CategoryDetail {
    val shown = DateRange(range.start, minOf(range.end, today))
    val inRange = entriesOf(shown, filter, TransactionType.EXPENSE)
    val ranked = rankByAmount(spendingByCategory(inRange, categories))
    val shares = roundedShares(ranked.map { it.second })
    val position = ranked.indexOfFirst { it.first == categoryId }
    val current = today.yearMonth
    val endMonth = shown.end.yearMonth
    val lastMonth = if (endMonth > current.minus(DETAIL_MONTHS, DateTimeUnit.MONTH)) current else endMonth
    val first = lastMonth.minus(DETAIL_MONTHS - 1, DateTimeUnit.MONTH)
    val window = entriesOf(DateRange(first.firstDay, minOf(lastMonth.lastDay, today)), filter, TransactionType.EXPENSE)
        .filter { effectiveCategoryId(it, categories) == categoryId }
    val months = (0 until DETAIL_MONTHS).map { offset ->
        val m = first.plus(offset, DateTimeUnit.MONTH)
        MonthSpending(m, window.filter { it.countingMonth == m }.sumOf { -it.amountCents })
    }
    val firstUsed = transactions.filter { it.inPrincipalCurrency() }.minOfOrNull { it.countingDate }?.yearMonth
    val closed = months.filter { firstUsed != null && it.month >= firstUsed && it.month < today.yearMonth }
    val average = if (closed.isEmpty()) null else closed.sumOf { it.cents } / closed.size
    val monthsPeak = months.maxOf { it.cents }.coerceAtLeast(1L)
    return CategoryDetail(
        range = shown,
        cents = if (position < 0) 0L else ranked[position].second,
        percent = if (position < 0) 0 else shares[position],
        months = months,
        averageCents = average,
        averageFraction = average?.let { it.toFloat() / monthsPeak },
        entries = inRange.filter { effectiveCategoryId(it, categories) == categoryId }
            .sortedWith(compareByDescending<FinancialTransaction> { it.date }.thenBy { it.id }),
    )
}

data class MonthFlow(val month: YearMonth, val incomeCents: Long, val expenseCents: Long) {
    val leftoverCents get() = incomeCents - expenseCents
}

/** Income and expense of the last six months, oldest first, by the month rule; the period is ignored. */
fun Ledger.monthlyFlow(filter: InsightsFilter): List<MonthFlow> {
    val current = today.yearMonth
    val first = current.minus(FLOW_MONTHS - 1, DateTimeUnit.MONTH)
    val window = DateRange(first.firstDay, today)
    val incomes = entriesOf(window, filter, TransactionType.INCOME)
    val expenses = entriesOf(window, filter, TransactionType.EXPENSE)
    return (0 until FLOW_MONTHS).map { offset ->
        val m = first.plus(offset, DateTimeUnit.MONTH)
        MonthFlow(
            month = m,
            incomeCents = incomes.filter { it.countingMonth == m }.sumOf { it.amountCents },
            expenseCents = expenses.filter { it.countingMonth == m }.sumOf { -it.amountCents },
        )
    }
}

private fun Ledger.entriesOf(
    range: DateRange,
    filter: InsightsFilter,
    type: TransactionType,
): List<FinancialTransaction> = countedEntries(range, filter.includePending).filter {
    it.type == type && (filter.accountIds.isEmpty() || it.accountId in filter.accountIds)
}

private fun spendingByCategory(
    entries: List<FinancialTransaction>,
    categories: List<Category>,
): Map<String, Long> = entries
    .groupBy { effectiveCategoryId(it, categories) }
    .mapValues { entry -> entry.value.sumOf { -it.amountCents } }
    .filterValues { it > 0L }

private fun rankByAmount(spending: Map<String, Long>): List<Pair<String, Long>> =
    spending.entries.sortedWith(compareByDescending<Map.Entry<String, Long>> { it.value }.thenBy { it.key })
        .map { it.key to it.value }

private fun effectiveCategoryId(transaction: FinancialTransaction, categories: List<Category>): String =
    resolveCategory(transaction, categories)?.id ?: transaction.categoryId.orEmpty()

private fun YearMonth.previous() = minus(1, DateTimeUnit.MONTH)

private fun YearMonth.wholeRange() = DateRange(firstDay, lastDay)
