package app.velor.feature.transactions.presentation.ui.ledger

import app.velor.feature.transactions.presentation.ui.ledger.viewmodel.LedgerListItem
import app.velor.feature.transactions.presentation.ui.ledger.viewmodel.ScrollTarget
import kotlinx.datetime.LocalDate
import kotlinx.datetime.YearMonth
import kotlin.test.Test
import kotlin.test.assertEquals

class LedgerScrollTest {

    private val days = listOf(
        LedgerListItem.DayHeader(LocalDate(2027, 1, 20), today = true, totalCents = null),
        LedgerListItem.EmptyToday,
        LedgerListItem.DayHeader(LocalDate(2027, 1, 10), today = false, totalCents = -100L),
    )
    private val group = LedgerListItem.GroupHeader(YearMonth(2026, 12), totalCents = -500L)

    @Test
    fun `GIVEN a group WHEN scrolling to today THEN the index counts the group items`() {
        assertEquals(0, scrollIndexOf(days, ScrollTarget.Today))
        assertEquals(1 + 0, scrollIndexOf(listOf(group) + days, ScrollTarget.Today))
    }

    @Test
    fun `GIVEN a group WHEN scrolling to the first day of the month THEN it goes to the top where the group is`() {
        val target = ScrollTarget.Day(LocalDate(2027, 1, 1))

        assertEquals(-1, scrollIndexOf(listOf(group) + days, target))
        assertEquals(2, scrollIndexOf(days, target))
    }

    @Test
    fun `GIVEN a group WHEN scrolling to another day THEN the day header is found`() {
        assertEquals(3, scrollIndexOf(listOf(group) + days, ScrollTarget.Day(LocalDate(2027, 1, 12))))
    }
}
