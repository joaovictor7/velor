package app.velor.feature.transactions.presentation.ui.edit.viewmodel

import app.velor.core.domain.finance.model.AmountInput
import kotlinx.datetime.LocalDate
import kotlinx.datetime.Month
import kotlinx.datetime.YearMonth
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class InstallmentMonthsTest {

    private val purchase = LocalDate(2026, 12, 15)

    private fun state(
        date: LocalDate? = purchase,
        onStatement: Boolean = true,
        count: String = "3",
    ) = TransactionEditUiState(
        status = EntryStatus.Ready,
        today = purchase,
        accounts = listOf(
            AccountOption(
                id = "card",
                name = "Card",
                sigla = "CD",
                archived = false,
                settleInstallmentsFrom = LocalDate(2026, 1, 1),
                statementClosingDay = 20,
            ),
        ),
        form = EntryForm(
            amount = AmountInput.of(30_000L),
            date = date,
            accountId = "card",
            repeat = EntryRepeat.Installments,
            installmentCount = count,
        ),
        statementChoice = onStatement,
    )

    @Test
    fun `GIVEN the first part on the statement WHEN shown THEN it counts from the month of the date`() {
        val shown = state()
        assertEquals(true, shown.firstOnStatement)
        assertEquals(YearMonth(2026, Month.DECEMBER), shown.firstInstallmentMonth)
        assertEquals(YearMonth(2027, Month.FEBRUARY), shown.lastInstallmentMonth)
        assertEquals(YearMonth(2027, Month.JANUARY), shown.nextStatementMonth)
    }

    @Test
    fun `GIVEN the first part on the next statement WHEN shown THEN it counts from January of the next year`() {
        val shown = state(onStatement = false)
        assertEquals(false, shown.firstOnStatement)
        assertEquals(YearMonth(2027, Month.JANUARY), shown.firstInstallmentMonth)
        assertEquals(YearMonth(2027, Month.MARCH), shown.lastInstallmentMonth)
        assertEquals(YearMonth(2027, Month.JANUARY), shown.nextStatementMonth)
    }

    @Test
    fun `GIVEN no valid plan WHEN shown THEN there is no last month`() {
        val shown = state(count = "")
        assertNull(shown.lastInstallmentMonth)
        assertEquals(YearMonth(2026, Month.DECEMBER), shown.firstInstallmentMonth)
    }

    @Test
    fun `GIVEN no date WHEN shown THEN there is no month at all`() {
        val shown = state(date = null)
        assertNull(shown.nextStatementMonth)
        assertNull(shown.firstInstallmentMonth)
        assertNull(shown.lastInstallmentMonth)
    }

    @Test
    fun `GIVEN months already read WHEN the form changes THEN the new state works them out again`() {
        val before = state()
        assertEquals(YearMonth(2027, Month.FEBRUARY), before.lastInstallmentMonth)

        val after = before.copy(form = before.form.copy(date = LocalDate(2027, 4, 10), installmentCount = "5"))

        assertEquals(YearMonth(2027, Month.MAY), after.nextStatementMonth)
        assertEquals(YearMonth(2027, Month.APRIL), after.firstInstallmentMonth)
        assertEquals(YearMonth(2027, Month.AUGUST), after.lastInstallmentMonth)
        assertEquals(YearMonth(2027, Month.FEBRUARY), before.lastInstallmentMonth)
    }
}
