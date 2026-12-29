package app.velor.feature.transactions.presentation.ui.ledger.viewmodel

import app.velor.core.designsystem.component.ledger.LedgerEntryFactory
import app.velor.core.domain.finance.model.Category
import app.velor.core.domain.finance.model.TransactionSeries
import app.velor.core.domain.finance.rule.Ledger
import app.velor.core.domain.finance.rule.GenericEntryTitles
import app.velor.core.domain.finance.rule.StatementDay
import app.velor.core.domain.finance.rule.StatementFilter
import app.velor.core.domain.finance.rule.TransactionSearch
import app.velor.core.domain.finance.rule.dayTotals
import app.velor.core.domain.finance.rule.groupTotals
import app.velor.core.domain.finance.rule.splitByPrincipal
import app.velor.core.domain.finance.rule.statementGroup
import app.velor.core.domain.finance.rule.statementDays
import kotlinx.datetime.LocalDate
import kotlinx.datetime.YearMonth
import kotlinx.datetime.yearMonth

internal data class Selection(
    val month: YearMonth,
    val filter: StatementFilter,
    val query: String,
    val scroll: ScrollRequest,
    val futureExpanded: Boolean? = null,
)

internal data class LedgerContent(
    val expenseCents: Long,
    val resultCents: Long,
    val forecastResultCents: Long,
    val currencyCode: String,
    val hasOtherCurrencies: Boolean,
    val today: LocalDate,
    val month: YearMonth,
    val items: List<LedgerListItem>,
    val monthWide: Boolean,
    val scroll: ScrollRequest,
    val showsResults: Boolean,
    val searchSummary: SearchSummary?,
) {
    val hasForecast get() = forecastResultCents != resultCents
}

internal fun ledgerContentOf(
    ledger: Ledger,
    categoryList: List<Category>,
    seriesList: List<TransactionSeries>,
    current: Selection,
    titles: GenericEntryTitles,
    logoByIspb: Map<String, String>,
): LedgerContent {
    val search = TransactionSearch(current.query, ledger.accounts, categoryList, titles)
    val days = ledger.statementDays(current.month, current.filter, search)
    val monthWide = current.filter != StatementFilter.TO_RESOLVE && search == null
    val factory = LedgerEntryFactory(
        ledger,
        categoryList,
        seriesList,
        logoOf = { account -> account.institutionIspb?.let(logoByIspb::get) },
        shownMonth = if (monthWide) current.month else ledger.today.yearMonth,
    )
    val today = ledger.today
    val principal = ledger.principalCurrency
    val showToday = monthWide && current.filter == StatementFilter.ALL && current.month == today.yearMonth
    val group = ledger.statementGroup(current.month, current.filter, search)
    val (upcoming, reached) = if (search == null) {
        emptyList<StatementDay>() to days
    } else {
        days.partition { it.date > today }
    }
    val items = buildList {
        fun addDay(day: StatementDay) {
            val isToday = day.date == today && search == null
            val totals = ledger.dayTotals(day).splitByPrincipal(principal)
            add(
                LedgerListItem.DayHeader(
                    date = day.date,
                    today = isToday,
                    totalCents = totals.principalCents,
                    otherTotals = totals.others,
                    balanceCents = if (isToday) ledger.totalBalance() else null,
                ),
            )
            day.transactions.forEach { add(LedgerListItem.Entry(factory.create(it))) }
            if (day.date == today && day.transactions.isEmpty() && showToday) add(LedgerListItem.EmptyToday)
        }

        val shown = if (showToday && reached.none { it.date == today }) {
            (reached + StatementDay(today, emptyList())).sortedByDescending { it.date }
        } else {
            reached
        }
        shown.forEach(::addDay)
        if (upcoming.isNotEmpty()) {
            val entries = upcoming.flatMap { it.transactions }
            val expanded = current.futureExpanded ?: reached.isEmpty()
            add(LedgerListItem.FutureHeader(entries.size, ledger.principalTotalCents(entries), expanded))
            if (expanded) upcoming.forEach(::addDay)
        }
        if (group != null) {
            val totals = ledger.groupTotals(group).splitByPrincipal(principal)
            add(
                LedgerListItem.GroupHeader(
                    purchaseMonth = group.purchaseMonth,
                    totalCents = totals.principalCents,
                    otherTotals = totals.others,
                ),
            )
            group.transactions.forEach { add(LedgerListItem.GroupEntry(factory.create(it))) }
        }
        if (days.isEmpty() && group == null && !showToday) {
            add(LedgerListItem.Empty(emptyReason(current, search != null)))
        }
    }
    val past = reached.flatMap { it.transactions }
    val summary = ledger.monthSummary(current.month)
    val view = if (current.filter == StatementFilter.TO_RESOLVE) current.filter else StatementFilter.ALL
    val viewEntries = ledger.statementDays(current.month, view, search).flatMap { it.transactions } +
        ledger.statementGroup(current.month, view, search)?.transactions.orEmpty()
    return LedgerContent(
        expenseCents = summary.expenseCents,
        resultCents = summary.resultCents,
        forecastResultCents = summary.forecastResultCents,
        currencyCode = principal,
        hasOtherCurrencies = ledger.hasOtherCurrencies(viewEntries) ||
            (
                items.any { it is LedgerListItem.DayHeader && it.today } &&
                    ledger.otherCurrencies().any { ledger.totalBalance(it) != 0L }
                ),
        today = today,
        month = current.month,
        items = items.markingSectionEnds(),
        monthWide = monthWide,
        scroll = current.scroll,
        showsResults = search != null,
        searchSummary = if (search != null && past.isNotEmpty()) {
            SearchSummary(past.size, ledger.principalTotalCents(past))
        } else {
            null
        },
    )
}

private fun emptyReason(current: Selection, searching: Boolean) = when {
    searching -> EmptyReason.NoResults
    current.filter == StatementFilter.TO_RESOLVE -> EmptyReason.AllResolved
    current.filter == StatementFilter.INCOME -> EmptyReason.NoIncome
    current.filter == StatementFilter.EXPENSE -> EmptyReason.NoExpense
    else -> EmptyReason.Month
}
