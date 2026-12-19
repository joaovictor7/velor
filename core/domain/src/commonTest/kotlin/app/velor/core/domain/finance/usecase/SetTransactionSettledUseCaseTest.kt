package app.velor.core.domain.finance.usecase

import app.velor.core.domain.finance.TODAY
import app.velor.core.domain.finance.model.FinanceError
import app.velor.core.domain.finance.model.FinanceResult
import app.velor.core.domain.finance.model.TransactionType
import app.velor.core.domain.finance.transaction
import app.velor.core.testing.BaseTest
import app.velor.core.testing.finance.FakeFinanceClock
import app.velor.core.testing.finance.FakeFinancialTransactionRepository
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.minus
import kotlinx.datetime.plus
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull

class SetTransactionSettledUseCaseTest : BaseTest() {

    private val transactions = FakeFinancialTransactionRepository()
    private val clock = FakeFinanceClock(today = TODAY, now = app.velor.core.domain.finance.NOW)
    private val useCase = SetTransactionSettledUseCase(transactions, clock)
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
    fun `GIVEN an entry in the future WHEN marking paid THEN it fails`() = runTest {
        transactions.upsert(transaction("t", date = TODAY.plus(2, DateTimeUnit.DAY)))

        val result = useCase("t", settled = true)

        assertEquals(FinanceError.FutureSettlement, (result as FinanceResult.Failure).error)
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
