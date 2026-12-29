package app.velor.feature.transactions.presentation.ui.ledger.viewmodel

import app.velor.core.designsystem.component.ledger.LedgerEntry
import app.velor.core.designsystem.component.toast.stillOverdueIn
import app.velor.core.domain.finance.rule.CurrencyAmount
import app.velor.core.domain.finance.rule.StatementFilter
import kotlinx.datetime.LocalDate
import kotlinx.datetime.YearMonth

internal enum class LedgerStatus { Loading, Ready, Error }

internal sealed interface ScrollTarget {
    data object Today : ScrollTarget
    data object Top : ScrollTarget
    data class Day(val date: LocalDate) : ScrollTarget
}

internal data class ScrollRequest(val id: Int, val target: ScrollTarget)

internal data class SearchSummary(val count: Int, val totalCents: Long?)

internal enum class EmptyReason { Month, NoResults, AllResolved, NoIncome, NoExpense }

internal sealed interface LedgerListItem {
    val key: String

    data class DayHeader(
        val date: LocalDate,
        val today: Boolean,
        val totalCents: Long?,
        val otherTotals: List<CurrencyAmount> = emptyList(),
        val balanceCents: Long? = null,
    ) : LedgerListItem {
        override val key = "day-${date.toEpochDays()}"
    }

    data class Entry(val entry: LedgerEntry, val endsSection: Boolean = false) : LedgerListItem {
        override val key = "tx-${entry.id}"
    }

    data class GroupHeader(
        val purchaseMonth: YearMonth,
        val totalCents: Long?,
        val otherTotals: List<CurrencyAmount> = emptyList(),
    ) : LedgerListItem {
        override val key = "group-${purchaseMonth.year}-${purchaseMonth.month.ordinal}"
    }

    data class GroupEntry(val entry: LedgerEntry, val endsSection: Boolean = false) : LedgerListItem {
        override val key = "group-tx-${entry.id}"
    }

    data class FutureHeader(val count: Int, val totalCents: Long?, val expanded: Boolean) : LedgerListItem {
        override val key = "future"
    }

    data object EmptyToday : LedgerListItem {
        override val key = "empty-today"
    }

    data class Empty(val reason: EmptyReason) : LedgerListItem {
        override val key = "empty"
    }
}

internal fun List<LedgerListItem>.markingSectionEnds(): List<LedgerListItem> = mapIndexed { index, item ->
    val next = getOrNull(index + 1)
    val ends = next == null || next is LedgerListItem.DayHeader || next is LedgerListItem.GroupHeader ||
        next is LedgerListItem.FutureHeader
    when (item) {
        is LedgerListItem.Entry -> item.copy(endsSection = ends)
        is LedgerListItem.GroupEntry -> item.copy(endsSection = ends)
        else -> item
    }
}

internal data class LedgerUiState(
    val status: LedgerStatus = LedgerStatus.Loading,
    val month: YearMonth,
    val filter: StatementFilter = StatementFilter.ALL,
    val searching: Boolean = false,
    val query: String = "",
    val scrollHandled: Int = 0,
    val overduePayment: LedgerEntry? = null,
    val selectedId: String? = null,
    val content: LedgerContent? = null,
) {
    val showsMonth get() = status == LedgerStatus.Ready && content?.monthWide == true && !searching

    val entries
        get() = content?.items.orEmpty().mapNotNull {
            when (it) {
                is LedgerListItem.Entry -> it.entry
                is LedgerListItem.GroupEntry -> it.entry
                else -> null
            }
        }

    fun refreshOverduePayment() = copy(overduePayment = overduePayment?.stillOverdueIn(entries))

    fun refreshSelection() = copy(selectedId = selectedId?.takeIf { id -> entries.any { it.id == id } })
}
