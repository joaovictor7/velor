package app.velor.core.domain.finance.usecase

import app.velor.core.domain.finance.FakeIdGenerator
import app.velor.core.domain.finance.NOW
import app.velor.core.domain.finance.TODAY
import app.velor.core.domain.finance.account
import app.velor.core.domain.finance.model.Category
import app.velor.core.domain.finance.model.CategoryFlow
import app.velor.core.domain.finance.model.FinanceResult
import app.velor.core.domain.finance.model.SeriesDraft
import app.velor.core.domain.finance.model.SeriesKind
import app.velor.core.domain.finance.model.TransactionStatus
import app.velor.core.domain.finance.model.TransactionType
import app.velor.core.domain.finance.rule.FirstInstallmentOutcome
import app.velor.core.domain.finance.rule.Ledger
import app.velor.core.domain.finance.rule.dateInMonth
import app.velor.core.domain.finance.rule.planInstallmentStart
import app.velor.core.testing.finance.FakeCategoryRepository
import app.velor.core.testing.finance.FakeFinanceClock
import app.velor.core.testing.finance.FakeFinancialAccountRepository
import app.velor.core.testing.finance.FakeFinancialTransactionRepository
import app.velor.core.testing.finance.FakeTagRepository
import app.velor.core.testing.finance.FakeTransactionSeriesRepository
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.LocalDate
import kotlinx.datetime.yearMonth
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

class InstallmentStartEquivalenceTest {

    private val closingDays = listOf(10, TODAY.day, 20, 31)
    private val settleFromDates = listOf(
        null,
        LocalDate(2026, 5, 1),
        LocalDate(2026, 6, 1),
        LocalDate(2026, 7, 1),
    )
    private val accounts = closingDays.flatMap { closing ->
        settleFromDates.filterNotNull().map { from ->
            account(id = "$closing-$from", settleInstallmentsFrom = from, statementClosingDay = closing)
        }
    } + account(id = "none")
    private val transactions = FakeFinancialTransactionRepository()
    private val create = CreateSeriesUseCase(
        FakeTransactionSeriesRepository(transactions = transactions),
        FakeFinancialAccountRepository(accounts),
        FakeCategoryRepository(
            listOf(Category("food", "Food", "FO", CategoryFlow.EXPENSE, createdAt = NOW, updatedAt = NOW)),
        ),
        FakeFinanceClock(today = TODAY, now = NOW),
        FakeIdGenerator(),
        tags = FakeTagRepository(),
    )

    @Test
    fun `GIVEN every date closing and choice WHEN planning and creating THEN the start is what is written`() =
        runTest {
            var cases = 0
            for (account in accounts) for (month in 4..8) for (day in listOf(5, 10, 19, 20, 25, 31)) {
                for (afterClosing in listOf(null, true, false)) for (settled in listOf(false, true))
                    for (automatic in listOf(true, false)) {
                    val date = dateInMonth(LocalDate(2026, month, 1).yearMonth, day)
                    val start = planInstallmentStart(
                        purchase = date,
                        settleFrom = account.settleInstallmentsFrom,
                        closingDay = account.statementClosingDay,
                        today = TODAY,
                        afterClosing = afterClosing,
                        settled = settled,
                        autoSettle = automatic,
                    )
                    val draft = SeriesDraft(
                        id = "s${cases++}",
                        kind = SeriesKind.INSTALLMENT,
                        type = TransactionType.EXPENSE,
                        amountMagnitudeCents = 30_000L,
                        installments = 3,
                        date = date,
                        firstSettled = settled,
                        autoSettle = automatic,
                        afterStatementClosing = start.onNextStatement,
                        accountId = account.id,
                        categoryId = "food",
                    )
                    val write = assertIs<FinanceResult.Success<SavedSeries>>(create(draft)).value.write
                    val written = write.upserts
                    val first = written.first { it.installmentNumber == 1 }
                    val label = "${account.id} $date $afterClosing $settled $automatic"
                    assertEquals(start.onNextStatement, first.onNextStatement, label)
                    assertTrue(written.all { it.autoSettle == !start.paidByHand }, label)
                    assertEquals(!start.paidByHand, write.series?.autoSettle, label)
                    assertEquals(
                        start.outcome == FirstInstallmentOutcome.ON_STATEMENT,
                        Ledger(listOf(account), written, TODAY).status(first) == TransactionStatus.ON_STATEMENT,
                        label,
                    )
                    assertEquals(
                        start.outcome == FirstInstallmentOutcome.PAID ||
                            start.outcome == FirstInstallmentOutcome.PAID_AHEAD,
                        first.settled,
                        label,
                    )
                    assertTrue(written.drop(1).none { it.settled }, label)
                }
            }
            assertTrue(cases > 1_000)
        }

    @Test
    fun `GIVEN a choice the statement does not allow WHEN planning THEN it does not take effect`() {
        val start = planInstallmentStart(
            purchase = LocalDate(2026, 5, 10),
            settleFrom = LocalDate(2026, 8, 1),
            closingDay = 20,
            today = TODAY,
            afterClosing = true,
            settled = false,
            autoSettle = true,
        )

        assertTrue(!start.onNextStatement)
        assertTrue(!start.offersStatementChoice)
    }
}
