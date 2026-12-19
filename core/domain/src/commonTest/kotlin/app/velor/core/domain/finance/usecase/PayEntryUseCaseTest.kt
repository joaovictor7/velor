package app.velor.core.domain.finance.usecase

import app.velor.core.domain.finance.NOW
import app.velor.core.domain.finance.TODAY
import app.velor.core.domain.finance.account
import app.velor.core.domain.finance.model.FinancialTransaction
import app.velor.core.domain.finance.model.TransactionType
import app.velor.core.domain.finance.repository.FinancialTransactionRepository
import app.velor.core.domain.finance.transaction
import app.velor.core.testing.BaseTest
import app.velor.core.testing.finance.FakeFinanceClock
import app.velor.core.testing.finance.FakeFinancialAccountRepository
import app.velor.core.testing.finance.FakeFinancialTransactionRepository
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.async
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull

class PayEntryUseCaseTest : BaseTest() {

    private val transactions = FakeFinancialTransactionRepository()
    private val clock = FakeFinanceClock(today = TODAY, now = NOW)
    private val accounts = FakeFinancialAccountRepository(listOf(account("a")))
    private val gate = CompletableDeferred<Unit>()
    private val gated = object : FinancialTransactionRepository by transactions {
        override suspend fun get(id: String): FinancialTransaction? {
            gate.await()
            return transactions.get(id)
        }
    }

    private fun useCase(repository: FinancialTransactionRepository = transactions) = PayEntryUseCase(
        SetTransactionSettledUseCase(repository, accounts, clock),
        UndoSaveTransactionUseCase(repository, clock),
    )

    @Test
    fun `GIVEN a pending expense WHEN paying THEN it is paid and the outcome undoes it`() = runTest {
        transactions.upsert(transaction("t", date = LocalDate(2026, 6, 10)))

        val outcome = useCase()("t")

        assertIs<PayEntryUseCase.Outcome.Paid>(outcome)
        assertEquals(false, outcome.income)
        assertEquals(TODAY, transactions.get("t")?.settledOn)
        outcome.undo()
        assertNull(transactions.get("t")?.settledOn)
    }

    @Test
    fun `GIVEN a pending income WHEN paying THEN the outcome says it was received`() = runTest {
        transactions.upsert(
            transaction("t", type = TransactionType.INCOME, amountCents = 1_000L, date = LocalDate(2026, 6, 10)),
        )

        val outcome = useCase()("t")

        assertIs<PayEntryUseCase.Outcome.Paid>(outcome)
        assertEquals(true, outcome.income)
    }

    @Test
    fun `GIVEN an entry already paid WHEN paying THEN nothing changes`() = runTest {
        transactions.upsert(transaction("t", settledOn = TODAY))

        assertEquals(PayEntryUseCase.Outcome.Unchanged, useCase()("t"))
    }

    @Test
    fun `GIVEN an entry dated in the future WHEN paying THEN it fails`() = runTest {
        transactions.upsert(transaction("t", date = LocalDate(2026, 7, 10)))

        assertEquals(PayEntryUseCase.Outcome.Failed, useCase()("t"))
        assertNull(transactions.get("t")?.settledOn)
    }

    @Test
    fun `GIVEN a missing entry WHEN paying THEN it fails`() = runTest {
        assertEquals(PayEntryUseCase.Outcome.Failed, useCase()("missing"))
    }

    @Test
    fun `GIVEN a payment in progress WHEN paying the same entry again THEN the second ask is ignored`() = runTest {
        transactions.upsert(transaction("t", date = LocalDate(2026, 6, 10)))
        val useCase = useCase(gated)

        val first = async { useCase("t") }
        runCurrent()
        val second = useCase("t")
        gate.complete(Unit)

        assertEquals(PayEntryUseCase.Outcome.InProgress, second)
        assertIs<PayEntryUseCase.Outcome.Paid>(first.await())
        assertEquals(PayEntryUseCase.Outcome.Unchanged, useCase("t"))
    }
}
