package app.velor.core.domain.finance.usecase

import app.velor.core.domain.finance.TODAY
import app.velor.core.domain.finance.account
import app.velor.core.domain.finance.model.FinanceError
import app.velor.core.domain.finance.model.FinanceResult
import app.velor.core.domain.finance.model.TransactionStatus
import app.velor.core.domain.finance.model.TransactionType
import app.velor.core.domain.finance.rule.Ledger
import app.velor.core.domain.finance.transaction
import app.velor.core.testing.BaseTest
import app.velor.core.testing.finance.FakeFinanceClock
import app.velor.core.testing.finance.FakeFinancialAccountRepository
import app.velor.core.testing.finance.FakeFinancialTransactionRepository
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.YearMonth
import kotlinx.datetime.minus
import kotlinx.datetime.plus
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.test.assertIs
import kotlin.test.assertNull

class SetTransactionSettledUseCaseTest : BaseTest() {

    private val transactions = FakeFinancialTransactionRepository()
    private val clock = FakeFinanceClock(today = TODAY, now = app.velor.core.domain.finance.NOW)
    private val accounts = FakeFinancialAccountRepository(listOf(account("a", settleInstallmentsFrom = LocalDate(2026, 6, 1))))
    private val useCase = SetTransactionSettledUseCase(transactions, accounts, clock)
    private val undo = UndoSaveTransactionUseCase(transactions, clock)

    @Test
    fun `GIVEN a pending entry WHEN marking paid THEN it is paid today and undo brings it back`() = runTest {
        transactions.upsert(transaction("t", date = LocalDate(2026, 6, 10)))

        val result = useCase("t", settled = true)

        assertEquals(TODAY, transactions.get("t")?.settledOn)
        undo((result as FinanceResult.Success).value)
        assertNull(transactions.get("t")?.settledOn)
    }

    @Test
    fun `GIVEN a paid entry WHEN marking pending THEN the payment date is cleared`() = runTest {
        transactions.upsert(transaction("t", settledOn = TODAY))

        useCase("t", settled = false)

        assertNull(transactions.get("t")?.settledOn)
    }

    @Test
    fun `GIVEN an installment paid by hand on a settling account WHEN marking pending THEN it really is pending`() =
        runTest {
            transactions.upsert(transaction("t", settledOn = TODAY, seriesId = "s", installmentNumber = 1))

            val result = useCase("t", settled = false)

            val stored = transactions.get("t")!!
            assertNull(stored.settledOn)
            assertFalse(stored.autoSettle)
            val ledger = Ledger(accounts.stored, listOf(stored), TODAY)
            assertEquals(TransactionStatus.PENDING, ledger.status(stored))
            undo((result as FinanceResult.Success).value)
            assertEquals(TODAY, transactions.get("t")?.settledOn)
            assertTrue(transactions.get("t")!!.autoSettle)
        }

    @Test
    fun `GIVEN an installment on the statement WHEN taking it off THEN it becomes pending and a second ask changes nothing`() =
        runTest {
            transactions.upsert(transaction("t", seriesId = "s", installmentNumber = 1))

            useCase("t", settled = false)

            assertFalse(transactions.get("t")!!.autoSettle)
            val again = useCase("t", settled = false)
            assertEquals(FinanceError.NoChange, (again as FinanceResult.Failure).error)
        }

    @Test
    fun `GIVEN an entry in the future WHEN marking paid THEN it fails`() = runTest {
        transactions.upsert(transaction("t", date = TODAY.plus(2, DateTimeUnit.DAY)))

        val result = useCase("t", settled = true)

        assertEquals(FinanceError.FutureSettlement, (result as FinanceResult.Failure).error)
    }

    @Test
    fun `GIVEN an installment dated in the future WHEN marking paid THEN it is paid today and keeps its date and mark`() =
        runTest {
            listOf(
                TODAY.plus(1, DateTimeUnit.DAY),
                TODAY.plus(1, DateTimeUnit.MONTH),
            ).forEachIndexed { index, date ->
                val id = "t$index"
                transactions.upsert(
                    transaction(id, date = date, seriesId = "s", installmentNumber = index + 1, onNextStatement = index == 1),
                )

                val result = useCase(id, settled = true)

                val stored = transactions.get(id)!!
                assertEquals(TODAY, stored.settledOn)
                assertEquals(date, stored.date)
                assertEquals(index == 1, stored.onNextStatement)
                assertIs<FinanceResult.Success<*>>(result)
                undo((result as FinanceResult.Success).value)
                assertNull(transactions.get(id)?.settledOn)
            }
        }

    @Test
    fun `GIVEN an installment paid ahead WHEN marking pending THEN it is pending with the same date`() = runTest {
        val date = TODAY.plus(1, DateTimeUnit.MONTH)
        transactions.upsert(transaction("t", date = date, settledOn = TODAY, seriesId = "s", installmentNumber = 2))

        useCase("t", settled = false)

        assertNull(transactions.get("t")?.settledOn)
        assertEquals(date, transactions.get("t")?.date)
    }

    @Test
    fun `GIVEN a monthly occurrence or a plain entry in the future WHEN marking paid THEN it still fails`() = runTest {
        val tomorrow = TODAY.plus(1, DateTimeUnit.DAY)
        transactions.upsert(transaction("m", date = tomorrow, seriesId = "s", occurrenceMonth = YearMonth(2026, 6)))
        transactions.upsert(transaction("p", date = TODAY.plus(1, DateTimeUnit.MONTH)))

        assertEquals(FinanceError.FutureSettlement, (useCase("m", settled = true) as FinanceResult.Failure).error)
        assertEquals(FinanceError.FutureSettlement, (useCase("p", settled = true) as FinanceResult.Failure).error)
        assertNull(transactions.get("m")?.settledOn)
    }

    @Test
    fun `GIVEN an adjustment or a missing entry WHEN marking THEN it fails`() = runTest {
        transactions.upsert(transaction("adj", TransactionType.ADJUSTMENT, 500L, settledOn = TODAY))

        assertEquals(FinanceError.NotEditableTransaction, (useCase("adj", false) as FinanceResult.Failure).error)
        assertIs<FinanceResult.Failure>(useCase("none", true))
    }

    @Test
    fun `GIVEN an entry already in the asked state WHEN marking again THEN nothing is written`() = runTest {
        transactions.upsert(transaction("t", settledOn = TODAY.minus(3, DateTimeUnit.DAY)))

        val result = useCase("t", settled = true)

        assertEquals(FinanceError.NoChange, (result as FinanceResult.Failure).error)
        assertEquals(TODAY.minus(3, DateTimeUnit.DAY), transactions.get("t")?.settledOn)
        transactions.upsert(transaction("p", settledOn = null))
        assertEquals(FinanceError.NoChange, (useCase("p", settled = false) as FinanceResult.Failure).error)
    }
}
