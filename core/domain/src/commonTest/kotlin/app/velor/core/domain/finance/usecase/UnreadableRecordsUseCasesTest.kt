package app.velor.core.domain.finance.usecase

import app.velor.core.domain.finance.FakeIdGenerator
import app.velor.core.domain.finance.NOW
import app.velor.core.domain.finance.TODAY
import app.velor.core.domain.finance.account
import app.velor.core.domain.finance.model.FinanceError
import app.velor.core.domain.finance.model.FinanceResult
import app.velor.core.domain.finance.model.SeriesKind
import app.velor.core.domain.finance.rule.SeriesScope
import app.velor.core.domain.finance.series
import app.velor.core.domain.finance.transaction
import app.velor.core.testing.BaseTest
import app.velor.core.testing.finance.FakeFinanceClock
import app.velor.core.testing.finance.FakeFinancialAccountRepository
import app.velor.core.testing.finance.FakeFinancialTransactionRepository
import app.velor.core.testing.finance.FakeTransactionSeriesRepository
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.YearMonth
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs

class UnreadableRecordsUseCasesTest : BaseTest() {

    private val accounts = FakeFinancialAccountRepository(listOf(account("a")))
    private val occurrence = transaction("m1@2026-08", seriesId = "m1", occurrenceMonth = YearMonth(2026, 8))
    private val transactions = FakeFinancialTransactionRepository(
        listOf(transaction("t1", accountId = "a", settledOn = TODAY), occurrence),
    )
    private val seriesRepository = FakeTransactionSeriesRepository(
        listOf(series("m1", kind = SeriesKind.MONTHLY)),
        transactions,
    )
    private val clock = FakeFinanceClock(today = TODAY, now = NOW)
    private val adjust = AdjustAccountBalanceUseCase(accounts, transactions, clock, FakeIdGenerator())
    private val delete = DeleteSeriesOccurrenceUseCase(seriesRepository, transactions, accounts, clock)

    @Test
    fun `GIVEN an unreadable transaction in the account WHEN adjusting the balance THEN it is refused and nothing is written`() =
        runTest {
            transactions.unreadableAccountIds += "a"

            val result = adjust("a", 5_000L)

            assertEquals(FinanceError.UnreadableRecords, assertIs<FinanceResult.Failure>(result).error)
            assertEquals(2, transactions.stored.size)
        }

    @Test
    fun `GIVEN every transaction readable WHEN adjusting the balance THEN the adjustment is written`() = runTest {
        assertIs<FinanceResult.Success<*>>(adjust("a", 5_000L))
    }

    @Test
    fun `GIVEN an unreadable transaction in the series WHEN deleting an occurrence THEN it is refused and nothing is deleted`() =
        runTest {
            transactions.unreadableSeriesIds += "m1"

            val result = delete(occurrence.id, SeriesScope.THIS_ONLY)

            assertEquals(FinanceError.UnreadableRecords, assertIs<FinanceResult.Failure>(result).error)
            assertEquals(emptySet(), transactions.deletedIds)
        }

    @Test
    fun `GIVEN every transaction of the series readable WHEN deleting an occurrence THEN it is deleted`() = runTest {
        assertIs<FinanceResult.Success<*>>(delete(occurrence.id, SeriesScope.THIS_ONLY))
    }
}
