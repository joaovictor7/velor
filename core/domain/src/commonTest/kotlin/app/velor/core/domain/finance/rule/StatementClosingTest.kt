package app.velor.core.domain.finance.rule

import app.velor.core.domain.finance.NOW
import app.velor.core.domain.finance.TODAY
import app.velor.core.domain.finance.account
import app.velor.core.domain.finance.model.FinanceResult
import app.velor.core.domain.finance.model.FinancialAccount
import app.velor.core.domain.finance.model.FinancialTransaction
import app.velor.core.domain.finance.model.SeriesKind
import app.velor.core.domain.finance.series
import app.velor.core.domain.finance.transaction
import kotlinx.datetime.LocalDate
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class StatementClosingTest {

    private val settling = account("a", settleInstallmentsFrom = LocalDate(2026, 1, 1), statementClosingDay = 20)

    private fun installments(vararg dates: LocalDate, accountId: String = "a") = dates.mapIndexed { index, date ->
        transaction(
            "t${index + 1}",
            date = date,
            accountId = accountId,
            seriesId = "s",
            installmentNumber = index + 1,
        )
    }

    private fun plan(
        direction: StatementDirection,
        target: String,
        items: List<FinancialTransaction>,
        day: Int = 31,
        account: FinancialAccount? = settling,
    ) = planStatementMove(
        series = series(kind = SeriesKind.INSTALLMENT, installments = items.size, dayOfMonth = day),
        transactions = items,
        targetId = target,
        direction = direction,
        account = account,
        today = TODAY,
        now = NOW,
    )

    private fun FinanceResult<SeriesWrite>.upserts() = (this as FinanceResult.Success).value.upserts

    @Test
    fun `GIVEN closing day 25 WHEN buying around the day THEN only the days before it stay in the month`() {
        assertTrue(purchaseEntersStatementOfItsMonth(25, LocalDate(2026, 6, 24)))
        assertFalse(purchaseEntersStatementOfItsMonth(25, LocalDate(2026, 6, 25)))
        assertFalse(purchaseEntersStatementOfItsMonth(25, LocalDate(2026, 6, 26)))
    }

    @Test
    fun `GIVEN closing day 28 to 31 WHEN buying in a 31 day month THEN the closing day itself goes to the next`() {
        listOf(28, 29, 30, 31).forEach { day ->
            assertTrue(purchaseEntersStatementOfItsMonth(day, LocalDate(2026, 7, day - 1)), "day $day before")
            assertFalse(purchaseEntersStatementOfItsMonth(day, LocalDate(2026, 7, day)), "day $day on")
        }
    }

    @Test
    fun `GIVEN closing day 31 WHEN buying in a 30 day month THEN the 30th is the closing day`() {
        assertTrue(purchaseEntersStatementOfItsMonth(31, LocalDate(2026, 4, 29)))
        assertFalse(purchaseEntersStatementOfItsMonth(31, LocalDate(2026, 4, 30)))
    }

    @Test
    fun `GIVEN closing day 31 WHEN buying in february THEN the 28th goes to march and the 27th stays`() {
        listOf(29, 30, 31).forEach { day ->
            assertTrue(purchaseEntersStatementOfItsMonth(day, LocalDate(2026, 2, 27)), "day $day on the 27th")
            assertFalse(purchaseEntersStatementOfItsMonth(day, LocalDate(2026, 2, 28)), "day $day on the 28th")
        }
    }

    @Test
    fun `GIVEN closing day 31 WHEN buying in february of a leap year THEN the 29th goes and the 28th stays`() {
        assertTrue(purchaseEntersStatementOfItsMonth(31, LocalDate(2028, 2, 28)))
        assertFalse(purchaseEntersStatementOfItsMonth(31, LocalDate(2028, 2, 29)))
    }

    @Test
    fun `GIVEN closing day 1 WHEN buying on any day THEN every purchase goes to the next statement`() {
        assertFalse(purchaseEntersStatementOfItsMonth(1, LocalDate(2026, 6, 1)))
        assertFalse(purchaseEntersStatementOfItsMonth(1, LocalDate(2026, 6, 30)))
    }

    @Test
    fun `GIVEN an account without a closing day WHEN asking the default THEN the first installment stays`() {
        val oldMode = account("a", settleInstallmentsFrom = LocalDate(2026, 1, 1))
        assertTrue(oldMode.firstInstallmentOnStatementByDefault(TODAY))
        assertFalse(settling.firstInstallmentOnStatementByDefault(LocalDate(2026, 12, 31)))
        assertTrue(settling.firstInstallmentOnStatementByDefault(LocalDate(2026, 12, 19)))
    }

    @Test
    fun `GIVEN a statement valid from december WHEN the first installment falls before it THEN it does not land`() {
        val from = LocalDate(2026, 12, 1)

        assertTrue(firstInstallmentLandsOnStatement(from, LocalDate(2026, 11, 28), afterClosing = true))
        assertFalse(firstInstallmentLandsOnStatement(from, LocalDate(2026, 11, 28), afterClosing = false))
        assertFalse(firstInstallmentLandsOnStatement(from, LocalDate(2026, 10, 31), afterClosing = true))
        assertTrue(firstInstallmentLandsOnStatement(from, LocalDate(2026, 12, 1), afterClosing = false))
        assertTrue(firstInstallmentLandsOnStatement(from, LocalDate(2027, 3, 5), afterClosing = false))
        assertFalse(firstInstallmentLandsOnStatement(null, LocalDate(2026, 12, 1), afterClosing = true))
    }
}
