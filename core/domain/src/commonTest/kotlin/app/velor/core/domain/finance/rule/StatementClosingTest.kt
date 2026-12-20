package app.velor.core.domain.finance.rule

import app.velor.core.domain.finance.NOW
import app.velor.core.domain.finance.TODAY
import app.velor.core.domain.finance.account
import app.velor.core.domain.finance.model.FinanceError
import app.velor.core.domain.finance.model.FinanceResult
import app.velor.core.domain.finance.model.FinancialAccount
import app.velor.core.domain.finance.model.FinancialTransaction
import app.velor.core.domain.finance.model.SeriesKind
import app.velor.core.domain.finance.series
import app.velor.core.domain.finance.transaction
import kotlinx.datetime.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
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
    fun `GIVEN installments ending the year WHEN moving the last one forward THEN it goes to january`() {
        val items = installments(LocalDate(2026, 11, 25), LocalDate(2026, 12, 25))

        val moved = plan(StatementDirection.NEXT, "t2", items, day = 25).upserts()

        assertEquals(listOf("t2"), moved.map { it.id })
        assertEquals(LocalDate(2027, 1, 25), moved.single().date)
    }

    @Test
    fun `GIVEN a purchase on the 31st WHEN moving forward through february and back THEN the 31st returns`() {
        val items = installments(LocalDate(2027, 1, 31), LocalDate(2027, 2, 28), LocalDate(2027, 3, 31))

        val forward = plan(StatementDirection.NEXT, "t1", items).upserts()
        assertEquals(
            listOf(LocalDate(2027, 2, 28), LocalDate(2027, 3, 31), LocalDate(2027, 4, 30)),
            forward.map { it.date },
        )

        val back = plan(StatementDirection.PREVIOUS, "t1", forward).upserts()
        assertEquals(items.map { it.date }, back.map { it.date })
        assertEquals(items.map { it.id }, back.map { it.id })
    }

    @Test
    fun `GIVEN a leap year WHEN moving the 31st through february THEN it uses the 29th and comes back`() {
        val items = installments(LocalDate(2028, 1, 31), LocalDate(2028, 2, 29))

        val forward = plan(StatementDirection.NEXT, "t1", items).upserts()
        assertEquals(listOf(LocalDate(2028, 2, 29), LocalDate(2028, 3, 31)), forward.map { it.date })
        assertEquals(items.map { it.date }, plan(StatementDirection.PREVIOUS, "t1", forward).upserts().map { it.date })
    }

    @Test
    fun `GIVEN the second installment WHEN moving back to the month of the first THEN the move is blocked`() {
        val items = installments(LocalDate(2026, 7, 10), LocalDate(2026, 8, 10), LocalDate(2026, 9, 10))

        val result = plan(StatementDirection.PREVIOUS, "t2", items, day = 10)

        assertIs<FinanceResult.Failure>(result)
        assertEquals(FinanceError.StatementMoveBlocked, result.error)
    }

    @Test
    fun `GIVEN the second installment already two months after the first WHEN moving back THEN it and the next move`() {
        val items = installments(LocalDate(2026, 7, 10), LocalDate(2026, 9, 10), LocalDate(2026, 10, 10))

        val moved = plan(StatementDirection.PREVIOUS, "t2", items, day = 10).upserts()

        assertEquals(listOf(LocalDate(2026, 8, 10), LocalDate(2026, 9, 10)), moved.map { it.date })
        assertEquals(listOf("t2", "t3"), moved.map { it.id })
    }

    @Test
    fun `GIVEN the first installment WHEN moving it THEN the series start date follows it`() {
        val items = installments(LocalDate(2026, 8, 10), LocalDate(2026, 9, 10))

        val write = (plan(StatementDirection.NEXT, "t1", items, day = 10) as FinanceResult.Success).value

        assertEquals(LocalDate(2026, 9, 10), write.series?.startDate)
    }

    @Test
    fun `GIVEN a later installment WHEN moving it THEN the series itself is not written`() {
        val items = installments(LocalDate(2026, 8, 10), LocalDate(2026, 9, 10))

        val write = (plan(StatementDirection.NEXT, "t2", items, day = 10) as FinanceResult.Success).value

        assertEquals(null, write.series)
    }

    @Test
    fun `GIVEN an installment paid by hand WHEN moving it THEN the payment date stays`() {
        val paid = transaction(
            "t1",
            date = LocalDate(2026, 8, 10),
            settledOn = LocalDate(2026, 8, 12),
            seriesId = "s",
            installmentNumber = 1,
        )

        val moved = plan(StatementDirection.NEXT, "t1", listOf(paid), day = 10).upserts().single()

        assertEquals(LocalDate(2026, 9, 10), moved.date)
        assertEquals(LocalDate(2026, 8, 12), moved.settledOn)
    }

    @Test
    fun `GIVEN an account without the statement WHEN moving THEN it fails with statement not enabled`() {
        val items = installments(LocalDate(2026, 8, 10))

        val result = plan(StatementDirection.NEXT, "t1", items, day = 10, account = account("a"))

        assertIs<FinanceResult.Failure>(result)
        assertEquals(FinanceError.StatementNotEnabled, result.error)
    }

    @Test
    fun `GIVEN a monthly series WHEN moving THEN it fails with invalid series link`() {
        val result = planStatementMove(
            series = series(kind = SeriesKind.MONTHLY),
            transactions = emptyList(),
            targetId = "x",
            direction = StatementDirection.NEXT,
            account = settling,
            today = TODAY,
            now = NOW,
        )

        assertIs<FinanceResult.Failure>(result)
        assertEquals(FinanceError.InvalidSeriesLink, result.error)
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

    @Test
    fun `GIVEN the first installment in the first month of the statement WHEN moving back THEN the move is blocked`() {
        val blocked = plan(StatementDirection.PREVIOUS, "t1", installments(LocalDate(2026, 1, 10)), day = 10)
        val allowed = plan(StatementDirection.PREVIOUS, "t1", installments(LocalDate(2026, 2, 10)), day = 10)

        assertIs<FinanceResult.Failure>(blocked)
        assertEquals(FinanceError.StatementMoveBlocked, blocked.error)
        assertEquals(LocalDate(2026, 1, 10), allowed.upserts().single().date)
    }

    @Test
    fun `GIVEN an installment right at the start of the statement WHEN moving forward THEN it is allowed`() {
        val moved = plan(StatementDirection.NEXT, "t1", installments(LocalDate(2026, 1, 10)), day = 10).upserts()

        assertEquals(LocalDate(2026, 2, 10), moved.single().date)
    }

    @Test
    fun `GIVEN installments around the limits WHEN asking the availability THEN each arrow matches the move`() {
        val items = installments(LocalDate(2026, 1, 10), LocalDate(2026, 2, 10), LocalDate(2026, 4, 10))
        fun availability(target: String, account: FinancialAccount? = settling) = statementMoveAvailability(
            series = series(kind = SeriesKind.INSTALLMENT, installments = items.size, dayOfMonth = 10),
            transactions = items,
            targetId = target,
            account = account,
            today = TODAY,
            now = NOW,
        )

        assertEquals(StatementMoveAvailability(canGoBack = false, canGoForward = true), availability("t1"))
        assertEquals(StatementMoveAvailability(canGoBack = false, canGoForward = true), availability("t2"))
        assertEquals(StatementMoveAvailability(canGoBack = true, canGoForward = true), availability("t3"))
        assertEquals(StatementMoveAvailability(canGoBack = false, canGoForward = false), availability("t1", account("a")))
    }

    @Test
    fun `GIVEN installments taken off the statement WHEN moving one THEN only the chosen one joins it again`() {
        val items = listOf(
            transaction("t1", date = LocalDate(2026, 8, 10), seriesId = "s", installmentNumber = 1, autoSettle = false),
            transaction("t2", date = LocalDate(2026, 9, 10), seriesId = "s", installmentNumber = 2, autoSettle = false),
        )

        val moved = plan(StatementDirection.NEXT, "t1", items, day = 10).upserts()

        assertEquals(listOf(true, false), moved.map { it.autoSettle })
    }

    @Test
    fun `GIVEN an installment paid by hand and off the statement WHEN moving it THEN it does not join the statement`() {
        val paid = transaction(
            "t1",
            date = LocalDate(2026, 8, 10),
            settledOn = LocalDate(2026, 8, 12),
            seriesId = "s",
            installmentNumber = 1,
            autoSettle = false,
        )

        val moved = plan(StatementDirection.NEXT, "t1", listOf(paid), day = 10).upserts().single()

        assertFalse(moved.autoSettle)
        assertEquals(LocalDate(2026, 8, 12), moved.settledOn)
    }
}
