package app.velor.core.domain.finance.rule

import app.velor.core.domain.finance.model.Category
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
private const val FLOW_MONTHS = 3
private const val DETAIL_MONTHS = 6

enum class InsightsPeriod { THIS_MONTH, LAST_MONTH, LAST_THREE_MONTHS, THIS_YEAR, CUSTOM }

data class DateRange(val start: LocalDate, val end: LocalDate) {
    init {
        require(start <= end) { "start must not be after end" }
    }

    operator fun contains(date: LocalDate) = date >= start && date <= end

    val days: Int get() = (end.toEpochDays() - start.toEpochDays() + 1).toInt()
}

data class InsightsFilter(
    val period: InsightsPeriod = InsightsPeriod.THIS_MONTH,
    val customRange: DateRange? = null,
    val accountIds: Set<String> = emptySet(),
    val confirmedOnly: Boolean = false,
)

data class InsightsPeriods(val current: DateRange, val previous: DateRange)

fun InsightsFilter.periods(today: LocalDate): InsightsPeriods {
    val month = today.yearMonth
    return when (period) {
        InsightsPeriod.THIS_MONTH -> InsightsPeriods(DateRange(month.firstDay, today), month.previous().wholeRange())
        InsightsPeriod.LAST_MONTH -> {
            val last = month.previous()
            InsightsPeriods(last.wholeRange(), last.previous().wholeRange())
        }
        InsightsPeriod.LAST_THREE_MONTHS -> {
            val first = month.minus(FLOW_MONTHS - 1, DateTimeUnit.MONTH)
            InsightsPeriods(
                DateRange(first.firstDay, today),
                DateRange(first.minus(FLOW_MONTHS, DateTimeUnit.MONTH).firstDay, first.previous().lastDay),
            )
        }
        InsightsPeriod.THIS_YEAR -> InsightsPeriods(
            DateRange(LocalDate(today.year, 1, 1), today),
            DateRange(LocalDate(today.year - 1, 1, 1), LocalDate(today.year - 1, 12, 31)),
        )
        InsightsPeriod.CUSTOM -> {
            val range = customRange ?: DateRange(month.firstDay, today)
            val start = minOf(range.start, today)
            val current = DateRange(start, minOf(range.end, today))
            val previousEnd = current.start.minus(1, DateTimeUnit.DAY)
            InsightsPeriods(current, DateRange(previousEnd.minus(current.days - 1, DateTimeUnit.DAY), previousEnd))
        }
    }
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
        val percent = ((abs(delta) * FULL_SHARE + previous / 2) / previous).toInt().coerceAtLeast(1)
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

fun sharePercent(part: Long, total: Long): Int =
    if (total <= 0L) 0 else ((part.coerceAtLeast(0L) * FULL_SHARE + total / 2) / total).toInt()

data class CategorySpending(
    val categoryId: String,
    val cents: Long,
    val previousCents: Long,
    val percent: Int,
    val fraction: Float,
    val variation: Variation,
)

data class CategoryChange(val categoryId: String, val deltaCents: Long)

data class SpendingReport(
    val range: DateRange,
    val previousRange: DateRange,
    val totalCents: Long,
    val previousTotalCents: Long,
    val incomeCents: Long,
    val variation: Variation,
    val categories: List<CategorySpending>,
    val biggestRise: CategoryChange?,
    val biggestDrop: CategoryChange?,
)

/**
 * Expenses that count in the month (the same rule as the month totals: nothing left out of the totals, no transfer or
 * adjustment, no account outside the flow), grouped by category (a deleted one goes to "Outros"), for [filter].
 * Pending entries count unless [InsightsFilter.confirmedOnly]; a confirmed one includes "on the statement".
 */
fun Ledger.spendingReport(filter: InsightsFilter, categories: List<Category>): SpendingReport {
    val periods = filter.periods(today)
    val current = spendingByCategory(periods.current, filter, categories)
    val previous = spendingByCategory(periods.previous, filter, categories)
    val ranked = current.entries.sortedWith(compareByDescending<Map.Entry<String, Long>> { it.value }.thenBy { it.key })
    val total = ranked.sumOf { it.value }
    val previousTotal = previous.values.sum()
    val percents = roundedShares(ranked.map { it.value })
    val peak = ranked.firstOrNull()?.value ?: 1L
    val changes = (current.keys + previous.keys).map { it to (current[it] ?: 0L) - (previous[it] ?: 0L) }
    return SpendingReport(
        range = periods.current,
        previousRange = periods.previous,
        totalCents = total,
        previousTotalCents = previousTotal,
        incomeCents = countedEntries(periods.current, filter, TransactionType.INCOME).sumOf { it.amountCents },
        variation = variationOf(total, previousTotal),
        categories = ranked.mapIndexed { index, entry ->
            CategorySpending(
                categoryId = entry.key,
                cents = entry.value,
                previousCents = previous[entry.key] ?: 0L,
                percent = percents[index],
                fraction = entry.value.toFloat() / peak,
                variation = variationOf(entry.value, previous[entry.key] ?: 0L),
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

/** The category that took the most this month (default filter), or null when nothing was spent. */
fun Ledger.biggestSpending(categories: List<Category>): CategorySpending? =
    spendingReport(InsightsFilter(), categories).categories.firstOrNull()

data class MonthSpending(val month: YearMonth, val cents: Long)

data class CategoryDetail(
    val month: YearMonth,
    val cents: Long,
    val monthTotalCents: Long,
    val percent: Int,
    val months: List<MonthSpending>,
    val averageCents: Long,
    val entries: List<FinancialTransaction>,
)

/**
 * One category in [month] (up to today when it is the current one): its total, its share of everything spent that
 * month, the last six months with their average (the open month counted up to today) and the entries, newest first.
 */
fun Ledger.categoryDetail(
    categoryId: String,
    month: YearMonth,
    filter: InsightsFilter,
    categories: List<Category>,
): CategoryDetail {
    val shown = minOf(month, today.yearMonth)
    val first = shown.minus(DETAIL_MONTHS - 1, DateTimeUnit.MONTH)
    val window = DateRange(first.firstDay, minOf(shown.lastDay, today))
    val expenses = countedEntries(window, filter, TransactionType.EXPENSE)
    val ofCategory = expenses.filter { effectiveCategoryId(it, categories) == categoryId }
    val months = (0 until DETAIL_MONTHS).map { offset ->
        val m = first.plus(offset, DateTimeUnit.MONTH)
        MonthSpending(m, ofCategory.filter { it.date.yearMonth == m }.sumOf { -it.amountCents })
    }
    val monthTotal = expenses.filter { it.date.yearMonth == shown }.sumOf { -it.amountCents }
    val cents = months.last().cents
    return CategoryDetail(
        month = shown,
        cents = cents,
        monthTotalCents = monthTotal,
        percent = sharePercent(cents, monthTotal),
        months = months,
        averageCents = months.sumOf { it.cents } / DETAIL_MONTHS,
        entries = ofCategory.filter { it.date.yearMonth == shown }
            .sortedWith(compareByDescending<FinancialTransaction> { it.date }.thenBy { it.id }),
    )
}

data class MonthFlow(val month: YearMonth, val incomeCents: Long, val expenseCents: Long) {
    val leftoverCents get() = incomeCents - expenseCents
}

/** Income and expense of the last three months, oldest first, the current one up to today; the period is ignored. */
fun Ledger.monthlyFlow(filter: InsightsFilter): List<MonthFlow> {
    val current = today.yearMonth
    val first = current.minus(FLOW_MONTHS - 1, DateTimeUnit.MONTH)
    val window = DateRange(first.firstDay, today)
    val incomes = countedEntries(window, filter, TransactionType.INCOME)
    val expenses = countedEntries(window, filter, TransactionType.EXPENSE)
    return (0 until FLOW_MONTHS).map { offset ->
        val m = first.plus(offset, DateTimeUnit.MONTH)
        MonthFlow(
            month = m,
            incomeCents = incomes.filter { it.date.yearMonth == m }.sumOf { it.amountCents },
            expenseCents = expenses.filter { it.date.yearMonth == m }.sumOf { -it.amountCents },
        )
    }
}

private fun Ledger.countedEntries(
    range: DateRange,
    filter: InsightsFilter,
    type: TransactionType,
): List<FinancialTransaction> = transactions.filter {
    it.type == type && it.date in range && it.countsInTotals() &&
        (filter.accountIds.isEmpty() || it.accountId in filter.accountIds) &&
        (!filter.confirmedOnly || isSettled(it))
}

private fun Ledger.spendingByCategory(
    range: DateRange,
    filter: InsightsFilter,
    categories: List<Category>,
): Map<String, Long> = countedEntries(range, filter, TransactionType.EXPENSE)
    .groupBy { effectiveCategoryId(it, categories) }
    .mapValues { entry -> entry.value.sumOf { -it.amountCents } }
    .filterValues { it > 0L }

private fun effectiveCategoryId(transaction: FinancialTransaction, categories: List<Category>): String =
    resolveCategory(transaction, categories)?.id ?: transaction.categoryId.orEmpty()

private fun YearMonth.previous() = minus(1, DateTimeUnit.MONTH)

private fun YearMonth.wholeRange() = DateRange(firstDay, lastDay)
