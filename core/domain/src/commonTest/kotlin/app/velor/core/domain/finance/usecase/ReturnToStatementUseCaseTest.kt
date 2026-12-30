package app.velor.core.domain.finance.usecase

import app.velor.core.domain.finance.NOW
import app.velor.core.domain.finance.account
import app.velor.core.domain.finance.model.FinanceError
import app.velor.core.domain.finance.model.FinanceResult
import app.velor.core.domain.finance.model.FinancialTransaction
import app.velor.core.domain.finance.repository.FinancialTransactionRepository
import app.velor.core.domain.finance.rule.Ledger
import app.velor.core.domain.finance.series
import app.velor.core.domain.finance.transaction
import app.velor.core.testing.BaseTest
import app.velor.core.testing.finance.FakeFinanceClock
import app.velor.core.testing.finance.FakeFinancialAccountRepository
import app.velor.core.testing.finance.FakeFinancialTransactionRepository
import app.velor.core.testing.finance.FakeTransactionSeriesRepository
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.hours

class ReturnToStatementUseCaseTest : BaseTest() {

    private val card = account(settleInstallmentsFrom = LocalDate(2026, 4, 1), statementClosingDay = 20)
    private val off = transaction(
        "p",
        date = LocalDate(2026, 6, 10),
        seriesId = "s",
        installmentNumber = 1,
        autoSettle = false,
    )
    private val transactions = FakeFinancialTransactionRepository(listOf(off))
    private val clock = FakeFinanceClock(today = LocalDate(2026, 6, 9), now = NOW + 1.hours)
    private var writes = 0
    private val counting = object : FinancialTransactionRepository by transactions {
        override suspend fun upsert(transaction: FinancialTransaction) {
            writes++
            transactions.upsert(transaction)
        }
    }

    private val useCase = ReturnToStatementUseCase(
        counting,
        FakeFinancialAccountRepository(listOf(card)),
        FakeTransactionSeriesRepository(listOf(series().copy(autoSettle = true))),
        clock,
    )

    private suspend fun returned() =
        assertIs<FinanceResult.Success<ReturnedToStatement>>(useCase("p")).value

    @Test
    fun `GIVEN the day before the date WHEN returning THEN it is not on the statement yet`() = runTest {
        assertFalse(returned().onStatement)
    }

    @Test
    fun `GIVEN the installment date or later WHEN returning THEN it is already on the statement`() = runTest {
        listOf(10, 11).forEach { day ->
            transactions.upsert(off)
            clock.today = LocalDate(2026, 6, day)

            assertTrue(returned().onStatement)
        }
    }

    @Test
    fun `GIVEN an installment off the statement WHEN returning THEN only the flag and the update time change`() =
        runTest {
            val result = returned()

            val expected = off.copy(autoSettle = true, updatedAt = NOW + 1.hours)
            assertEquals(expected, transactions.get("p"))
            assertEquals(expected, result.saved.transaction)
            assertEquals(off, result.saved.previous)
        }

    @Test
    fun `GIVEN nothing to return WHEN returning THEN it fails without writing`() = runTest {
        assertEquals(
            FinanceError.TransactionNotFound,
            assertIs<FinanceResult.Failure>(useCase("gone")).error,
        )
        transactions.upsert(off.copy(autoSettle = true))

        assertEquals(FinanceError.NoChange, assertIs<FinanceResult.Failure>(useCase("p")).error)
        assertEquals(0, writes)
    }

    @Test
    fun `GIVEN the date arrived after returning WHEN undoing THEN it is pending and off the statement`() =
        runTest {
            val result = returned()
            clock.today = LocalDate(2026, 6, 25)

            UndoSaveTransactionUseCase(counting, clock)(result.saved)

            val stored = transactions.get("p")!!
            assertFalse(stored.autoSettle)
            assertFalse(stored.settled)
            val ledger = Ledger(listOf(card), listOf(stored), clock.today)
            assertFalse(ledger.isSettled(stored))
            assertFalse(ledger.isPendingOnStatement(stored))
        }
}
