package app.velor.feature.transactions.presentation.ui.ledger.viewmodel

import app.velor.core.designsystem.component.ledger.LedgerEntry
import app.velor.core.designsystem.component.ledger.LedgerEntryKind
import app.velor.core.designsystem.component.ledger.LedgerEntryStatus
import kotlinx.datetime.LocalDate
import kotlinx.datetime.YearMonth
import kotlin.test.Test
import kotlin.test.assertEquals

class LedgerSectionEndsTest {

    @Test
    fun onlyTheLastEntryOfEachDayEndsIt() {
        val items = listOf(day(20), entry("a"), entry("b"), entry("c"), day(19), entry("d"))

        assertEquals(listOf("c", "d"), endsOf(items))
    }

    @Test
    fun theLastInstallmentOfTheGroupEndsIt() {
        val items = listOf(
            day(20),
            entry("a"),
            LedgerListItem.GroupHeader(YearMonth(2026, 12), totalCents = -200L),
            groupEntry("g1"),
            groupEntry("g2"),
        )

        assertEquals(listOf("a", "g2"), endsOf(items))
    }

    @Test
    fun anEmptyDayMarksNothing() {
        val items = listOf(day(20), LedgerListItem.EmptyToday, day(19), entry("a"))

        assertEquals(listOf("a"), endsOf(items))
        assertEquals(items.take(3), items.markingSectionEnds().take(3))
    }

    @Test
    fun aListThatLostEntriesToAFilterIsMarkedAgain() {
        val marked = listOf(day(20), entry("a"), entry("b")).markingSectionEnds()

        assertEquals(listOf("a"), endsOf(marked.dropLast(1)))
    }

    @Test
    fun aListWithNothingToShowStaysAsItIs() {
        val items = listOf<LedgerListItem>(LedgerListItem.Empty(EmptyReason.Month))

        assertEquals(items, items.markingSectionEnds())
        assertEquals(emptyList(), emptyList<LedgerListItem>().markingSectionEnds())
    }

    private fun endsOf(items: List<LedgerListItem>) = items.markingSectionEnds().mapNotNull {
        when (it) {
            is LedgerListItem.Entry -> it.entry.id.takeIf { _ -> it.endsSection }
            is LedgerListItem.GroupEntry -> it.entry.id.takeIf { _ -> it.endsSection }
            else -> null
        }
    }

    private fun day(day: Int) = LedgerListItem.DayHeader(LocalDate(2026, 12, day), today = false, totalCents = null)

    private fun entry(id: String) = LedgerListItem.Entry(ledgerEntry(id))

    private fun groupEntry(id: String) = LedgerListItem.GroupEntry(ledgerEntry(id))

    private fun ledgerEntry(id: String) = LedgerEntry(
        id = id, kind = LedgerEntryKind.Expense, sigla = "ME", description = "Mercado",
        categoryName = "Casa", accountName = "Carteira", counterAccountName = null,
        amountCents = -100, signed = true, date = LocalDate(2026, 12, 20),
        status = LedgerEntryStatus.Pending, installmentNumber = null, installmentCount = null,
        monthly = false, outOfCalc = false, canPay = true, simple = true, showAccount = true,
    )
}
